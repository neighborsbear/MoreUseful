package com.neighborsbear.moreuseful;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Boats chained to boats. The first one clicked pulls the second. */
public final class Towing {
    private static final String FROM = "moreuseful:chain_from", SWAPPING = "moreuseful:swapping";
    private static final double REACH = 12, SLACK = 2, BREAK = 16;

    private Towing() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onChain(PlayerInteractEvent.EntityInteract event) {
        if (!event.getItemStack().is(Items.CHAIN) || !(event.getTarget() instanceof Boat boat) || !Settings.CHAIN_BOATS.get()) return;
        Use.done(event);
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Player player = event.getEntity();
        CompoundTag memory = player.getPersistentData();

        if (player.isSecondaryUseActive()) {
            memory.remove(FROM);
            if (boat.hasData(MoreUseful.TOWED_BY)) unchain(boat);
            else unchainFollowers(boat);
            return;
        }
        Entity first = memory.hasUUID(FROM) ? level.getEntity(memory.getUUID(FROM)) : null;
        if (first instanceof Boat leader && leader != boat && leader.isAlive() && leader.distanceTo(boat) <= REACH + leader.getBbWidth()) {
            memory.remove(FROM);
            if (boat.hasData(MoreUseful.TOWED_BY) || pulls(level, boat, leader)) {
                player.displayClientMessage(Component.translatable("message.moreuseful.already_towed"), true);
                return;
            }
            boat.setData(MoreUseful.TOWED_BY, leader.getUUID());
            event.getItemStack().consume(1, player);
            player.displayClientMessage(Component.translatable("message.moreuseful.chained"), true);
        } else {
            memory.putUUID(FROM, boat.getUUID());
            player.displayClientMessage(Component.translatable("message.moreuseful.chain_next"), true);
        }
        Use.sound(boat, SoundEvents.CHAIN_PLACE);
    }

    /** @return whether {@code boat} pulls {@code other} already, directly or through boats in between */
    private static boolean pulls(ServerLevel level, Boat boat, Boat other) {
        Set<UUID> seen = new HashSet<>();
        for (Entity at = other; at != null && at.hasData(MoreUseful.TOWED_BY) && seen.add(at.getUUID()); ) {
            UUID by = at.getData(MoreUseful.TOWED_BY);
            if (by.equals(boat.getUUID())) return true;
            at = level.getEntity(by);
        }
        return false;
    }

    private static void unchain(Boat boat) {
        boat.removeData(MoreUseful.TOWED_BY);
        boat.spawnAtLocation(Items.CHAIN);
        Use.sound(boat, SoundEvents.CHAIN_BREAK);
    }

    private static void unchainFollowers(Boat leader) {
        for (Boat boat : leader.level().getEntitiesOfClass(Boat.class, leader.getBoundingBox().inflate(BREAK * 2))) {
            if (boat.hasData(MoreUseful.TOWED_BY) && boat.getData(MoreUseful.TOWED_BY).equals(leader.getUUID())) unchain(boat);
        }
    }

    /** How long the chain between two boats hangs loose, from middle to middle. */
    public static double rest(Entity a, Entity b) {
        return (a.getBbWidth() + b.getBbWidth()) / 2 + SLACK;
    }

    @SubscribeEvent
    static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Boat boat) || !(boat.level() instanceof ServerLevel level) || !boat.hasData(MoreUseful.TOWED_BY)) return;
        Entity leader = level.getEntity(boat.getData(MoreUseful.TOWED_BY));
        if (leader == null) {
            // Out of sight is fine, it comes back with its chunk. Gone to another dimension is not.
            if (boat.tickCount % 20 == 0) for (ServerLevel other : level.getServer().getAllLevels()) {
                if (other != level && other.getEntity(boat.getData(MoreUseful.TOWED_BY)) != null) {
                    unchain(boat);
                    return;
                }
            }
            return;
        }
        Vec3 way = leader.position().subtract(boat.position());
        double loose = way.length() - rest(boat, leader);
        if (loose <= 0) return;
        if (loose > BREAK) {
            unchain(boat);
            return;
        }
        double pull = Math.min(loose * 0.15, 0.6);
        way = way.normalize();
        boat.setDeltaMovement(boat.getDeltaMovement().add(way.x * pull, way.y > 0.3 ? way.y * pull : 0, way.z * pull));
        float turn = Mth.wrapDegrees((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90 - boat.getYRot());
        boat.setYRot(boat.getYRot() + Mth.clamp(turn, -6, 6));
        // A boat that is being rowed moves in its rower's game, not here.
        if (boat.getControllingPassenger() instanceof Player) boat.hurtMarked = true;
    }

    /** A boat that only becomes another kind of boat keeps its chains. */
    static void swapping(Entity entity, boolean now) {
        entity.getPersistentData().putBoolean(SWAPPING, now);
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof Boat boat) || event.getLevel().isClientSide) return;
        Entity.RemovalReason why = boat.getRemovalReason();
        if (why == null || !why.shouldDestroy() || boat.getPersistentData().getBoolean(SWAPPING)) return;
        if (boat.hasData(MoreUseful.TOWED_BY)) unchain(boat);
        unchainFollowers(boat);
    }
}
