package com.neighborsbear.moreuseful;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Compasses that point to a bed, a boat or a horse. To the client they are lodestone compasses whose lodestone is not
 * checked; what they really follow is kept in their custom data and looked after here.
 */
public final class Compasses {
    private static final String KEY = "moreuseful:compass", MOUNT = "mount";
    private static final int EVERY_TICKS = 10;
    /** Other things worth finding again, for data packs. */
    static final TagKey<EntityType<?>> TARGETS = TagKey.create(Registries.ENTITY_TYPE, MoreUseful.id("compass_targets"));

    private Compasses() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onBed(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getItemStack().is(Items.COMPASS) || !event.getEntity().isSecondaryUseActive() || !Settings.COMPASS_BED.get()) return;
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!(state.getBlock() instanceof BedBlock)) return;
        Use.done(event);
        if (event.getLevel().isClientSide) return;
        BlockPos head = state.getValue(BedBlock.PART) == BedPart.HEAD ? event.getPos() : event.getPos().relative(BedBlock.getConnectedDirection(state));
        bind(event.getEntity(), event.getHand(), GlobalPos.of(event.getLevel().dimension(), head.immutable()), null, state.getBlock().getName());
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onMount(PlayerInteractEvent.EntityInteract event) {
        if (!event.getItemStack().is(Items.COMPASS) || !event.getEntity().isSecondaryUseActive() || !Settings.COMPASS_MOUNT.get()) return;
        Entity target = event.getTarget();
        if (!(target instanceof Boat) && !(target instanceof AbstractHorse) && !target.getType().is(TARGETS)) return;
        Use.done(event);
        if (event.getLevel().isClientSide) return;
        Followed.of(event.getLevel().getServer()).put(target.getUUID(), place(target));
        bind(event.getEntity(), event.getHand(), place(target), target.getUUID(), target.getDisplayName());
    }

    private static void bind(Player player, InteractionHand hand, GlobalPos to, UUID mount, Component name) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack compass = held.copyWithCount(1);
        CompoundTag data = new CompoundTag();
        if (mount != null) data.putUUID(MOUNT, mount);
        CustomData.update(DataComponents.CUSTOM_DATA, compass, tag -> tag.put(KEY, data));
        compass.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(to), false));
        compass.set(DataComponents.ITEM_NAME, Component.translatable("item.moreuseful.compass_to", name));
        if (held.getCount() == 1) player.setItemInHand(hand, compass);
        else {
            held.shrink(1);
            Use.give(player, compass);
        }
        Use.sound(player, SoundEvents.LODESTONE_COMPASS_LOCK);
    }

    private static GlobalPos place(Entity entity) {
        return GlobalPos.of(entity.level().dimension(), entity.blockPosition());
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % EVERY_TICKS != 0) return;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(Items.COMPASS) && stack.has(DataComponents.LODESTONE_TRACKER)) refresh(player, stack);
        }
    }

    static void refresh(ServerPlayer player, ItemStack compass) {
        CustomData custom = compass.get(DataComponents.CUSTOM_DATA);
        LodestoneTracker tracker = compass.get(DataComponents.LODESTONE_TRACKER);
        if (custom == null || tracker == null || !custom.contains(KEY)) return;
        if (tracker.tracked()) {
            // It was used on a real lodestone since, and is an ordinary lodestone compass now.
            CustomData.update(DataComponents.CUSTOM_DATA, compass, tag -> tag.remove(KEY));
            compass.remove(DataComponents.ITEM_NAME);
            return;
        }
        if (tracker.target().isEmpty()) return;
        CompoundTag data = custom.copyTag().getCompound(KEY);
        GlobalPos old = tracker.target().get(), now = data.hasUUID(MOUNT) ? follow(player.server, data.getUUID(MOUNT)) : bed(player.server, old);
        if (now == null) compass.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.empty(), false));
        else if (moved(player, old, now)) compass.set(DataComponents.LODESTONE_TRACKER, new LodestoneTracker(Optional.of(now), false));
    }

    /** Every change makes the hand bob, so only a turn of the needle that can be seen counts. */
    private static boolean moved(ServerPlayer player, GlobalPos old, GlobalPos now) {
        if (old.dimension() != now.dimension()) return true;
        double slack = Math.max(3, Math.sqrt(player.blockPosition().distSqr(now.pos())) / 16);
        return old.pos().distSqr(now.pos()) > slack * slack;
    }

    private static GlobalPos bed(MinecraftServer server, GlobalPos at) {
        ServerLevel level = server.getLevel(at.dimension());
        return level != null && level.isLoaded(at.pos()) && !(level.getBlockState(at.pos()).getBlock() instanceof BedBlock) ? null : at;
    }

    private static GlobalPos follow(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(id);
            if (entity != null && entity.isAlive()) return place(entity);
        }
        return Followed.of(server).places.get(id);
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Followed followed = Followed.of(level.getServer());
        Entity entity = event.getEntity();
        if (!followed.places.containsKey(entity.getUUID())) return;
        Entity.RemovalReason why = entity.getRemovalReason();
        if (why != null && why.shouldDestroy()) followed.put(entity.getUUID(), null);
        else followed.put(entity.getUUID(), place(entity));
    }

    static boolean isFollowed(ServerLevel level, UUID id) {
        return Followed.of(level.getServer()).places.containsKey(id);
    }

    /** For an entity that is taken out of the world only to come back as another kind. */
    static void keepFollowing(Entity entity) {
        Followed.of(entity.getServer()).put(entity.getUUID(), place(entity));
    }

    /** Where everything that a compass points to was last seen. What is missing here is gone for good. */
    private static final class Followed extends SavedData {
        private final Map<UUID, GlobalPos> places = new HashMap<>();

        static Followed of(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(Followed::new, Followed::load), "moreuseful_followed");
        }

        void put(UUID id, GlobalPos place) {
            if (place == null) places.remove(id);
            else places.put(id, place);
            setDirty();
        }

        static Followed load(CompoundTag tag, HolderLookup.Provider registries) {
            Followed followed = new Followed();
            for (Tag each : tag.getList("places", Tag.TAG_COMPOUND)) {
                CompoundTag entry = (CompoundTag) each;
                GlobalPos.CODEC.parse(NbtOps.INSTANCE, entry.get("at")).ifSuccess(at -> followed.places.put(entry.getUUID("id"), at));
            }
            return followed;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            places.forEach((id, at) -> GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, at).ifSuccess(encoded -> {
                CompoundTag entry = new CompoundTag();
                entry.putUUID("id", id);
                entry.put("at", encoded);
                list.add(entry);
            }));
            tag.put("places", list);
            return tag;
        }
    }
}
