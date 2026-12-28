package com.neighborsbear.moreuseful;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;

/** Potions, dyes and maps in cauldrons, much as in Bedrock Edition. */
final class Cauldrons {
    /** As in Bedrock Edition: a third of a cauldron tips sixteen arrows, a full one sixty-four. */
    private static final int[] ARROWS = {0, 16, 32, 64};

    private Cauldrons() {
    }

    static void register() {
        Map<Item, CauldronInteraction> empty = CauldronInteraction.EMPTY.map(), water = CauldronInteraction.WATER.map();
        CauldronInteraction pourWater = empty.get(Items.POTION);
        empty.put(Items.POTION, (state, level, pos, player, hand, stack) -> {
            PotionContents contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            if (!Settings.POTION_CAULDRON.get() || !contents.hasEffects()) return pourWater.interact(state, level, pos, player, hand, stack);
            if (!level.isClientSide) {
                swap(stack, player, hand, new ItemStack(Items.GLASS_BOTTLE));
                mix(level, pos, 1).fill(contents);
                finish(level, pos, SoundEvents.BOTTLE_EMPTY);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        });
        for (Item item : BuiltInRegistries.ITEM) if (item instanceof DyeItem dye) {
            water.put(item, (state, level, pos, player, hand, stack) -> {
                if (!Settings.DYE_CAULDRON.get()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
                if (!level.isClientSide) {
                    spend(stack, player);
                    mix(level, pos, state.getValue(LayeredCauldronBlock.LEVEL)).fill(dye.getDyeColor().getTextureDiffuseColor());
                    finish(level, pos, SoundEvents.DYE_USE);
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            });
        }
        water.put(Items.FILLED_MAP, (state, level, pos, player, hand, stack) -> {
            if (!Settings.MAP_WASH.get()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide) {
                swap(stack, player, hand, new ItemStack(Items.MAP));
                LayeredCauldronBlock.lowerFillLevel(state, level, pos);
                Use.sound(level, pos, SoundEvents.GENERIC_SPLASH);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        });
    }

    private static MixedCauldronBlockEntity mix(Level level, BlockPos pos, int fill) {
        level.setBlockAndUpdate(pos, MoreUseful.MIXED_CAULDRON.get().defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, fill));
        return (MixedCauldronBlockEntity) level.getBlockEntity(pos);
    }

    private static void swap(ItemStack stack, Player player, InteractionHand hand, ItemStack result) {
        player.awardStat(Stats.USE_CAULDRON);
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, result));
    }

    private static void spend(ItemStack stack, Player player) {
        player.awardStat(Stats.USE_CAULDRON);
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        stack.consume(1, player);
    }

    private static void finish(Level level, BlockPos pos, SoundEvent sound) {
        Use.sound(level, pos, sound);
        level.gameEvent(null, GameEvent.BLOCK_CHANGE, pos);
    }

    /** Something used on a cauldron that already holds a mix. Bottles are never drunk or emptied by mistake next to one. */
    static ItemInteractionResult use(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, MixedCauldronBlockEntity mix) {
        int fill = state.getValue(LayeredCauldronBlock.LEVEL);
        boolean client = level.isClientSide;
        ItemInteractionResult done = ItemInteractionResult.sidedSuccess(client);

        if (stack.is(Items.GLASS_BOTTLE)) {
            if (client) return done;
            ItemStack bottle = PotionContents.createItemStack(Items.POTION, Potions.WATER);
            if (mix.isPotion()) bottle.set(DataComponents.POTION_CONTENTS, mix.potion());
            swap(stack, player, hand, bottle);
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            finish(level, pos, SoundEvents.BOTTLE_FILL);
            return done;
        }
        if (stack.is(Items.POTION)) {
            PotionContents contents = stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
            if (fill == LayeredCauldronBlock.MAX_FILL_LEVEL || !(mix.isPotion() ? contents.equals(mix.potion()) : contents.is(Potions.WATER))) return ItemInteractionResult.CONSUME;
            if (client) return done;
            swap(stack, player, hand, new ItemStack(Items.GLASS_BOTTLE));
            level.setBlockAndUpdate(pos, state.setValue(LayeredCauldronBlock.LEVEL, fill + 1));
            finish(level, pos, SoundEvents.BOTTLE_EMPTY);
            return done;
        }
        if (mix.isPotion()) {
            if (!stack.is(Items.ARROW)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (client) return done;
            int count = Math.min(stack.getCount(), ARROWS[fill]), cost = 1;
            while (ARROWS[cost] < count) cost++;
            ItemStack tipped = new ItemStack(Items.TIPPED_ARROW, count);
            tipped.set(DataComponents.POTION_CONTENTS, mix.potion());
            player.awardStat(Stats.USE_CAULDRON);
            stack.consume(count, player);
            if (stack.isEmpty()) player.setItemInHand(hand, tipped);
            else Use.give(player, tipped);
            drain(state, level, pos, cost);
            finish(level, pos, SoundEvents.GENERIC_SPLASH);
            return done;
        }
        if (stack.getItem() instanceof DyeItem dye) {
            if (client) return done;
            // Mixed the way dyes mix on leather.
            ItemStack leather = new ItemStack(Items.LEATHER_CHESTPLATE);
            leather.set(DataComponents.DYED_COLOR, new DyedItemColor(mix.dye(), true));
            spend(stack, player);
            mix.fill(DyedItemColor.getOrDefault(DyedItemColor.applyDyes(leather, List.of(dye)), 0xFFFFFF));
            finish(level, pos, SoundEvents.DYE_USE);
            return done;
        }
        if (stack.is(ItemTags.DYEABLE)) {
            if (client) return done;
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(mix.dye(), true));
            player.awardStat(Stats.USE_CAULDRON);
            LayeredCauldronBlock.lowerFillLevel(state, level, pos);
            finish(level, pos, SoundEvents.GENERIC_SPLASH);
            return done;
        }
        if (stack.is(Items.WATER_BUCKET) || stack.is(Items.BUCKET) && fill == LayeredCauldronBlock.MAX_FILL_LEVEL) {
            if (client) return done;
            boolean pour = stack.is(Items.WATER_BUCKET);
            swap(stack, player, hand, new ItemStack(pour ? Items.BUCKET : Items.WATER_BUCKET));
            level.setBlockAndUpdate(pos, pour ? Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3) : Blocks.CAULDRON.defaultBlockState());
            finish(level, pos, pour ? SoundEvents.BUCKET_EMPTY : SoundEvents.BUCKET_FILL);
            return done;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    private static void drain(BlockState state, Level level, BlockPos pos, int by) {
        int left = state.getValue(LayeredCauldronBlock.LEVEL) - by;
        level.setBlockAndUpdate(pos, left <= 0 ? Blocks.CAULDRON.defaultBlockState() : state.setValue(LayeredCauldronBlock.LEVEL, left));
    }
}
