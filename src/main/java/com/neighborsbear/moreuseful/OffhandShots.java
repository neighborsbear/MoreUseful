package com.neighborsbear.moreuseful;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingGetProjectileEvent;

/** What the off hand adds to a shot, and Infinity without an arrow. */
public final class OffhandShots {
    private static final String LEAD = "moreuseful:lead", TORCH = "moreuseful:torch", REELING = "moreuseful:reeling", LAST_SHOT = "moreuseful:last_shot";
    private static final int BURN_SECONDS = 100;
    /** How long a mob may be reeled in before the lead gives. */
    private static final int REEL_TICKS = 300;

    private OffhandShots() {
    }

    @SubscribeEvent
    static void onShot(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk() || !(event.getEntity() instanceof AbstractArrow arrow) || !(arrow.getOwner() instanceof Player player)) return;
        ItemStack weapon = arrow.getWeaponItem();
        if (weapon == null || weapon.getItem() != player.getMainHandItem().getItem()) return;
        boolean crossbow = weapon.getItem() instanceof CrossbowItem;
        if (!crossbow && !(weapon.getItem() instanceof BowItem)) return;

        ItemStack held = player.getOffhandItem();
        boolean lead = held.is(Items.LEAD) && crossbow && Settings.LEAD_CROSSBOW.get();
        boolean torch = (held.is(Items.TORCH) || held.is(Items.SOUL_TORCH)) && (crossbow ? Settings.TORCH_CROSSBOW : Settings.TORCH_BOW).get();
        if (!lead && !torch) return;
        // A Flame bow already shoots what the torch would give it.
        if (torch && !crossbow && arrow.isOnFire()) return;
        // Multishot fires three arrows at once. Only the middle one, which comes first, carries what is in the hand.
        CompoundTag memory = player.getPersistentData();
        if (memory.contains(LAST_SHOT) && memory.getLong(LAST_SHOT) == player.level().getGameTime()) return;
        memory.putLong(LAST_SHOT, player.level().getGameTime());

        if (lead) {
            arrow.getPersistentData().putBoolean(LEAD, true);
            return;
        }
        arrow.igniteForSeconds(BURN_SECONDS);
        if (crossbow) arrow.getPersistentData().putString(TORCH, BuiltInRegistries.ITEM.getKey(held.getItem()).toString());
        held.consume(1, player);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onImpact(ProjectileImpactEvent event) {
        if (event.getEntity().level().isClientSide || !(event.getProjectile() instanceof AbstractArrow arrow)) return;
        CompoundTag data = arrow.getPersistentData();
        if (event.getRayTraceResult() instanceof EntityHitResult hit) {
            if (data.contains(TORCH)) data.remove(TORCH);
            if (data.getBoolean(LEAD) && arrow.getOwner() instanceof Player player && hit.getEntity() instanceof Mob mob && tie(player, mob)) {
                event.setCanceled(true);
                if (arrow.pickup == AbstractArrow.Pickup.ALLOWED) mob.spawnAtLocation(arrow.getPickupItemStackOrigin().copy());
                arrow.discard();
            }
        } else if (event.getRayTraceResult() instanceof BlockHitResult hit && data.contains(TORCH)) {
            ItemStack torch = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(data.getString(TORCH))));
            data.remove(TORCH);
            place(arrow, torch, hit);
        }
    }

    private static boolean tie(Player player, Mob mob) {
        if (!mob.canBeLeashed() || mob.isLeashed() || !mob.isAlive() || player.level() != mob.level()) return false;
        if (mob.distanceTo(player) > 10 && !(mob instanceof PathfinderMob)) return false;
        ItemStack lead = player.getOffhandItem();
        if (!lead.is(Items.LEAD)) {
            int slot = player.getInventory().findSlotMatchingItem(new ItemStack(Items.LEAD));
            if (slot < 0) return false;
            lead = player.getInventory().getItem(slot);
        }
        lead.consume(1, player);
        mob.setLeashedTo(player, true);
        mob.getPersistentData().putInt(REELING, REEL_TICKS);
        Use.sound(mob, SoundEvents.LEASH_KNOT_PLACE);
        return true;
    }

    /** @return whether the mob is still being reeled in, so that its lead must not snap yet */
    public static boolean reelIn(PathfinderMob mob, Entity holder, float distance) {
        CompoundTag data = mob.getPersistentData();
        if (!data.contains(REELING)) return false;
        int left = data.getInt(REELING) - 1;
        if (distance < 7 || left <= 0) {
            data.remove(REELING);
            return false;
        }
        data.putInt(REELING, left);
        Vec3 way = holder.position().subtract(mob.position()).normalize();
        // Upwards a little, or the mob would hang on every step in the ground.
        double lift = mob.horizontalCollision ? 0.42 : Math.max(way.y * 0.5, mob.onGround() ? 0.15 : mob.getDeltaMovement().y);
        mob.setDeltaMovement(way.x * 0.55, lift, way.z * 0.55);
        mob.hasImpulse = true;
        mob.resetFallDistance();
        return true;
    }

    private static void place(AbstractArrow arrow, ItemStack torch, BlockHitResult hit) {
        ItemStack left = torch.copy();
        if (arrow.getOwner() instanceof Player player && player.level() == arrow.level()) {
            UseOnContext context = new UseOnContext(arrow.level(), player, InteractionHand.OFF_HAND, left, hit);
            // Used as if from the hand, so whatever guards a place guards it from this too.
            if (left.useOn(context).consumesAction()) return;
        }
        Vec3 out = hit.getLocation().add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(0.2));
        arrow.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(arrow.level(), out.x, out.y, out.z, torch));
    }

    @SubscribeEvent
    static void onLookForArrow(LivingGetProjectileEvent event) {
        if (!event.getProjectileItemStack().isEmpty() || !Settings.INFINITY_WITHOUT_ARROW.get() || !(event.getEntity() instanceof Player)) return;
        ItemStack weapon = event.getProjectileWeaponItemStack();
        if ((weapon.getItem() instanceof BowItem || weapon.getItem() instanceof CrossbowItem) && Use.has(weapon, Enchantments.INFINITY)) {
            event.setProjectileItemStack(new ItemStack(Items.ARROW));
        }
    }
}
