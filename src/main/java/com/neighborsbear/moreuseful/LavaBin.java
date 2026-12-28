package com.neighborsbear.moreuseful;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;

/** Right-clicking a lava bucket with an item burns the item. */
public final class LavaBin {
    private LavaBin() {
    }

    @SubscribeEvent
    static void onClick(ItemStackedOnOtherEvent event) {
        ItemStack carried = event.getCarriedItem();
        if (event.getClickAction() != ClickAction.SECONDARY || carried.isEmpty() || !event.getStackedOnItem().is(Items.LAVA_BUCKET) || !Settings.LAVA_BIN.get()) return;
        Player player = event.getPlayer();
        if (!event.getSlot().allowModification(player) || survives(carried)) return;
        event.getCarriedSlotAccess().set(ItemStack.EMPTY);
        player.playSound(SoundEvents.LAVA_EXTINGUISH, 0.4F, 1.6F + player.getRandom().nextFloat() * 0.4F);
        event.setCanceled(true);
    }

    /** Lava does not burn netherite, and nobody means to burn what is inside a full box. */
    static boolean survives(ItemStack stack) {
        return stack.has(DataComponents.FIRE_RESISTANT)
                || stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).nonEmptyItems().iterator().hasNext()
                || !stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).isEmpty();
    }
}
