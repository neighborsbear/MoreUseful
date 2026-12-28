package com.neighborsbear.moreuseful;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import java.util.UUID;

/** New uses for things that are already there. */
@Mod(MoreUseful.ID)
public final class MoreUseful {
    public static final String ID = "moreuseful";

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);

    /** A cauldron with something other than plain water in it. It has no item, as the game's own filled cauldrons have none. */
    public static final DeferredBlock<MixedCauldronBlock> MIXED_CAULDRON = BLOCKS.register("mixed_cauldron",
            () -> new MixedCauldronBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.WATER_CAULDRON).lootFrom(() -> Blocks.CAULDRON)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MixedCauldronBlockEntity>> MIXED_CAULDRON_ENTITY = BLOCK_ENTITIES.register("mixed_cauldron",
            () -> BlockEntityType.Builder.of(MixedCauldronBlockEntity::new, MIXED_CAULDRON.get()).build(null));
    /** On a towed boat: the boat that pulls it. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<UUID>> TOWED_BY = ATTACHMENTS.register("towed_by",
            () -> AttachmentType.builder(() -> new UUID(0, 0)).serialize(UUIDUtil.CODEC).sync(UUIDUtil.STREAM_CODEC).build());

    public MoreUseful(IEventBus bus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, Settings.SPEC);
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
        ATTACHMENTS.register(bus);
        bus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(Cauldrons::register));
        bus.addListener((RegisterPayloadHandlersEvent event) -> Maps.register(event.registrar("1")));
        for (Class<?> each : new Class<?>[] {OffhandShots.class, EndEyes.class, Compasses.class, Maps.class, Vehicles.class, Towing.class, BlockUses.class, Farming.class, ExtraRecipes.class, LavaBin.class}) {
            NeoForge.EVENT_BUS.register(each);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
