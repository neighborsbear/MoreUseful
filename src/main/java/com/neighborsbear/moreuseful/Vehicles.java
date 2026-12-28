package com.neighborsbear.moreuseful;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Items used on boats, minecarts, saddled animals, armor stands and item frames. */
public final class Vehicles {
    private Vehicles() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onUse(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        Entity target = event.getTarget();
        Player player = event.getEntity();
        boolean server = event.getLevel() instanceof ServerLevel;

        if (stack.is(Items.NAME_TAG) && stack.has(DataComponents.CUSTOM_NAME) && (target instanceof Boat || target instanceof AbstractMinecart) && Settings.NAME_VEHICLES.get()) {
            Use.done(event);
            if (!server) return;
            target.setCustomName(stack.get(DataComponents.CUSTOM_NAME));
            stack.consume(1, player);
        } else if (stack.is(Items.CHEST) && Settings.LOAD_CHEST.get() && loaded(target) != null) {
            Use.done(event);
            if (!server) return;
            if (become(target, loaded(target)) == null) return;
            stack.consume(1, player);
            Use.sound(player, SoundEvents.WOOD_PLACE);
        } else if (stack.canPerformAction(ItemAbilities.SHEARS_HARVEST) && Settings.SHEAR_SADDLE.get()
                && (target instanceof Pig pig && pig.isSaddled() || target instanceof Strider strider && strider.isSaddled())) {
            Use.done(event);
            if (server) unsaddle((Mob) target, player, stack, event.getHand());
        } else if (stack.is(Items.GLOW_INK_SAC) && target.getType() == EntityType.ITEM_FRAME && !player.isSecondaryUseActive() && Settings.GLOW_FRAME.get()) {
            Use.done(event);
            if (!server) return;
            ItemFrame frame = (ItemFrame) target;
            MapId map = frame.getFramedMapId(frame.getItem());
            if (become(target, EntityType.GLOW_ITEM_FRAME) == null) return;
            // A framed map shows where it hangs, by the number of its frame, and that is a new one now.
            if (map != null && event.getLevel().getMapData(map) != null) event.getLevel().getMapData(map).removedFromFrame(frame.getPos(), frame.getId());
            stack.consume(1, player);
            Use.sound(player, SoundEvents.GLOW_INK_SAC_USE);
        }
    }

    /** What a boat or minecart is with a chest in it. Only the plain ones: other kinds may keep things that would be lost. */
    private static EntityType<?> loaded(Entity vehicle) {
        if (vehicle.getClass() == Boat.class && vehicle.getType() == EntityType.BOAT) return EntityType.CHEST_BOAT;
        if (vehicle.getClass() == Minecart.class && vehicle.getType() == EntityType.MINECART) return EntityType.CHEST_MINECART;
        return null;
    }

    /** Swaps an entity for another kind of it that keeps everything, its identity included. */
    private static Entity become(Entity old, EntityType<?> type) {
        ServerLevel level = (ServerLevel) old.level();
        Entity now = type.create(level);
        if (now == null) return null;
        old.ejectPassengers();
        now.load(old.saveWithoutId(new CompoundTag()));
        boolean followed = Compasses.isFollowed(level, old.getUUID());
        Towing.swapping(old, true);
        old.discard();
        Towing.swapping(old, false);
        level.addFreshEntity(now);
        if (followed) Compasses.keepFollowing(now);
        return now;
    }

    private static void unsaddle(Mob mob, Player player, ItemStack shears, InteractionHand hand) {
        mob.ejectPassengers();
        if (mob instanceof Pig pig) pig.steering.setSaddle(false);
        else if (mob instanceof Strider strider) strider.steering.setSaddle(false);
        mob.spawnAtLocation(Items.SADDLE, 1);
        Use.sound(mob, SoundEvents.SHEEP_SHEAR);
        mob.gameEvent(GameEvent.SHEAR, player);
        Use.wear(shears, player, hand);
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onStand(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!event.getItemStack().is(Items.STICK) || !(event.getTarget() instanceof ArmorStand stand) || stand.isShowArms() || !Settings.STICK_ARMS.get()) return;
        Use.done(event);
        if (event.getLevel().isClientSide) return;
        stand.setShowArms(true);
        event.getItemStack().consume(1, event.getEntity());
        Use.sound(stand, SoundEvents.ARMOR_STAND_PLACE);
    }
}
