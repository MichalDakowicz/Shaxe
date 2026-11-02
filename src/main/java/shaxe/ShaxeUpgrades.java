package shaxe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.TransmuteRecipe;

public final class ShaxeUpgrades {
    private ShaxeUpgrades() {}

    public static ItemStack upgrade(ItemStack shaxe, HeadKind kind, ItemStack material, ItemStack template) {
        if (!shaxe.is(Shaxe.SHAXE.get())) return ItemStack.EMPTY;
        ItemStack source = HeadWear.detach(Heads.get(shaxe, kind));
        ToolMaterials from = ToolMaterials.source(source, kind);
        ToolMaterials to = ToolMaterials.material(material);
        if (to == null || !to.upgrades(from)) return ItemStack.EMPTY;
        if (to == ToolMaterials.NETHERITE ? !template.is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE) : !template.isEmpty()) {
            return ItemStack.EMPTY;
        }
        // Vanilla smithing transmutation preserves custom patches without copying the old material's
        // default mining speed, repair material and durability over the new native tool.
        ItemStack upgraded = TransmuteRecipe.createWithOriginalComponents(
            ItemStackTemplate.fromNonEmptyStack(new ItemStack(to.tool(kind))), source);
        if (upgraded.isDamageableItem()) upgraded.setDamageValue(Math.min(source.getDamageValue(), upgraded.getMaxDamage()));
        ItemStack result = shaxe.copyWithCount(1);
        Heads.set(result, kind, upgraded);
        return result;
    }
}
