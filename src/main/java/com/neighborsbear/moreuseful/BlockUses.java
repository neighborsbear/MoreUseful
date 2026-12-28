package com.neighborsbear.moreuseful;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Items used on blocks that turn them into another block. */
public final class BlockUses {
    /** Tells the neighbours nothing, so that the other half of a bed does not fall off while its first half changes. */
    private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private BlockUses() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || event.getUseItem() == TriState.FALSE) return;
        Player player = event.getEntity();
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (player.isSpectator() || !player.mayUseItemAt(pos, event.getFace() == null ? net.minecraft.core.Direction.UP : event.getFace(), stack)) return;
        boolean sneaking = player.isSecondaryUseActive();

        BlockState now;
        if (stack.is(Items.SPONGE)) {
            placeOnWater(event, stack);
        } else if (!sneaking && stack.is(Items.SLIME_BALL) && state.is(Blocks.PISTON) && !state.getValue(PistonBaseBlock.EXTENDED) && Settings.SLIME_PISTON.get()) {
            turn(event, Blocks.STICKY_PISTON.withPropertiesOf(state), SoundEvents.SLIME_BLOCK_PLACE, 1);
        } else if (!sneaking && stack.is(Items.WET_SPONGE) && state.is(Blocks.STICKY_PISTON) && !state.getValue(PistonBaseBlock.EXTENDED) && Settings.SLIME_PISTON.get()) {
            turn(event, Blocks.PISTON.withPropertiesOf(state), SoundEvents.SLIME_BLOCK_BREAK, 0);
        } else if (!sneaking && stack.getItem() instanceof DyeItem dye && Settings.DYE_PLACED.get() && (now = dyed(state, dye.getDyeColor())) != null) {
            dye(event, state, now);
        } else if (stack.is(Items.BRUSH) && Settings.SCRUB_MOSS.get() && (now = scrubbed(state)) != null) {
            turn(event, now, SoundEvents.BRUSH_GENERIC, 0);
            if (!level.isClientSide) {
                level.levelEvent(2001, pos, Block.getId(Blocks.MOSS_BLOCK.defaultBlockState()));
                Use.wear(stack, player, event.getHand());
            }
        } else if (sneaking && stack.is(Items.VINE) && Settings.GROW_MOSS.get() && (now = mossy(state)) != null) {
            turn(event, now, SoundEvents.VINE_PLACE, 1);
        } else if (!sneaking && stack.is(Items.SOUL_SAND) && state.is(Blocks.CAMPFIRE) && Settings.SOUL_CAMPFIRE.get()) {
            soulCampfire(event, state);
        } else if (Settings.FIRE_ASPECT_LIGHTS.get() && canLight(state) && Use.has(stack, Enchantments.FIRE_ASPECT)) {
            turn(event, state.setValue(BlockStateProperties.LIT, true), SoundEvents.FLINTANDSTEEL_USE, 0);
            if (!level.isClientSide) Use.wear(stack, player, event.getHand());
        } else if (sneaking && stack.is(Items.IRON_INGOT) && (state.is(Blocks.CHIPPED_ANVIL) || state.is(Blocks.DAMAGED_ANVIL)) && Settings.REPAIR_ANVIL.get()) {
            int iron = Settings.ANVIL_IRON.get();
            if (stack.getCount() < iron && !player.hasInfiniteMaterials()) {
                Use.done(event);
                if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.moreuseful.anvil_iron", iron), true);
                return;
            }
            Block better = state.is(Blocks.DAMAGED_ANVIL) ? Blocks.CHIPPED_ANVIL : Blocks.ANVIL;
            turn(event, better.defaultBlockState().setValue(AnvilBlock.FACING, state.getValue(AnvilBlock.FACING)), SoundEvents.ANVIL_USE, iron);
        }
    }

    private static void turn(PlayerInteractEvent.RightClickBlock event, BlockState now, SoundEvent sound, int consume) {
        Use.done(event);
        Level level = event.getLevel();
        if (level.isClientSide) return;
        level.setBlockAndUpdate(event.getPos(), now);
        level.gameEvent(event.getEntity(), GameEvent.BLOCK_CHANGE, event.getPos());
        Use.sound(level, event.getPos(), sound);
        if (consume > 0) event.getItemStack().consume(consume, event.getEntity());
    }

    // Dye

    /** @return the same bed or wool in another colour, by its name, so that those of other mods work as well */
    static BlockState dyed(BlockState state, DyeColor color) {
        if (!state.is(BlockTags.BEDS) && !state.is(BlockTags.WOOL)) return null;
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        for (DyeColor old : DyeColor.values()) {
            // "light_blue_wool" must not be taken for a blue one, and so the name has to begin with the colour.
            if (!id.getPath().startsWith(old.getName() + "_") || old == color) continue;
            Block block = find(id.withPath(color.getName() + id.getPath().substring(old.getName().length())));
            if (block != null) return block.withPropertiesOf(state);
        }
        return null;
    }

    private static Block find(ResourceLocation id) {
        return BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
    }

    private static void dye(PlayerInteractEvent.RightClickBlock event, BlockState state, BlockState now) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        if (!(state.getBlock() instanceof BedBlock)) {
            turn(event, now, SoundEvents.DYE_USE, 1);
            return;
        }
        Use.done(event);
        if (level.isClientSide) return;
        BlockPos other = pos.relative(BedBlock.getConnectedDirection(state));
        BlockState half = level.getBlockState(other);
        level.setBlock(pos, now, QUIETLY);
        if (half.is(state.getBlock())) level.setBlock(other, now.getBlock().withPropertiesOf(half), QUIETLY);
        level.gameEvent(event.getEntity(), GameEvent.BLOCK_CHANGE, pos);
        Use.sound(level, pos, SoundEvents.DYE_USE);
        event.getItemStack().consume(1, event.getEntity());
    }

    // Moss

    static BlockState scrubbed(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (!id.getPath().contains("mossy_")) return null;
        Block clean = find(id.withPath(id.getPath().replaceFirst("mossy_", "")));
        return clean == null ? null : clean.withPropertiesOf(state);
    }

    static BlockState mossy(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        boolean infested = id.getPath().startsWith("infested_");
        String plain = infested ? id.getPath().substring(9) : id.getPath();
        Block mossy = find(id.withPath((infested ? "infested_mossy_" : "mossy_") + plain));
        return mossy == null ? null : mossy.withPropertiesOf(state);
    }

    // Fire

    private static boolean canLight(BlockState state) {
        return CampfireBlock.canLight(state) || CandleBlock.canLight(state) || CandleCakeBlock.canLight(state)
                || state.getBlock() instanceof AbstractCandleBlock && state.hasProperty(BlockStateProperties.LIT) && !state.getValue(BlockStateProperties.LIT)
                && !(state.hasProperty(BlockStateProperties.WATERLOGGED) && state.getValue(BlockStateProperties.WATERLOGGED));
    }

    private static void soulCampfire(PlayerInteractEvent.RightClickBlock event, BlockState state) {
        Level level = event.getLevel();
        CompoundTag food = null;
        // What is cooking on it stays there.
        if (!level.isClientSide && level.getBlockEntity(event.getPos()) instanceof CampfireBlockEntity fire) {
            food = fire.saveWithoutMetadata(level.registryAccess());
            fire.clearContent();
        }
        turn(event, Blocks.SOUL_CAMPFIRE.withPropertiesOf(state), SoundEvents.SOUL_SAND_PLACE, 1);
        if (food != null && level.getBlockEntity(event.getPos()) instanceof CampfireBlockEntity fire) {
            fire.loadWithComponents(food, level.registryAccess());
            fire.setChanged();
            level.sendBlockUpdated(event.getPos(), state, fire.getBlockState(), Block.UPDATE_ALL);
        }
    }

    // Sponge

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onUseInAir(PlayerInteractEvent.RightClickItem event) {
        if (!event.getItemStack().is(Items.SPONGE)) return;
        InteractionResult result = placeOnWater(event, event.getItemStack());
        if (result != null) event.setCancellationResult(result);
    }

    private static InteractionResult placeOnWater(PlayerInteractEvent event, ItemStack sponge) {
        Player player = event.getEntity();
        if (!Settings.SPONGE_ON_WATER.get() || player.isEyeInFluid(FluidTags.WATER)) return null;
        if (!(player.pick(player.blockInteractionRange(), 1, true) instanceof BlockHitResult hit)) return null;
        BlockState water = event.getLevel().getBlockState(hit.getBlockPos());
        if (!(water.getBlock() instanceof LiquidBlock) || !water.getFluidState().is(FluidTags.WATER) || !player.mayUseItemAt(hit.getBlockPos(), hit.getDirection(), sponge)) return null;
        InteractionResult result = sponge.useOn(new UseOnContext(player, event.getHand(), hit));
        if (!result.consumesAction()) return null;
        if (event instanceof PlayerInteractEvent.RightClickBlock block) {
            block.setCanceled(true);
            block.setCancellationResult(result);
        } else if (event instanceof PlayerInteractEvent.RightClickItem item) {
            item.setCanceled(true);
        }
        return result;
    }
}
