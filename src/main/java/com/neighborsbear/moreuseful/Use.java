package com.neighborsbear.moreuseful;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Small things every feature needs. */
final class Use {
    private Use() {
    }

    /** Takes the click, so that nothing else happens with it. */
    static void done(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    static void done(PlayerInteractEvent.EntityInteract event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    static void done(PlayerInteractEvent.EntityInteractSpecific event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    static boolean has(ItemStack stack, ResourceKey<Enchantment> enchantment) {
        for (Holder<Enchantment> holder : stack.getEnchantments().keySet()) if (holder.is(enchantment)) return true;
        return false;
    }

    static void sound(Level level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 1);
    }

    static void sound(Entity at, SoundEvent sound) {
        at.level().playSound(null, at, sound, SoundSource.PLAYERS, 1, 1);
    }

    static void give(Player player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    static void wear(ItemStack tool, Player player, net.minecraft.world.InteractionHand hand) {
        tool.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
    }
}
