package com.neighborsbear.moreuseful.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.neighborsbear.moreuseful.Maps;
import com.neighborsbear.moreuseful.MixedCauldronBlockEntity;
import com.neighborsbear.moreuseful.MoreUseful;
import com.neighborsbear.moreuseful.Settings;
import com.neighborsbear.moreuseful.Towing;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** The chains between boats, the colours in cauldrons and the spyglass button. */
@Mod(value = MoreUseful.ID, dist = Dist.CLIENT)
public final class MoreUsefulClient {
    public MoreUsefulClient(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.addListener((RegisterColorHandlersEvent.Block event) -> event.register(
                (state, level, pos, layer) -> layer == 0 && level != null && pos != null && level.getBlockEntity(pos) instanceof MixedCauldronBlockEntity mix ? mix.color() : 0xFFFFFF,
                MoreUseful.MIXED_CAULDRON.get()));
        NeoForge.EVENT_BUS.register(MoreUsefulClient.class);
    }

    @SubscribeEvent
    static void onTick(ClientTickEvent.Pre event) {
        Minecraft game = Minecraft.getInstance();
        if (game.player == null || !game.player.isScoping() || !Settings.SPYGLASS_MARK.get() || !game.options.keyAttack.consumeClick()) return;
        while (game.options.keyAttack.consumeClick()) ;
        // As far as the world is drawn from real chunks.
        HitResult hit = game.player.pick(game.options.getEffectiveRenderDistance() * 16, 1, true);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) PacketDistributor.sendToServer(new Maps.Mark(block.getBlockPos()));
    }

    @SubscribeEvent
    static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        Minecraft game = Minecraft.getInstance();
        Map<UUID, Entity> boats = new HashMap<>();
        boolean any = false;
        for (Entity entity : game.level.entitiesForRendering()) if (entity instanceof Boat) {
            boats.put(entity.getUUID(), entity);
            any |= entity.hasData(MoreUseful.TOWED_BY);
        }
        if (!any) return;
        MultiBufferSource.BufferSource buffers = game.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        Vec3 camera = event.getCamera().getPosition();
        pose.translate(-camera.x, -camera.y, -camera.z);
        for (Entity boat : boats.values()) {
            Entity leader = boat.hasData(MoreUseful.TOWED_BY) ? boats.get(boat.getData(MoreUseful.TOWED_BY)) : null;
            if (leader != null) chain(game, pose, buffers, leader, boat, event.getPartialTick().getGameTimeDeltaPartialTick(true));
        }
        pose.popPose();
        buffers.endBatch();
    }

    /** From the stern of the one to the bow of the other, sagging as much as there is slack. */
    private static void chain(Minecraft game, PoseStack pose, MultiBufferSource buffers, Entity leader, Entity boat, float partial) {
        Vec3 a = leader.getPosition(partial), b = boat.getPosition(partial), way = b.subtract(a).normalize();
        double loose = Math.max(0, Towing.rest(leader, boat) + 1.5 - a.distanceTo(b));
        a = a.add(way.scale(leader.getBbWidth() * 0.6)).add(0, leader.getBbHeight(), 0);
        b = b.subtract(way.scale(boat.getBbWidth() * 0.6)).add(0, boat.getBbHeight(), 0);
        double length = a.distanceTo(b), sag = Math.min(0.35, 0.03 * length + 0.1 * loose);
        int links = Mth.clamp((int) Math.ceil(length * 1.5), 1, 64);
        Vec3 from = a;
        for (int i = 1; i <= links; i++) {
            double t = (double) i / links;
            Vec3 to = a.lerp(b, t).subtract(0, sag * 4 * t * (1 - t), 0), step = to.subtract(from);
            pose.pushPose();
            pose.translate(from.x, from.y, from.z);
            pose.mulPose(Axis.YP.rotation((float) Mth.atan2(step.x, step.z)));
            pose.mulPose(Axis.XP.rotation((float) Math.acos(Mth.clamp(step.y / Math.max(step.length(), 1.0E-4), -1, 1))));
            pose.scale(0.8F, (float) step.length(), 0.8F);
            pose.translate(-0.5, 0, -0.5);
            game.getBlockRenderer().renderSingleBlock(Blocks.CHAIN.defaultBlockState(), pose, buffers, LevelRenderer.getLightColor(game.level, BlockPos.containing(from)), OverlayTexture.NO_OVERLAY);
            pose.popPose();
            from = to;
        }
    }
}
