package com.neighborsbear.moreuseful;

import java.util.List;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;

/** One switch for every feature, in config/moreuseful-common.toml. */
public final class Settings {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final BooleanValue LEAD_CROSSBOW, TORCH_CROSSBOW, TORCH_BOW, INFINITY_WITHOUT_ARROW, FIRE_ASPECT_LIGHTS, FEATHER_FALLING_FARMLAND;
    public static final BooleanValue EYE_IN_END, SPYGLASS_MARK, COMPASS_BED, COMPASS_MOUNT, MAP_COPY, MAP_WASH;
    public static final BooleanValue NAME_VEHICLES, LOAD_CHEST, CHAIN_BOATS, SHEAR_SADDLE, STICK_ARMS, GLOW_FRAME;
    public static final BooleanValue POTION_CAULDRON, DYE_CAULDRON;
    public static final BooleanValue SLIME_PISTON, DYE_PLACED, SCRUB_MOSS, GROW_MOSS, SOUL_CAMPFIRE, REPAIR_ANVIL, SPONGE_ON_WATER;
    public static final BooleanValue BONE_MEAL_ALL, HOE_HARVEST, HOE_HARVEST_YIELDS;
    public static final BooleanValue SMELT_RAW_BLOCKS, SLABS_TO_BLOCK, TORCH_FROM_TORCH, LAVA_BIN;
    public static final ModConfigSpec.IntValue ANVIL_IRON;

    static {
        B.push("shooting");
        LEAD_CROSSBOW = on("lead_crossbow", "A crossbow shot with a lead in the off hand puts the lead on the mob it hits.");
        TORCH_CROSSBOW = on("torch_crossbow", "A crossbow shot with a torch in the off hand burns, and leaves the torch where it lands.");
        TORCH_BOW = on("torch_bow", "A bow shot with a torch in the off hand burns.");
        INFINITY_WITHOUT_ARROW = on("infinity_without_arrow", "Infinity needs no arrow at all.");
        B.pop().push("finding");
        EYE_IN_END = on("eye_of_ender_in_end", "In the End, an Eye of Ender flies to the nearest gateway or portal.");
        SPYGLASS_MARK = on("spyglass_mark", "Attack while looking through a spyglass to mark the spot on your atlas or map.");
        COMPASS_BED = on("compass_bed", "Sneak and use a compass on a bed to have it point there.");
        COMPASS_MOUNT = on("compass_mount", "Sneak and use a compass on a boat or horse to have it point there.");
        MAP_COPY = on("map_copy", "Sneak and use an empty map on a framed map to copy it.");
        MAP_WASH = on("map_wash", "A map washed in a water cauldron is empty again.");
        B.pop().push("entities");
        NAME_VEHICLES = on("name_vehicles", "Name tags work on boats and minecarts.");
        LOAD_CHEST = on("load_chest", "Use a chest on a boat or minecart to load it.");
        CHAIN_BOATS = on("chain_boats", "Chain boats together to tow them.");
        SHEAR_SADDLE = on("shear_saddle", "Shears take the saddle off pigs and striders.");
        STICK_ARMS = on("stick_arms", "A stick gives an armor stand its arms.");
        GLOW_FRAME = on("glow_frame", "A glow ink sac turns a hung item frame into a glow item frame.");
        B.pop().push("blocks");
        POTION_CAULDRON = on("potion_cauldron", "Cauldrons hold potions, and arrows can be tipped in them.");
        DYE_CAULDRON = on("dye_cauldron", "Dye the water in a cauldron, then leather armor in the water.");
        SLIME_PISTON = on("slime_piston", "A slime ball makes a placed piston sticky, a wet sponge cleans it.");
        DYE_PLACED = on("dye_placed", "Dye placed beds and wool.");
        SCRUB_MOSS = on("scrub_moss", "A brush takes the moss off mossy blocks.");
        GROW_MOSS = on("grow_moss", "Sneak and use vines on cobblestone or stone bricks to make them mossy.");
        SOUL_CAMPFIRE = on("soul_campfire", "Soul sand turns a placed campfire into a soul campfire.");
        FIRE_ASPECT_LIGHTS = on("fire_aspect_lights", "Weapons with Fire Aspect light campfires and candles.");
        REPAIR_ANVIL = on("repair_anvil", "Sneak and use iron ingots on a damaged anvil to mend it by one stage.");
        ANVIL_IRON = B.comment("Iron ingots for one stage. A whole anvil is 31 ingots and wears out in three stages.").defineInRange("anvil_iron", 10, 1, 64);
        SPONGE_ON_WATER = on("sponge_on_water", "Sponges can be placed on the surface of water.");
        B.pop().push("farming");
        FEATHER_FALLING_FARMLAND = on("feather_falling_farmland", "Boots with Feather Falling do not trample farmland.");
        BONE_MEAL_ALL = on("bone_meal_all", "Bone meal works on every crop: sugar cane, cactus, nether wart and those of other mods.");
        HOE_HARVEST = on("hoe_harvest", "Use a hoe on a ripe crop to harvest and replant it.");
        HOE_HARVEST_YIELDS = on("hoe_harvest_yields", "Leave harvesting to another installed mod that already does it.");
        B.pop().push("inventory");
        SMELT_RAW_BLOCKS = on("smelt_raw_blocks", "Blocks of raw metal smelt into blocks of metal, other mods' metals included. Takes effect on /reload.");
        SLABS_TO_BLOCK = on("slabs_to_block", "Two slabs craft back into their block. Takes effect on /reload.");
        TORCH_FROM_TORCH = on("torch_from_torch", "A torch and a stick make two torches. Takes effect on /reload.");
        LAVA_BIN = on("lava_bin", "Right-click a lava bucket with an item in the inventory to destroy the item.");
        B.pop();
    }

    static final ModConfigSpec SPEC = B.build();

    /** Mods that already harvest on right click. */
    private static final List<String> HARVEST_MODS = List.of("rightclickharvest", "quark", "harvest_with_ease", "harvestwithease", "reap", "simple_harvest",
            "simpleharvest", "right_click_harvest", "cropical", "easyharvest", "easy_harvest", "rightclickgetcrops", "betterharvest");

    private Settings() {
    }

    private static BooleanValue on(String name, String comment) {
        return B.comment(comment).define(name, true);
    }

    static boolean hoeHarvests() {
        return HOE_HARVEST.get() && !(HOE_HARVEST_YIELDS.get() && HARVEST_MODS.stream().anyMatch(ModList.get()::isLoaded));
    }
}
