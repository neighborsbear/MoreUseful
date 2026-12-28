package com.neighborsbear.moreuseful;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Copying a framed map, and marking what is seen through a spyglass. */
public final class Maps {
    /** Boundless Atlas keeps its own marks. This is its flag-like icon for a place. */
    private static final String ATLAS = "boundless_atlas", ATLAS_ICON = "17";

    /** Sent when attack is pressed while looking through a spyglass. */
    public record Mark(BlockPos pos) implements CustomPacketPayload {
        public static final Type<Mark> TYPE = new Type<>(MoreUseful.id("mark"));
        static final StreamCodec<ByteBuf, Mark> CODEC = BlockPos.STREAM_CODEC.map(Mark::new, Mark::pos);

        @Override
        public Type<Mark> type() {
            return TYPE;
        }
    }

    private Maps() {
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Mark.TYPE, Mark.CODEC, (mark, context) -> {
            if (context.player() instanceof ServerPlayer player) mark(player, mark.pos());
        });
    }

    static void mark(ServerPlayer player, BlockPos pos) {
        if (!Settings.SPYGLASS_MARK.get() || !player.isScoping()) return;
        double reach = (player.server.getPlayerList().getViewDistance() + 2) * 16;
        if (pos.getCenter().distanceToSqr(player.getEyePosition()) > reach * reach) return;
        if (ModList.get().isLoaded(ATLAS) && player.getInventory().contains(Maps::isAtlas)) {
            player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(),
                    "atlasmark " + player.level().dimension().location() + " " + pos.getX() + " " + pos.getZ() + " " + ATLAS_ICON);
            return;
        }
        ItemStack map = mapShowing(player, pos);
        if (map == null) {
            player.displayClientMessage(Component.translatable("message.moreuseful.no_map"), true);
            return;
        }
        MapItemSavedData.addTargetDecoration(map, pos, "moreuseful_" + pos.getX() + "_" + pos.getZ(), MapDecorationTypes.TARGET_POINT);
        Use.sound(player, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT);
        player.displayClientMessage(Component.translatable("message.moreuseful.marked", pos.getX(), pos.getZ()), true);
    }

    private static boolean isAtlas(ItemStack stack) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.getNamespace().equals("map_atlases") && id.getPath().equals("atlas");
    }

    private static ItemStack mapShowing(Player player, BlockPos pos) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            MapItemSavedData data = stack.is(Items.FILLED_MAP) ? MapItem.getSavedData(stack, player.level()) : null;
            if (data == null || data.dimension != player.level().dimension()) continue;
            int half = 64 << data.scale;
            int x = pos.getX() - data.centerX, z = pos.getZ() - data.centerZ;
            // The first row and column belong to this map, the ones after the last to the next.
            if (x >= -half && x < half && z >= -half && z < half) return stack;
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onFrame(PlayerInteractEvent.EntityInteract event) {
        ItemStack empty = event.getItemStack();
        if (!empty.is(Items.MAP) || !event.getEntity().isSecondaryUseActive() || !Settings.MAP_COPY.get()) return;
        if (!(event.getTarget() instanceof ItemFrame frame) || !frame.getItem().is(Items.FILLED_MAP)) return;
        Use.done(event);
        if (event.getLevel().isClientSide) return;
        ItemStack copy = frame.getItem().copyWithCount(1);
        copy.setEntityRepresentation(null);
        empty.consume(1, event.getEntity());
        Use.give(event.getEntity(), copy);
        Use.sound(frame, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT);
    }
}
