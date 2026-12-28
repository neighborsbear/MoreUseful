package com.neighborsbear.moreuseful;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** With -Dmoreuseful.tour=true, uses the features that have something to see with real input, takes pictures and quits. */
@EventBusSubscriber(modid = MoreUseful.ID, value = Dist.CLIENT)
public final class Tour {
    private record Step(int ticks, Runnable run) {
    }

    private static final Logger LOG = LoggerFactory.getLogger("moreuseful-tour");
    private static final boolean ON = "true".equals(System.getProperty("moreuseful.tour"));
    private static final List<Step> STEPS = new ArrayList<>();
    private static final BlockPos STAGE = new BlockPos(0, -60, 0);
    private static boolean created, planned;
    private static int wait, next;
    private static Boat first, second, third;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (!ON) return;
        if (!created) {
            if (game.screen instanceof TitleScreen) {
                created = true;
                game.options.hideGui = false;
                GameRules rules = new GameRules();
                rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
                rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
                LevelSettings settings = new LevelSettings("tour", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT);
                game.createWorldOpenFlows().createFreshLevel("tour-" + System.currentTimeMillis(), settings, new WorldOptions(1, false, false),
                        access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), game.screen);
            }
            return;
        }
        if (game.level == null || game.player == null || game.getSingleplayerServer() == null) return;
        if (!planned) {
            planned = true;
            if (Boolean.getBoolean("moreuseful.logo")) {
                add(40, () -> server((level, player) -> level.setDayTime(3000)));
                logo(game);
            } else plan(game);
            wait = 40;
        }
        if (--wait > 0) return;
        if (next >= STEPS.size()) {
            LOG.info("TOUR DONE");
            game.stop();
            return;
        }
        Step step = STEPS.get(next++);
        try {
            step.run.run();
        } catch (Throwable e) {
            LOG.error("TOUR FAIL", e);
        }
        wait = step.ticks;
    }

    private static void server(BiConsumer<ServerLevel, ServerPlayer> job) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            try {
                job.accept(player.serverLevel(), player);
            } catch (Throwable e) {
                LOG.error("TOUR FAIL", e);
            }
        });
    }

    private static void add(int ticks, Runnable run) {
        STEPS.add(new Step(ticks, run));
    }

    private static void shoot(String name) {
        add(5, () -> {
            Minecraft game = Minecraft.getInstance();
            Screenshot.grab(game.gameDirectory, name + ".png", game.getMainRenderTarget(), text -> {
            });
        });
    }

    private static void stand(double x, double y, double z, float yaw, float pitch) {
        add(20, () -> server((level, player) -> {
            player.stopRiding();
            player.teleportTo(level, STAGE.getX() + x, STAGE.getY() + y, STAGE.getZ() + z, yaw, pitch);
        }));
    }

    private static void fly(boolean on) {
        add(3, () -> server((level, player) -> {
            player.getAbilities().flying = on;
            player.onUpdateAbilities();
        }));
    }

    private static void gui(boolean hidden) {
        add(2, () -> Minecraft.getInstance().options.hideGui = hidden);
    }

    private static void hold(Item item, int count) {
        hold(new ItemStack(item, count));
    }

    private static void hold(ItemStack stack) {
        add(6, () -> server((level, player) -> player.setItemInHand(InteractionHand.MAIN_HAND, stack)));
    }

    private static void click(BlockPos pos) {
        add(6, () -> {
            Minecraft game = Minecraft.getInstance();
            game.gameMode.useItemOn(game.player, InteractionHand.MAIN_HAND, new BlockHitResult(pos.getCenter().add(0, 0.5, 0), Direction.UP, pos, false));
        });
    }

    private static void plan(Minecraft game) {
        add(10, () -> {
            game.getToasts().clear();
            server((level, player) -> {
                level.setDayTime(3000);
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
                for (int x = -4; x <= 12; x++) for (int z = 4; z <= 40; z++) level.setBlock(STAGE.offset(x, -1, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
            });
        });

        // Cauldrons, filled by hand
        ItemStack[] potions = {PotionContents.createItemStack(Items.POTION, Potions.HEALING), PotionContents.createItemStack(Items.POTION, Potions.NIGHT_VISION), PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS)};
        Item[][] dyes = {{Items.LIME_DYE}, {Items.PINK_DYE}, {Items.YELLOW_DYE, Items.RED_DYE}};
        add(6, () -> server((level, player) -> {
            for (int i = 0; i < 6; i++) level.setBlockAndUpdate(STAGE.offset(-20 + i, 0, 2), i < 3 ? Blocks.CAULDRON.defaultBlockState() : Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        }));
        fly(true);
        stand(-17, 1.6, 0.2, 0, 50);
        for (int i = 0; i < 6; i++) {
            BlockPos at = STAGE.offset(-20 + i, 0, 2);
            if (i < 3) for (int n = 0; n <= i; n++) {
                hold(potions[i].copy());
                click(at);
            }
            else for (Item dye : dyes[i - 3]) {
                hold(dye, 1);
                click(at);
            }
        }
        hold(Items.ARROW, 32);
        click(STAGE.offset(-18, 0, 2));
        add(10, () -> server((level, player) -> LOG.info("TOUR tipped {}", player.getInventory().countItem(Items.TIPPED_ARROW))));
        shoot("cauldrons");

        // Boats, chained and rowed
        fly(false);
        stand(2, 0, 3, 0, 20);
        add(10, () -> server((level, player) -> {
            first = boat(level, 4, 12, Boat.Type.OAK);
            second = boat(level, 4, 9, Boat.Type.CHERRY);
            third = boat(level, 4, 6, Boat.Type.BAMBOO);
            var cow = EntityType.COW.spawn(level, second.blockPosition(), MobSpawnType.COMMAND);
            cow.startRiding(second);
        }));
        add(10, () -> server((level, player) -> {
            for (Boat[] pair : new Boat[][] {{first, second}, {second, third}}) for (Boat each : pair) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHAIN, 4));
                player.interactOn(each, InteractionHand.MAIN_HAND);
            }
            LOG.info("TOUR chained {} {}", second.hasData(MoreUseful.TOWED_BY), third.hasData(MoreUseful.TOWED_BY));
        }));
        fly(true);
        stand(0.5, 1, 9.5, -90, 30);
        gui(true);
        shoot("chain-still");
        gui(false);
        add(20, () -> server((level, player) -> player.startRiding(first, true)));
        add(60, () -> game.options.keyUp.setDown(true));
        add(1, () -> game.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
        add(5, () -> game.player.setXRot(25));
        shoot("chain-towing");
        // The boats glide on for a moment, and are seen from the side.
        add(4, () -> server((level, player) -> {
            player.stopRiding();
            player.teleportTo(level, first.getX() - 4.5, first.getY() + 1.2, first.getZ() - 2, -90, 30);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }));
        add(2, () -> {
            game.options.keyUp.setDown(false);
            game.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        });
        gui(true);
        shoot("chain-towing-side");
        gui(false);
        add(10, () -> {
            game.options.keyUp.setDown(false);
            game.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            LOG.info("TOUR towing distances {} {} at {}", first.distanceTo(second), second.distanceTo(third), first.position());
        });

        // Spyglass
        fly(false);
        stand(-10, 0, -10, 180, 0);
        add(20, () -> server((level, player) -> {
            BlockPos far = STAGE.offset(-10, 0, -50);
            for (int y = 0; y < 8; y++) for (int x = -1; x <= 1; x++) level.setBlockAndUpdate(far.offset(x, y, 0), Blocks.RED_WOOL.defaultBlockState());
            ItemStack map = MapItem.create(level, -10, -30, (byte) 0, true, false);
            player.getInventory().setItem(8, map);
        }));
        hold(Items.SPYGLASS, 1);
        add(20, () -> game.options.keyUse.setDown(true));
        shoot("spyglass");
        add(10, () -> net.minecraft.client.KeyMapping.click(game.options.keyAttack.getKey()));
        shoot("spyglass-marked");
        add(5, () -> {
            game.options.keyUse.setDown(false);
            LOG.info("TOUR marks {}", game.player.getInventory().getItem(8).get(DataComponents.MAP_DECORATIONS));
        });
        add(60, () -> game.player.getInventory().selected = 8);
        add(10, () -> game.player.setXRot(60));
        shoot("map");
        // With -Ppack: the same again onto the page of Boundless Atlas, whose answer is in the chat.
        if (net.neoforged.fml.ModList.get().isLoaded("map_atlases")) {
            add(5, () -> server((level, player) -> player.getInventory().setItem(7, new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("map_atlases:atlas"))))));
            add(5, () -> game.player.getInventory().selected = 0);
            add(5, () -> game.player.setXRot(0));
            add(20, () -> game.options.keyUse.setDown(true));
            add(10, () -> net.minecraft.client.KeyMapping.click(game.options.keyAttack.getKey()));
            shoot("spyglass-atlas");
            add(5, () -> game.options.keyUse.setDown(false));
        }
        add(1, () -> game.player.getInventory().selected = 0);

        // Compass to a horse, with the needle turning after it
        stand(-10, 0, -20, 180, 0);
        add(20, () -> server((level, player) -> {
            Horse horse = EntityType.HORSE.spawn(level, STAGE.offset(-10, 0, -24), MobSpawnType.COMMAND);
            horse.setNoAi(true);
            horse.setCustomName(Component.literal("Gull"));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS));
            player.setShiftKeyDown(true);
            player.interactOn(horse, InteractionHand.MAIN_HAND);
            player.setShiftKeyDown(false);
        }));
        shoot("compass");

        // Torch from a crossbow
        stand(-10, 0, -40, 180, -5);
        add(10, () -> server((level, player) -> {
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH, 5));
            ItemStack crossbow = new ItemStack(Items.CROSSBOW);
            crossbow.set(DataComponents.CHARGED_PROJECTILES, net.minecraft.world.item.component.ChargedProjectiles.of(new ItemStack(Items.ARROW)));
            player.setItemInHand(InteractionHand.MAIN_HAND, crossbow);
        }));
        add(3, () -> game.gameMode.useItem(game.player, InteractionHand.MAIN_HAND));
        shoot("torch-flying");
        add(10, () -> {
        });
        shoot("torch-placed");
        add(20, () -> game.setScreen(new net.neoforged.neoforge.client.gui.ConfigurationScreen(net.neoforged.fml.ModList.get().getModContainerById(MoreUseful.ID).get(), null)));
        shoot("config");
        add(5, () -> game.setScreen(null));
        logo(game);
    }

    /** The scene for the logo and the description: much of what the mod does in one place. */
    private static void logo(Minecraft game) {
        add(30, () -> server((level, player) -> {
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            BlockPos at = STAGE.offset(-40, 0, 0);
            for (int x = -7; x <= 7; x++) for (int z = -2; z <= 8; z++) level.setBlockAndUpdate(at.offset(x, -1, z), (z > 3 ? Blocks.SPRUCE_PLANKS : Blocks.GRASS_BLOCK).defaultBlockState());
            for (int x = -7; x <= 7; x++) for (int y = 0; y < 7; y++) {
                boolean post = Math.abs(x) % 4 == 3;
                level.setBlockAndUpdate(at.offset(x, y, 5), (post ? Blocks.STRIPPED_SPRUCE_LOG : y < 2 ? (x + y) % 3 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS : Blocks.WHITE_TERRACOTTA).defaultBlockState());
            }
            for (int x : new int[] {-2, 2}) level.setBlockAndUpdate(at.offset(x, 2, 4), Blocks.WALL_TORCH.defaultBlockState().setValue(net.minecraft.world.level.block.WallTorchBlock.FACING, Direction.NORTH));
            int[] colors = {0x3AB3DA, 0xF38BAA};
            for (int i = 0; i < 2; i++) {
                BlockPos pot = at.offset(i == 0 ? 2 : -2, 0, 3);
                level.setBlockAndUpdate(pot, MoreUseful.MIXED_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
                ((MixedCauldronBlockEntity) level.getBlockEntity(pot)).fill(colors[i]);
            }
            var stand = new net.minecraft.world.entity.decoration.ArmorStand(level, at.getX() + 0.5, at.getY(), at.getZ() + 2.5);
            stand.setYRot(180);
            stand.setShowArms(true);
            stand.setNoBasePlate(true);
            stand.setRightArmPose(new net.minecraft.core.Rotations(-55, 0, 0));
            stand.setLeftArmPose(new net.minecraft.core.Rotations(-70, 0, 0));
            stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
            stand.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, new ItemStack(Items.TORCH));
            int blue = 0x3AB3DA;
            for (var worn : List.of(java.util.Map.entry(net.minecraft.world.entity.EquipmentSlot.CHEST, Items.LEATHER_CHESTPLATE), java.util.Map.entry(net.minecraft.world.entity.EquipmentSlot.LEGS, Items.LEATHER_LEGGINGS), java.util.Map.entry(net.minecraft.world.entity.EquipmentSlot.FEET, Items.LEATHER_BOOTS), java.util.Map.entry(net.minecraft.world.entity.EquipmentSlot.HEAD, Items.LEATHER_HELMET))) {
                ItemStack stack = new ItemStack(worn.getValue());
                stack.set(DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(blue, true));
                stand.setItemSlot(worn.getKey(), stack);
            }
            level.addFreshEntity(stand);
        }));
        fly(true);
        stand(-39.5, 1.1, -1.1, 0, 7);
        gui(true);
        add(40, () -> game.getToasts().clear());
        shoot("logo");
        gui(false);
    }

    private static Boat boat(ServerLevel level, int x, int z, Boat.Type type) {
        Boat boat = new Boat(level, STAGE.getX() + x + 0.5, STAGE.getY(), STAGE.getZ() + z + 0.5);
        boat.setVariant(type);
        level.addFreshEntity(boat);
        return boat;
    }
}
