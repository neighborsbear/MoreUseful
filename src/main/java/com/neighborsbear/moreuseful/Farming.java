package com.neighborsbear.moreuseful;

import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.BonemealEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Hoes that harvest, bone meal for every crop, and soft landings. */
public final class Farming {
    private static final int TALLEST = 3;

    private Farming() {
    }

    @SubscribeEvent
    static void onTrample(BlockEvent.FarmlandTrampleEvent event) {
        if (Settings.FEATHER_FALLING_FARMLAND.get() && event.getEntity() instanceof LivingEntity living && Use.has(living.getItemBySlot(EquipmentSlot.FEET), Enchantments.FEATHER_FALLING)) event.setCanceled(true);
    }

    // Harvest

    /** Last of all, so that a mod which harvests in its own way has done so and taken the click by now. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onHarvest(PlayerInteractEvent.RightClickBlock event) {
        ItemStack hoe = event.getItemStack();
        if (!hoe.is(ItemTags.HOES) || !Settings.hoeHarvests()) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        IntegerProperty age = ripe(state);
        Player player = event.getEntity();
        if (age == null || !player.mayUseItemAt(pos, event.getHitVec().getDirection(), hoe)) return;
        Use.done(event);
        if (!(level instanceof ServerLevel server)) return;
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) return;

        ItemStack seed = state.getCloneItemStack(event.getHitVec(), level, pos, player);
        List<ItemStack> drops = Block.getDrops(state, server, pos, level.getBlockEntity(pos), player, hoe);
        for (ItemStack drop : drops) if (drop.is(seed.getItem())) {
            drop.shrink(1);
            break;
        }
        level.levelEvent(2001, pos, Block.getId(state));
        level.setBlockAndUpdate(pos, state.setValue(age, Collections.min(age.getPossibleValues())));
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        for (ItemStack drop : drops) if (!drop.isEmpty()) Block.popResource(level, pos, drop);
        Use.wear(hoe, player, event.getHand());
    }

    /** @return what the crop counts its growth with, if it is fully grown and can be planted anew in the same place */
    static IntegerProperty ripe(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof StemBlock || block instanceof AttachedStemBlock || state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return null;
        if (!(block instanceof CropBlock) && !(block instanceof NetherWartBlock) && !(block instanceof CocoaBlock) && !state.is(BlockTags.CROPS)) return null;
        IntegerProperty age = age(state);
        if (age == null) return null;
        boolean grown = block instanceof CropBlock crop ? crop.isMaxAge(state) : state.getValue(age).equals(Collections.max(age.getPossibleValues()));
        return grown ? age : null;
    }

    private static IntegerProperty age(BlockState state) {
        for (Property<?> property : state.getProperties()) if (property instanceof IntegerProperty number && number.getName().equals("age")) return number;
        return null;
    }

    // Bone meal

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onBoneMeal(BonemealEvent event) {
        if (!Settings.BONE_MEAL_ALL.get() || event.getState().getBlock() instanceof BonemealableBlock) return;
        Level level = event.getLevel();
        if (!grow(level, event.getPos(), event.getState())) return;
        if (!level.isClientSide) event.getStack().shrink(1);
        event.setSuccessful(true);
    }

    /** One step at a time: what is not made for bone meal should not shoot up at once. */
    private static boolean grow(Level level, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (state.is(Blocks.SUGAR_CANE) || state.is(Blocks.CACTUS)) {
            BlockPos top = pos, bottom = pos;
            while (level.getBlockState(top.above()).is(block)) top = top.above();
            while (level.getBlockState(bottom.below()).is(block)) bottom = bottom.below();
            BlockState shoot = block.defaultBlockState();
            if (top.getY() - bottom.getY() + 1 >= TALLEST || !level.isEmptyBlock(top.above()) || !shoot.canSurvive(level, top.above())) return false;
            if (!level.isClientSide) level.setBlockAndUpdate(top.above(), shoot);
            return true;
        }
        if (!(block instanceof BushBlock) && !state.is(BlockTags.CROPS)) return false;
        IntegerProperty age = age(state);
        if (age == null || state.getValue(age).equals(Collections.max(age.getPossibleValues()))) return false;
        if (!level.isClientSide) level.setBlock(pos, state.setValue(age, state.getValue(age) + 1), Block.UPDATE_CLIENTS);
        return true;
    }
}
