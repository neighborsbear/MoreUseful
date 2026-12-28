package com.neighborsbear.moreuseful;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** What is in the cauldron: a potion, or water of some colour. */
public class MixedCauldronBlockEntity extends BlockEntity {
    /** Empty if this is dyed water. */
    private PotionContents potion = PotionContents.EMPTY;
    private int dye = 0xFFFFFF;

    public MixedCauldronBlockEntity(BlockPos pos, BlockState state) {
        super(MoreUseful.MIXED_CAULDRON_ENTITY.get(), pos, state);
    }

    public boolean isPotion() {
        return potion.hasEffects();
    }

    public PotionContents potion() {
        return potion;
    }

    public int dye() {
        return dye;
    }

    public int color() {
        return isPotion() ? potion.getColor() & 0xFFFFFF : dye;
    }

    void fill(PotionContents contents) {
        potion = contents;
        changed();
    }

    void fill(int color) {
        potion = PotionContents.EMPTY;
        dye = color & 0xFFFFFF;
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (isPotion()) PotionContents.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), potion).ifSuccess(encoded -> tag.put("potion", encoded));
        else tag.putInt("dye", dye);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        potion = tag.contains("potion") ? PotionContents.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), tag.get("potion")).result().orElse(PotionContents.EMPTY) : PotionContents.EMPTY;
        if (tag.contains("dye")) dye = tag.getInt("dye");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** The colour is baked into the chunk, which has to be drawn again. */
    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
    }
}
