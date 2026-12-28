package com.neighborsbear.moreuseful;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.GlowItemFrame;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Every feature used by a player in the game. */
@GameTestHolder(MoreUseful.ID)
@PrefixGameTestTemplate(false)
public final class FeatureTests {
    private static final String EMPTY = "empty";
    private static final BlockPos MID = new BlockPos(4, 2, 4);

    private final GameTestHelper t;
    private ServerPlayer player;
    private final ServerLevel level;

    private FeatureTests(GameTestHelper t) {
        this.t = t;
        level = t.getLevel();
        player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "tester"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.getAbilities().flying = false;
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) t.setBlock(x, 1, z, Blocks.STONE);
        at(4.5, 2, 1.5);
    }

    private void at(double x, double y, double z) {
        player.moveTo(t.absoluteVec(new Vec3(x, y, z)));
    }

    private ItemStack hold(Item item, int count) {
        return hold(new ItemStack(item, count));
    }

    private ItemStack hold(ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    private ItemStack held() {
        return player.getMainHandItem();
    }

    private void click(BlockPos pos, Direction side, boolean sneaking) {
        BlockPos at = t.absolutePos(pos);
        player.setShiftKeyDown(sneaking);
        player.gameMode.useItemOn(player, level, held(), InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter().relative(side, 0.5), side, at, false));
        player.setShiftKeyDown(false);
    }

    private void click(BlockPos pos) {
        click(pos, Direction.UP, false);
    }

    private void click(Entity entity, boolean sneaking) {
        player.setShiftKeyDown(sneaking);
        if (CommonHooks.onInteractEntityAt(player, entity, entity.position(), InteractionHand.MAIN_HAND) == null) player.interactOn(entity, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
    }

    private ItemStack enchanted(Item item, ResourceKey<Enchantment> enchantment) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(enchantment), 1);
        return stack;
    }

    private void same(Object got, Object wanted, String what) {
        t.assertTrue(wanted.equals(got), what + ": wanted " + wanted + " but got " + got);
    }

    private int carried(Item item) {
        return player.getInventory().countItem(item);
    }

    private void end() {
        player.discard();
        t.succeed();
    }

    /** Shoots level at the middle of the box from its edge. */
    private void shoot(ItemStack weapon, Item offhand, int count) {
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(offhand, count));
        hold(weapon);
        player.setYRot(0);
        player.setXRot(0);
        player.getInventory().setItem(20, new ItemStack(Items.ARROW, 8));
        if (weapon.is(Items.CROSSBOW)) {
            weapon.releaseUsing(level, player, weapon.getUseDuration(player) - 40);
            t.assertTrue(net.minecraft.world.item.CrossbowItem.isCharged(weapon), "crossbow is not charged");
            weapon.use(level, player, InteractionHand.MAIN_HAND);
        } else {
            weapon.releaseUsing(level, player, weapon.getUseDuration(player) - 25);
        }
    }

    // 1
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void leadCrossbow(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, 4.5F, 2, 6.5F);
        f.shoot(new ItemStack(Items.CROSSBOW), Items.LEAD, 2);
        helper.succeedWhen(() -> {
            helper.assertTrue(cow.getLeashHolder() == f.player, "cow is not on the lead");
            f.same(f.player.getOffhandItem().getCount(), 1, "leads left");
            f.same(cow.getHealth(), cow.getMaxHealth(), "health");
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void leadReelsIn(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        Cow cow = helper.spawn(EntityType.COW, 4, 14, 7);
        // Above the other tests, where nothing is in the way.
        f.at(4.5, 14, -12);
        f.player.setNoGravity(true);
        cow.setNoGravity(true);
        cow.setLeashedTo(f.player, true);
        cow.getPersistentData().putInt("moreuseful:reeling", 300);
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(cow.isLeashed(), "lead snapped");
            helper.assertTrue(cow.distanceTo(f.player) <= 10, "still " + cow.distanceTo(f.player) + " away");
            f.end();
        });
    }

    // 2
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void torchCrossbow(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        for (int y = 2; y < 6; y++) helper.setBlock(4, y, 7, Blocks.STONE);
        f.shoot(new ItemStack(Items.CROSSBOW), Items.TORCH, 3);
        helper.succeedWhen(() -> {
            boolean placed = false;
            for (int y = 2; y < 6; y++) placed |= helper.getBlockState(new BlockPos(4, y, 6)).is(Blocks.WALL_TORCH);
            StringBuilder there = new StringBuilder();
            for (int y = 2; y < 6; y++) there.append(helper.getBlockState(new BlockPos(4, y, 6)).getBlock()).append(' ');
            helper.getEntities(EntityType.ITEM).forEach(item -> there.append(item.getItem()).append(' '));
            helper.assertTrue(placed, "no torch on the wall but " + there);
            f.same(f.player.getOffhandItem().getCount(), 2, "torches left");
        });
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void torchCrossbowOnMob(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        for (int y = 2; y < 6; y++) helper.setBlock(4, y, 7, Blocks.STONE);
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, 4.5F, 2, 5.5F);
        f.shoot(new ItemStack(Items.CROSSBOW), Items.TORCH, 3);
        helper.succeedWhen(() -> {
            helper.assertTrue(cow.isOnFire() && cow.getHealth() < cow.getMaxHealth(), "cow is not burning");
            for (int y = 2; y < 6; y++) helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, y, 6));
            f.same(f.player.getOffhandItem().getCount(), 2, "torches left");
        });
    }

    // 3
    @GameTest(template = EMPTY)
    public static void torchBow(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        for (int y = 2; y < 6; y++) helper.setBlock(4, y, 7, Blocks.STONE);
        f.shoot(new ItemStack(Items.BOW), Items.TORCH, 3);
        List<Arrow> arrows = f.level.getEntitiesOfClass(Arrow.class, f.player.getBoundingBox().inflate(4));
        helper.assertTrue(arrows.size() == 1 && arrows.getFirst().isOnFire(), "no burning arrow");
        f.same(f.player.getOffhandItem().getCount(), 2, "torches left");
        f.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        f.shoot(f.enchanted(Items.BOW, Enchantments.FLAME), Items.TORCH, 3);
        f.same(f.player.getOffhandItem().getCount(), 3, "torches left with Flame");
        helper.runAfterDelay(10, () -> {
            for (int y = 2; y < 6; y++) helper.assertBlockPresent(Blocks.AIR, new BlockPos(4, y, 6));
            f.end();
        });
    }

    // 23
    @GameTest(template = EMPTY)
    public static void infinityWithoutArrow(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        for (Item weapon : List.of(Items.BOW, Items.CROSSBOW)) {
            f.hold(new ItemStack(weapon));
            helper.assertTrue(f.player.getProjectile(f.held()).isEmpty(), "arrow out of nothing");
            ItemStack stack = f.hold(f.enchanted(weapon, Enchantments.INFINITY));
            helper.assertTrue(stack.use(f.level, f.player, InteractionHand.MAIN_HAND).getResult().consumesAction(), weapon + " cannot be drawn");
            f.player.stopUsingItem();
            stack.releaseUsing(f.level, f.player, stack.getUseDuration(f.player) - 40);
            if (weapon == Items.CROSSBOW) stack.use(f.level, f.player, InteractionHand.MAIN_HAND);
            List<Arrow> arrows = f.level.getEntitiesOfClass(Arrow.class, f.player.getBoundingBox().inflate(4));
            f.same(arrows.size(), 1, "arrows shot by " + weapon);
            helper.assertTrue(arrows.getFirst().pickup != net.minecraft.world.entity.projectile.AbstractArrow.Pickup.ALLOWED, "arrow can be picked up");
            arrows.forEach(Entity::discard);
        }
        f.end();
    }

    // 4
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void eyeInTheEnd(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        ServerLevel end = f.level.getServer().getLevel(Level.END);
        BlockPos gate = new BlockPos(1000, 70, 1000);
        end.getChunk(gate);
        end.setBlockAndUpdate(gate, Blocks.END_GATEWAY.defaultBlockState());
        same(helper, EndEyes.nearest(end, gate.offset(40, 0, 0)), gate, "nearest gateway");
        for (int x = 61; x <= 66; x++) end.setChunkForced(x, 62, true);
        f.player = new FakePlayer(end, f.player.getGameProfile());
        f.player.moveTo(1040, 80, 1000);
        f.hold(Items.ENDER_EYE, 2);
        f.player.gameMode.useItem(f.player, end, f.held(), InteractionHand.MAIN_HAND);
        f.same(f.held().getCount(), 1, "eyes left");
        end.removeBlock(gate, false);
        helper.assertFalse(gate.equals(EndEyes.nearest(end, gate.offset(40, 0, 0))), "a gateway that is gone was found");
        // The place around the player is only just being loaded, and the eye waits for it.
        helper.succeedWhen(() -> {
            List<EyeOfEnder> eyes = end.getEntitiesOfClass(EyeOfEnder.class, f.player.getBoundingBox().inflate(30));
            f.same(eyes.size(), 1, "eyes in the air");
            helper.assertTrue(eyes.getFirst().getX() < 1039, "the eye does not fly to the gateway");
            f.player.discard();
        });
    }

    private static void same(GameTestHelper t, Object got, Object wanted, String what) {
        t.assertTrue(wanted.equals(got), what + ": wanted " + wanted + " but got " + got);
    }

    // 5
    @GameTest(template = EMPTY)
    public static void spyglass(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        // The very corner of a map, where it is easy to be off by one.
        BlockPos seen = new BlockPos(Math.floorDiv(f.player.getBlockX(), 128) * 128 + 64, f.player.getBlockY(), Math.floorDiv(f.player.getBlockZ(), 128) * 128 + 64);
        f.player.moveTo(seen.getX() + 5, seen.getY(), seen.getZ() + 5);
        ItemStack map = MapItem.create(f.level, seen.getX(), seen.getZ(), (byte) 0, true, false);
        f.player.getInventory().setItem(20, map);
        Maps.mark(f.player, seen);
        helper.assertTrue(map.get(DataComponents.MAP_DECORATIONS).decorations().isEmpty(), "marked without a spyglass");
        f.hold(Items.SPYGLASS, 1);
        f.player.startUsingItem(InteractionHand.MAIN_HAND);
        Maps.mark(f.player, seen);
        ItemStack marked = f.player.getInventory().getItem(20);
        helper.assertTrue(marked.has(DataComponents.MAP_DECORATIONS) && marked.get(DataComponents.MAP_DECORATIONS).decorations().size() == 1, "not marked");
        f.end();
    }

    // 6
    @GameTest(template = EMPTY)
    public static void compassToBed(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        f.bed(Blocks.RED_BED);
        f.hold(Items.COMPASS, 2);
        f.click(MID, Direction.UP, true);
        f.same(f.held().getCount(), 1, "plain compasses left");
        ItemStack compass = f.compass();
        f.same(compass.get(DataComponents.LODESTONE_TRACKER).target(), Optional.of(GlobalPos.of(f.level.dimension(), helper.absolutePos(MID.north()))), "target");
        Compasses.refresh(f.player, compass);
        helper.assertTrue(compass.get(DataComponents.LODESTONE_TRACKER).target().isPresent(), "bed lost");
        helper.setBlock(MID.north(), Blocks.AIR);
        Compasses.refresh(f.player, compass);
        helper.assertTrue(compass.get(DataComponents.LODESTONE_TRACKER).target().isEmpty(), "still points to a broken bed");
        f.end();
    }

    private void bed(Block bed) {
        t.setBlock(MID, bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
        t.setBlock(MID.north(), bed.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
    }

    private ItemStack compass() {
        for (ItemStack stack : player.getInventory().items) if (stack.has(DataComponents.LODESTONE_TRACKER)) return stack;
        t.fail("no compass that points somewhere");
        return ItemStack.EMPTY;
    }

    // 7
    @GameTest(template = EMPTY)
    public static void compassToMounts(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        Horse horse = helper.spawnWithNoFreeWill(EntityType.HORSE, 6.5F, 2, 6.5F);
        Boat boat = helper.spawn(EntityType.BOAT, 3, 2, 4);
        for (Entity target : List.of(horse, boat)) {
            f.hold(Items.COMPASS, 1);
            f.click(target, true);
            ItemStack compass = f.held();
            helper.assertTrue(compass.has(DataComponents.LODESTONE_TRACKER), "compass did not take " + target);
            f.same(compass.get(DataComponents.LODESTONE_TRACKER).target().get().pos(), target.blockPosition(), "target");
            target.setPos(target.position().add(0, 6, 0));
            Compasses.refresh(f.player, compass);
            f.same(compass.get(DataComponents.LODESTONE_TRACKER).target().get().pos(), target.blockPosition(), "target after moving");
            target.discard();
            Compasses.refresh(f.player, compass);
            helper.assertTrue(compass.get(DataComponents.LODESTONE_TRACKER).target().isEmpty(), "still points to what is gone");
        }
        f.end();
    }

    // 8, 27
    @GameTest(template = EMPTY)
    public static void frames(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        ItemFrame frame = new ItemFrame(f.level, helper.absolutePos(MID), Direction.UP);
        ItemStack map = MapItem.create(f.level, 0, 0, (byte) 0, true, false);
        frame.setItem(map.copy());
        f.level.addFreshEntity(frame);
        f.hold(Items.MAP, 2);
        f.click(frame, true);
        f.same(f.held().getCount(), 1, "empty maps left");
        f.same(f.carried(Items.FILLED_MAP), 1, "copies");
        helper.assertTrue(f.player.getInventory().contains(s -> ItemStack.isSameItemSameComponents(s, map)), "copy differs");
        f.same(frame.getRotation(), 0, "frame turned");

        f.hold(Items.GLOW_INK_SAC, 2);
        f.click(frame, false);
        f.same(f.held().getCount(), 1, "ink sacs left");
        List<GlowItemFrame> glowing = f.level.getEntitiesOfClass(GlowItemFrame.class, frame.getBoundingBox().inflate(0.5));
        f.same(glowing.size(), 1, "glow frames");
        helper.assertTrue(glowing.getFirst().getItem().is(Items.FILLED_MAP) && frame.isRemoved(), "map lost");
        f.same(helper.getEntities(EntityType.ITEM).size(), 0, "things dropped");
        f.end();
    }

    // 9
    @GameTest(template = EMPTY)
    public static void featherFalling(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        helper.setBlock(MID, Blocks.FARMLAND);
        BlockPos at = helper.absolutePos(MID);
        f.player.setItemSlot(EquipmentSlot.FEET, f.enchanted(Items.IRON_BOOTS, Enchantments.FEATHER_FALLING));
        for (int i = 0; i < 20; i++) Blocks.FARMLAND.fallOn(f.level, f.level.getBlockState(at), at, f.player, 5);
        helper.assertBlockPresent(Blocks.FARMLAND, MID);
        f.player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        for (int i = 0; i < 20; i++) Blocks.FARMLAND.fallOn(f.level, f.level.getBlockState(at), at, f.player, 5);
        helper.assertBlockPresent(Blocks.DIRT, MID);
        f.end();
    }

    // 10, 11
    @GameTest(template = EMPTY)
    public static void nameAndLoad(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        Boat boat = helper.spawn(EntityType.BOAT, 2, 2, 5);
        boat.setVariant(Boat.Type.CHERRY);
        Minecart cart = helper.spawn(EntityType.MINECART, 6, 2, 5);
        ItemStack tag = new ItemStack(Items.NAME_TAG, 3);
        tag.set(DataComponents.CUSTOM_NAME, Component.literal("Gull"));
        f.hold(tag);
        f.click(boat, false);
        f.click(cart, false);
        f.same(f.held().getCount(), 1, "tags left");
        f.same(cart.getCustomName(), Component.literal("Gull"), "cart's name");
        f.hold(Items.CHEST, 3);
        UUID id = boat.getUUID();
        f.click(boat, false);
        f.click(cart, false);
        f.same(f.held().getCount(), 1, "chests left");
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(f.level.getEntity(id) instanceof ChestBoat loaded && loaded.getVariant() == Boat.Type.CHERRY && loaded.getCustomName().getString().equals("Gull"), "boat has no chest or is another one");
            f.same(helper.getEntities(EntityType.CHEST_MINECART).size(), 1, "carts with a chest");
            f.same(helper.getEntities(EntityType.BOAT).size() + helper.getEntities(EntityType.MINECART).size(), 0, "old ones left");
            f.end();
        });
    }

    // 12
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void towing(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {
            helper.setBlock(x, 2, z, x == 0 || z == 0 || x == 8 || z == 8 ? Blocks.STONE : Blocks.WATER);
        }
        Boat leader = helper.spawn(EntityType.BOAT, new Vec3(4.5, 3, 2.5)), boat = helper.spawn(EntityType.BOAT, new Vec3(4.5, 3, 6));
        f.at(6.5, 3, 4.5);
        f.hold(Items.CHAIN, 2);
        f.click(leader, false);
        f.click(boat, false);
        f.same(f.held().getCount(), 1, "chains left");
        f.same(boat.getData(MoreUseful.TOWED_BY), leader.getUUID(), "towed by");
        f.click(boat, false);
        f.click(leader, false);
        helper.assertFalse(leader.hasData(MoreUseful.TOWED_BY), "boats pull each other");
        leader.setNoGravity(true);
        helper.onEachTick(() -> {
            if (leader.isAlive() && helper.getTick() < 100) leader.setPos(leader.position().add(0, 0, -0.1));
        });
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(boat.getZ() < helper.absoluteVec(new Vec3(4.5, 3, 4.5)).z, "boat was not towed");
            leader.discard();
            helper.assertFalse(boat.hasData(MoreUseful.TOWED_BY), "still towed by a boat that is gone");
            f.same(helper.getEntities(EntityType.ITEM).stream().filter(i -> i.getItem().is(Items.CHAIN)).count(), 1L, "chains dropped");
            f.end();
        });
    }

    // 13, 15
    @GameTest(template = EMPTY)
    public static void saddleAndArms(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, 2.5F, 2, 5.5F);
        pig.equipSaddle(new ItemStack(Items.SADDLE), null);
        ItemStack shears = f.hold(Items.SHEARS, 1);
        f.click(pig, false);
        helper.assertFalse(pig.isSaddled(), "pig keeps its saddle");
        f.same(shears.getDamageValue(), 1, "wear");
        helper.assertItemEntityPresent(Items.SADDLE);
        ArmorStand stand = helper.spawn(EntityType.ARMOR_STAND, 6, 2, 5);
        f.hold(Items.STICK, 3);
        f.click(stand, false);
        helper.assertTrue(stand.isShowArms(), "no arms");
        f.same(f.held().getCount(), 2, "sticks left");
        f.end();
    }

    // 14
    @GameTest(template = EMPTY)
    public static void potionCauldron(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        helper.setBlock(MID, Blocks.CAULDRON);
        for (int i = 1; i <= 3; i++) {
            f.hold(PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS));
            f.click(MID);
            helper.assertTrue(f.held().is(Items.GLASS_BOTTLE), "no bottle back");
            helper.assertBlockProperty(MID, LayeredCauldronBlock.LEVEL, i);
        }
        f.hold(PotionContents.createItemStack(Items.POTION, Potions.HEALING));
        f.click(MID);
        helper.assertTrue(f.held().is(Items.POTION), "another potion was mixed in");
        f.hold(Items.GLASS_BOTTLE, 1);
        f.click(MID);
        helper.assertTrue(f.held().get(DataComponents.POTION_CONTENTS).is(Potions.SWIFTNESS), "potion did not come out again");
        helper.assertBlockProperty(MID, LayeredCauldronBlock.LEVEL, 2);
        f.hold(Items.ARROW, 40);
        f.click(MID);
        f.same(f.carried(Items.TIPPED_ARROW), 32, "tipped arrows");
        f.same(f.carried(Items.ARROW), 8, "arrows left");
        helper.assertBlockPresent(Blocks.CAULDRON, MID);
        f.hold(PotionContents.createItemStack(Items.POTION, Potions.WATER));
        f.click(MID);
        helper.assertBlockPresent(Blocks.WATER_CAULDRON, MID);
        f.end();
    }

    // 29, 30
    @GameTest(template = EMPTY)
    public static void dyeCauldron(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        helper.setBlock(MID, Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        f.hold(Items.RED_DYE, 2);
        f.click(MID);
        MixedCauldronBlockEntity mix = helper.getBlockEntity(MID);
        f.same(mix.color(), DyeColor.RED.getTextureDiffuseColor() & 0xFFFFFF, "colour");
        f.hold(Items.LEATHER_BOOTS, 1);
        f.click(MID);
        f.same(f.held().get(DataComponents.DYED_COLOR).rgb(), mix.color(), "boots");
        helper.assertBlockProperty(MID, LayeredCauldronBlock.LEVEL, 2);
        int red = mix.color();
        f.hold(Items.YELLOW_DYE, 1);
        f.click(MID);
        helper.assertTrue(mix.color() != red, "colours do not mix");
        f.hold(Items.WATER_BUCKET, 1);
        f.click(MID);
        helper.assertBlockPresent(Blocks.WATER_CAULDRON, MID);
        f.hold(MapItem.create(f.level, 0, 0, (byte) 0, true, false));
        f.click(MID);
        helper.assertTrue(f.held().is(Items.MAP), "map is not washed");
        helper.assertBlockProperty(MID, LayeredCauldronBlock.LEVEL, 2);
        f.end();
    }

    // 16, 17, 19, 26
    @GameTest(template = EMPTY)
    public static void blocks(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        helper.setBlock(MID, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
        f.hold(Items.SLIME_BALL, 2);
        f.click(MID);
        helper.assertBlockPresent(Blocks.STICKY_PISTON, MID);
        helper.assertBlockProperty(MID, PistonBaseBlock.FACING, Direction.EAST);
        f.same(f.held().getCount(), 1, "slime left");
        f.hold(Items.WET_SPONGE, 1);
        f.click(MID);
        helper.assertBlockPresent(Blocks.PISTON, MID);

        f.bed(Blocks.RED_BED);
        f.hold(Items.LIGHT_BLUE_DYE, 2);
        f.click(MID);
        helper.assertBlockPresent(Blocks.LIGHT_BLUE_BED, MID);
        helper.assertBlockPresent(Blocks.LIGHT_BLUE_BED, MID.north());
        helper.assertBlockProperty(MID, BedBlock.PART, BedPart.FOOT);
        helper.assertTrue(helper.getEntities(EntityType.ITEM).isEmpty(), "bed fell apart");
        BlockPos wool = new BlockPos(7, 2, 7);
        helper.setBlock(wool, Blocks.LIGHT_BLUE_WOOL);
        f.hold(Items.BLUE_DYE, 1);
        f.click(wool);
        helper.assertBlockPresent(Blocks.BLUE_WOOL, wool);

        helper.setBlock(wool, Blocks.STONE_BRICKS);
        f.hold(Items.VINE, 2);
        f.click(wool, Direction.UP, true);
        helper.assertBlockPresent(Blocks.MOSSY_STONE_BRICKS, wool);
        f.same(f.held().getCount(), 1, "vines left");
        ItemStack brush = f.hold(Items.BRUSH, 1);
        f.click(wool);
        helper.assertBlockPresent(Blocks.STONE_BRICKS, wool);
        f.same(brush.getDamageValue(), 1, "wear");
        f.end();
    }

    // 24, 28
    @GameTest(template = EMPTY)
    public static void campfires(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        helper.setBlock(MID, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        f.hold(f.enchanted(Items.IRON_SWORD, Enchantments.FIRE_ASPECT));
        f.click(MID);
        helper.assertBlockProperty(MID, CampfireBlock.LIT, true);
        helper.setBlock(6, 2, 6, Blocks.CANDLE);
        f.click(new BlockPos(6, 2, 6));
        helper.assertBlockProperty(new BlockPos(6, 2, 6), CampfireBlock.LIT, true);
        f.same(f.held().getDamageValue(), 2, "wear");
        CampfireBlockEntity fire = helper.getBlockEntity(MID);
        fire.placeFood(f.player, new ItemStack(Items.BEEF), 600);
        f.hold(Items.SOUL_SAND, 2);
        f.click(MID);
        helper.assertBlockPresent(Blocks.SOUL_CAMPFIRE, MID);
        CampfireBlockEntity soul = helper.getBlockEntity(MID);
        helper.assertTrue(soul.getItems().getFirst().is(Items.BEEF), "food lost");
        helper.assertTrue(helper.getEntities(EntityType.ITEM).isEmpty(), "food fell off");
        f.end();
    }

    // 25, 32
    @GameTest(template = EMPTY)
    public static void anvilAndSponge(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        helper.setBlock(MID, Blocks.DAMAGED_ANVIL);
        f.hold(Items.IRON_INGOT, 25);
        f.click(MID, Direction.UP, true);
        helper.assertBlockPresent(Blocks.CHIPPED_ANVIL, MID);
        f.click(MID, Direction.UP, true);
        helper.assertBlockPresent(Blocks.ANVIL, MID);
        f.same(f.held().getCount(), 5, "iron left");

        for (int x = 3; x < 6; x++) for (int z = 3; z < 6; z++) {
            helper.setBlock(x, 1, z, Blocks.WATER);
            helper.setBlock(x, 0, z, Blocks.STONE);
            helper.setBlock(x, 2, z, Blocks.AIR);
        }
        f.at(4.5, 2, 2.5);
        f.player.setXRot(60);
        f.player.setYRot(0);
        f.player.setYHeadRot(0);
        f.hold(Items.SPONGE, 2);
        f.player.gameMode.useItem(f.player, f.level, f.held(), InteractionHand.MAIN_HAND);
        f.same(f.held().getCount(), 1, "sponges left");
        int wet = 0;
        for (int x = 3; x < 6; x++) for (int z = 3; z < 6; z++) if (helper.getBlockState(new BlockPos(x, 1, z)).is(Blocks.WET_SPONGE)) wet++;
        f.same(wet, 1, "wet sponges");
        f.end();
    }

    // 18
    @GameTest(template = EMPTY)
    public static void boneMeal(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        helper.setBlock(MID.below(), Blocks.SAND);
        helper.setBlock(MID, Blocks.CACTUS);
        f.hold(Items.BONE_MEAL, 10);
        for (int i = 0; i < 4; i++) f.click(MID);
        helper.assertBlockPresent(Blocks.CACTUS, MID.above(2));
        helper.assertBlockPresent(Blocks.AIR, MID.above(3));
        f.same(f.held().getCount(), 8, "bone meal left after the cactus");
        BlockPos wart = new BlockPos(7, 2, 7);
        helper.setBlock(wart.below(), Blocks.SOUL_SAND);
        helper.setBlock(wart, Blocks.NETHER_WART);
        for (int i = 0; i < 5; i++) f.click(wart);
        helper.assertBlockProperty(wart, NetherWartBlock.AGE, 3);
        f.same(f.held().getCount(), 5, "bone meal left after the wart");
        f.end();
    }

    // 22
    @GameTest(template = EMPTY)
    public static void hoeHarvest(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        helper.setBlock(MID.below(), Blocks.FARMLAND);
        helper.setBlock(MID, ((CropBlock) Blocks.WHEAT).getStateForAge(6));
        ItemStack hoe = f.hold(Items.IRON_HOE, 1);
        f.click(MID);
        helper.assertBlockProperty(MID, CropBlock.AGE, 6);
        helper.setBlock(MID, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        f.click(MID);
        helper.assertBlockProperty(MID, CropBlock.AGE, 0);
        helper.assertItemEntityPresent(Items.WHEAT);
        f.same(hoe.getDamageValue(), 1, "wear");
        BlockPos wart = new BlockPos(7, 2, 7);
        helper.setBlock(wart.below(), Blocks.SOUL_SAND);
        helper.setBlock(wart, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
        f.click(wart);
        helper.assertBlockProperty(wart, NetherWartBlock.AGE, 0);
        helper.assertItemEntityPresent(Items.NETHER_WART);
        f.end();
    }

    // 20, 21, 33, 34
    @GameTest(template = EMPTY)
    public static void recipes(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        helper.assertTrue(new ItemStack(Items.BLAZE_POWDER).getBurnTime(RecipeType.SMELTING) == 1200, "blaze powder does not burn");
        for (Item[] pair : new Item[][] {{Items.RAW_IRON_BLOCK, Items.IRON_BLOCK}, {Items.RAW_GOLD_BLOCK, Items.GOLD_BLOCK}, {Items.RAW_COPPER_BLOCK, Items.COPPER_BLOCK}}) {
            for (RecipeType<? extends net.minecraft.world.item.crafting.AbstractCookingRecipe> type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
                f.same(f.level.getRecipeManager().getRecipeFor(type, new SingleRecipeInput(new ItemStack(pair[0])), f.level).map(r -> r.value().getResultItem(f.level.registryAccess()).getItem()).orElse(Items.AIR), pair[1], "smelted " + pair[0]);
            }
        }
        f.crafts(2, 1, List.of(Items.TORCH, Items.STICK), Items.TORCH, 2);
        f.crafts(1, 2, List.of(Items.OAK_SLAB, Items.OAK_SLAB), Items.OAK_PLANKS, 1);
        f.crafts(2, 1, List.of(Items.OAK_SLAB, Items.OAK_SLAB), Items.OAK_PLANKS, 1);
        f.crafts(1, 2, List.of(Items.STONE_BRICK_SLAB, Items.STONE_BRICK_SLAB), Items.CHISELED_STONE_BRICKS, 1);
        f.crafts(2, 1, List.of(Items.STONE_BRICK_SLAB, Items.STONE_BRICK_SLAB), Items.STONE_BRICKS, 1);
        f.crafts(2, 1, List.of(Items.QUARTZ_SLAB, Items.QUARTZ_SLAB), Items.QUARTZ_BLOCK, 1);
        f.crafts(2, 1, List.of(Items.PURPUR_SLAB, Items.PURPUR_SLAB), Items.PURPUR_BLOCK, 1);
        // Every slab of the game that is made from three blocks.
        int without = 0;
        StringBuilder names = new StringBuilder();
        for (var holder : net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(net.minecraft.tags.ItemTags.SLABS)) {
            Item slab = holder.value();
            CraftingInput input = CraftingInput.of(2, 1, List.of(new ItemStack(slab), new ItemStack(slab)));
            if (f.level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, f.level).isEmpty()) {
                without++;
                names.append(slab).append(' ');
            }
        }
        org.slf4j.LoggerFactory.getLogger("moreuseful-test").info("Slabs without a way back: {} {}", without, names);
        f.end();
    }

    private void crafts(int width, int height, List<Item> items, Item wanted, int count) {
        CraftingInput input = CraftingInput.of(width, height, items.stream().map(ItemStack::new).toList());
        ItemStack got = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).map(r -> r.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
        t.assertTrue(got.is(wanted) && got.getCount() == count, items + " made " + got);
    }

    // 31
    @GameTest(template = EMPTY)
    public static void lavaBin(GameTestHelper helper) {
        FeatureTests f = new FeatureTests(helper);
        SimpleContainer chest = new SimpleContainer(27);
        chest.setItem(0, new ItemStack(Items.LAVA_BUCKET));
        ChestMenu menu = ChestMenu.threeRows(1, f.player.getInventory(), chest);
        menu.setCarried(new ItemStack(Items.COBBLESTONE, 64));
        menu.clicked(0, 1, ClickType.PICKUP, f.player);
        helper.assertTrue(menu.getCarried().isEmpty() && chest.getItem(0).is(Items.LAVA_BUCKET), "not burnt");
        menu.setCarried(new ItemStack(Items.NETHERITE_INGOT));
        menu.clicked(0, 1, ClickType.PICKUP, f.player);
        helper.assertTrue(menu.getCarried().is(Items.LAVA_BUCKET) && chest.getItem(0).is(Items.NETHERITE_INGOT), "netherite burnt");
        f.end();
    }
}
