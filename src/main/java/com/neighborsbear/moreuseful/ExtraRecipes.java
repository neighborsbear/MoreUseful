package com.neighborsbear.moreuseful;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.HolderSet;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Recipes that follow from whatever blocks, metals and slabs are installed. They are added after all others are known, and give way to them. */
public final class ExtraRecipes {
    private static final String RAW = "storage_blocks/raw_";

    private ExtraRecipes() {
    }

    @SubscribeEvent
    static void onStart(ServerAboutToStartEvent event) {
        add(event.getServer());
    }

    /** On a reload the server exists already, and players are sent the recipes right after this. */
    @SubscribeEvent
    static void onTags(TagsUpdatedEvent event) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD && server != null) add(server);
    }

    private static void add(MinecraftServer server) {
        List<RecipeHolder<?>> all = new ArrayList<>(server.getRecipeManager().getRecipes());
        all.removeIf(recipe -> recipe.id().getNamespace().equals(MoreUseful.ID));
        List<RecipeHolder<?>> extra = new ArrayList<>();
        if (Settings.SMELT_RAW_BLOCKS.get()) rawBlocks(all, extra);
        if (Settings.SLABS_TO_BLOCK.get()) slabs(server, all, extra);
        if (Settings.TORCH_FROM_TORCH.get()) {
            extra.add(new RecipeHolder<>(MoreUseful.id("torch_from_torch"), new ShapelessRecipe("torch", CraftingBookCategory.MISC, new ItemStack(Items.TORCH, 2),
                    NonNullList.of(Ingredient.EMPTY, Ingredient.of(Items.TORCH), Ingredient.of(Items.STICK)))));
        }
        all.addAll(extra);
        server.getRecipeManager().replaceRecipes(all);
    }

    // Raw metal

    /** Nine raw ores take nine times as long and give nine times as much experience. Only the clicks are saved. */
    private static void rawBlocks(List<RecipeHolder<?>> all, List<RecipeHolder<?>> extra) {
        Map<Item, Item> metals = new HashMap<>();
        BuiltInRegistries.ITEM.getTags().forEach(pair -> {
            ResourceLocation tag = pair.getFirst().location();
            if (!tag.getNamespace().equals("c") || !tag.getPath().startsWith(RAW)) return;
            TagKey<Item> metal = TagKey.create(Registries.ITEM, tag.withPath("storage_blocks/" + tag.getPath().substring(RAW.length())));
            pair.getSecond().forEach(raw -> metalBlock(raw.value(), metal).ifPresent(block -> metals.put(raw.value(), block)));
        });
        // Mods that did not tag theirs usually still name them like the game does.
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getPath().startsWith("raw_") || !id.getPath().endsWith("_block") || metals.containsKey(item)) continue;
            BuiltInRegistries.ITEM.getOptional(id.withPath(id.getPath().substring(4))).ifPresent(block -> metals.put(item, block));
        }
        metals.forEach((raw, block) -> {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(raw);
            Ingredient ingredient = Ingredient.of(raw);
            float experience = 9 * experienceOfOne(all, id);
            String name = id.getNamespace() + "/" + id.getPath();
            if (!cooks(all, RecipeType.SMELTING, raw)) {
                extra.add(new RecipeHolder<>(MoreUseful.id("smelting/" + name), new SmeltingRecipe("", CookingBookCategory.BLOCKS, ingredient, new ItemStack(block), experience, 1800)));
            }
            if (!cooks(all, RecipeType.BLASTING, raw)) {
                extra.add(new RecipeHolder<>(MoreUseful.id("blasting/" + name), new BlastingRecipe("", CookingBookCategory.BLOCKS, ingredient, new ItemStack(block), experience, 900)));
            }
        });
    }

    /** The one from the same mod, if several mods have blocks of this metal. */
    private static Optional<Item> metalBlock(Item raw, TagKey<Item> metal) {
        Optional<HolderSet.Named<Item>> blocks = BuiltInRegistries.ITEM.getTag(metal);
        if (blocks.isEmpty()) return Optional.empty();
        String mod = BuiltInRegistries.ITEM.getKey(raw).getNamespace();
        return blocks.get().stream().map(holder -> holder.value())
                .min(java.util.Comparator.comparingInt(item -> BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(mod) ? 0 : BuiltInRegistries.ITEM.getKey(item).getNamespace().equals("minecraft") ? 1 : 2));
    }

    private static boolean cooks(List<RecipeHolder<?>> all, RecipeType<?> type, Item item) {
        SingleRecipeInput input = new SingleRecipeInput(new ItemStack(item));
        return all.stream().anyMatch(holder -> holder.value() instanceof AbstractCookingRecipe recipe && recipe.getType() == type && recipe.matches(input, null));
    }

    private static float experienceOfOne(List<RecipeHolder<?>> all, ResourceLocation rawBlock) {
        ResourceLocation raw = rawBlock.withPath(rawBlock.getPath().replaceFirst("_block$", ""));
        Item item = BuiltInRegistries.ITEM.getOptional(raw).orElse(Items.RAW_IRON);
        SingleRecipeInput input = new SingleRecipeInput(new ItemStack(item));
        for (RecipeHolder<?> holder : all) {
            if (holder.value() instanceof SmeltingRecipe recipe && recipe.matches(input, null)) return recipe.getExperience();
        }
        return 0.7F;
    }

    // Slabs

    private static void slabs(MinecraftServer server, List<RecipeHolder<?>> all, List<RecipeHolder<?>> extra) {
        Map<Item, Set<Item>> blocks = new HashMap<>();
        Set<Item> upright = new HashSet<>(), flat = new HashSet<>();
        for (RecipeHolder<?> holder : all) {
            if (holder.value() instanceof ShapelessRecipe recipe && recipe.getIngredients().size() == 2) {
                for (Item slab : both(recipe.getIngredients())) {
                    upright.add(slab);
                    flat.add(slab);
                }
            }
            if (!(holder.value() instanceof ShapedRecipe recipe)) continue;
            List<Ingredient> row = recipe.getIngredients();
            if (row.size() == 2) (recipe.getHeight() == 2 ? upright : flat).addAll(both(row));
            ItemStack result = recipe.getResultItem(server.registryAccess());
            // Three blocks in a row make six slabs, in every mod.
            if (row.size() != 3 || recipe.getHeight() != 1 || result.getCount() != 6 || !result.is(ItemTags.SLABS) && !BuiltInRegistries.ITEM.getKey(result.getItem()).getPath().endsWith("_slab")) continue;
            Set<Item> same = new HashSet<>(items(row.get(0)));
            same.retainAll(items(row.get(1)));
            same.retainAll(items(row.get(2)));
            blocks.computeIfAbsent(result.getItem(), slab -> new HashSet<>()).addAll(same);
        }
        blocks.forEach((slab, from) -> {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(slab);
            Item block = original(id, from);
            if (block == null) return;
            Ingredient one = Ingredient.of(slab);
            String name = "slabs/" + id.getNamespace() + "/" + id.getPath();
            if (!upright.contains(slab)) extra.add(shaped(name, one, block, "#", "#"));
            if (!flat.contains(slab)) extra.add(shaped(name + "_side_by_side", one, block, "##"));
        });
    }

    private static RecipeHolder<?> shaped(String name, Ingredient slab, Item block, String... pattern) {
        return new RecipeHolder<>(MoreUseful.id(name), new ShapedRecipe("", CraftingBookCategory.BUILDING, ShapedRecipePattern.of(Map.of('#', slab), pattern), new ItemStack(block), false));
    }

    private static Collection<Item> both(List<Ingredient> two) {
        Set<Item> same = new HashSet<>(items(two.get(0)));
        same.retainAll(items(two.get(1)));
        return same;
    }

    private static List<Item> items(Ingredient ingredient) {
        List<Item> items = new ArrayList<>();
        for (ItemStack stack : ingredient.getItems()) items.add(stack.getItem());
        return items;
    }

    /**
     * Some slabs can be cut from more than one block, such as purpur from its pillar as well.
     * The right one is the one with the slab's name.
     */
    static Item original(ResourceLocation slab, Set<Item> from) {
        if (from.size() == 1) return from.iterator().next();
        String name = slab.getPath().replaceFirst("_slab$", "");
        for (String each : new String[] {name, name + "_block", name + "s", name + "_planks", "smooth_" + name}) {
            for (Item item : from) if (BuiltInRegistries.ITEM.getKey(item).equals(slab.withPath(each))) return item;
        }
        return null;
    }

    // Recipe book

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        player.server.getRecipeManager().byKey(MoreUseful.id("torch_from_torch")).ifPresent(recipe -> player.awardRecipes(List.of(recipe)));
    }
}
