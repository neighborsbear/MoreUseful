package com.neighborsbear.moreuseful;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

/** Eyes of Ender in the End. They know the gateways and portals of every part of it that has been visited. */
public final class EndEyes {
    private static final int FRESH_CHUNKS = 12;

    private EndEyes() {
    }

    @SubscribeEvent
    static void onUse(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.ENDER_EYE) || event.getLevel().dimension() != Level.END || !Settings.EYE_IN_END.get()) return;
        Player player = event.getEntity();
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        BlockPos goal = nearest(level, player.blockPosition());
        if (goal == null) {
            player.displayClientMessage(Component.translatable("message.moreuseful.no_gateway"), true);
            return;
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        EyeOfEnder eye = new EyeOfEnder(level, player.getX(), player.getY(0.5), player.getZ());
        eye.setItem(stack);
        eye.signalTo(goal);
        level.gameEvent(GameEvent.PROJECTILE_SHOOT, eye.position(), GameEvent.Context.of(player));
        level.addFreshEntity(eye);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENDER_EYE_LAUNCH, SoundSource.NEUTRAL, 1, 0.33F + level.random.nextFloat() * 0.17F);
        stack.consume(1, player);
        player.awardStat(Stats.ITEM_USED.get(Items.ENDER_EYE));
        player.swing(event.getHand(), true);
    }

    static BlockPos nearest(ServerLevel level, BlockPos from) {
        Known known = Known.of(level);
        // Gateways can open after their chunk was loaded, by a dying dragon or a first journey.
        ChunkPos here = new ChunkPos(from);
        for (int x = -FRESH_CHUNKS; x <= FRESH_CHUNKS; x++) for (int z = -FRESH_CHUNKS; z <= FRESH_CHUNKS; z++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(here.x + x, here.z + z);
            if (chunk != null) known.note(chunk);
        }
        List<BlockPos> all = known.places.longStream().mapToObj(BlockPos::of).sorted(Comparator.comparingDouble(p -> p.distSqr(from))).toList();
        for (BlockPos pos : all) {
            if (level.getBlockEntity(pos) instanceof TheEndPortalBlockEntity) return pos;
            known.places.remove(pos.asLong());
            known.setDirty();
        }
        return null;
    }

    @SubscribeEvent
    static void onLoad(ChunkEvent.Load event) {
        note(event);
    }

    @SubscribeEvent
    static void onUnload(ChunkEvent.Unload event) {
        note(event);
    }

    private static void note(ChunkEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.END && event.getChunk() instanceof LevelChunk chunk) Known.of(level).note(chunk);
    }

    private static final class Known extends SavedData {
        private final LongSet places = new LongOpenHashSet();

        static Known of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new Factory<>(Known::new, Known::load), "moreuseful_end_portals");
        }

        static Known load(CompoundTag tag, HolderLookup.Provider registries) {
            Known known = new Known();
            for (long pos : tag.getLongArray("places")) known.places.add(pos);
            return known;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            tag.putLongArray("places", places.toLongArray());
            return tag;
        }

        /** The gateway's block entity is a kind of the portal's. */
        void note(LevelChunk chunk) {
            chunk.getBlockEntities().forEach((pos, entity) -> {
                if (entity instanceof TheEndPortalBlockEntity && places.add(pos.asLong())) setDirty();
            });
        }
    }
}
