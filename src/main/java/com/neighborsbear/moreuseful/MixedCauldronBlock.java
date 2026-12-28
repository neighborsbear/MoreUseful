package com.neighborsbear.moreuseful;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;

/** A cauldron holding a potion or dyed water. Neither rain nor dripstone thins it. */
public class MixedCauldronBlock extends LayeredCauldronBlock implements EntityBlock {
    private static final CauldronInteraction.InteractionMap NOTHING = CauldronInteraction.newInteractionMap("moreuseful_mixed");
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final MapCodec<LayeredCauldronBlock> CODEC = (MapCodec) simpleCodec(MixedCauldronBlock::new);

    public MixedCauldronBlock(Properties properties) {
        super(Biome.Precipitation.NONE, NOTHING, properties);
    }

    @Override
    public MapCodec<LayeredCauldronBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MixedCauldronBlockEntity(pos, state);
    }

    @Override
    protected boolean canReceiveStalactiteDrip(Fluid fluid) {
        return false;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return level.getBlockEntity(pos) instanceof MixedCauldronBlockEntity mix ? Cauldrons.use(stack, state, level, pos, player, hand, mix) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(Items.CAULDRON);
    }
}
