package shaxe;

import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Native tool/material pairs are shared by direct crafting and head upgrades. */
public enum ToolMaterials {
    WOOD(ItemTags.WOODEN_TOOL_MATERIALS, null, 0, Items.WOODEN_PICKAXE, Items.WOODEN_AXE, Items.WOODEN_SHOVEL),
    STONE(ItemTags.STONE_TOOL_MATERIALS, null, 1, Items.STONE_PICKAXE, Items.STONE_AXE, Items.STONE_SHOVEL),
    COPPER(ItemTags.COPPER_TOOL_MATERIALS, null, 2, Items.COPPER_PICKAXE, Items.COPPER_AXE, Items.COPPER_SHOVEL),
    IRON(ItemTags.IRON_TOOL_MATERIALS, null, 3, Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL),
    GOLD(ItemTags.GOLD_TOOL_MATERIALS, null, 1, Items.GOLDEN_PICKAXE, Items.GOLDEN_AXE, Items.GOLDEN_SHOVEL),
    DIAMOND(ItemTags.DIAMOND_TOOL_MATERIALS, null, 4, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL),
    NETHERITE(null, Items.NETHERITE_INGOT, 5, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL);

    private final TagKey<Item> tag;
    private final Item ingredient;
    private final int rank;
    private final Item[] tools;

    ToolMaterials(TagKey<Item> tag, Item ingredient, int rank, Item... tools) {
        this.tag = tag;
        this.ingredient = ingredient;
        this.rank = rank;
        this.tools = tools;
    }

    public Item tool(HeadKind kind) {
        return this.tools[kind.ordinal()];
    }

    public boolean accepts(ItemStack material) {
        return this.tag == null ? material.is(this.ingredient) : material.is(this.tag);
    }

    public static ToolMaterials material(ItemStack stack) {
        for (ToolMaterials material : values()) {
            if (material.accepts(stack)) return material;
        }
        return null;
    }

    public static ToolMaterials source(ItemStack stack, HeadKind kind) {
        for (ToolMaterials material : values()) {
            if (stack.is(material.tool(kind))) return material;
        }
        return null;
    }

    public boolean upgrades(ToolMaterials source) {
        // Netherite follows vanilla's diamond-only upgrade. Gold remains an early optional material,
        // rather than being treated as stronger than iron solely because of its enchantability.
        return source != null && (this == NETHERITE ? source == DIAMOND : this.rank > source.rank);
    }
}
