package shaxe.gametest;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantments;
import shaxe.HeadKind;
import shaxe.HeadStatus;
import shaxe.HeadWear;
import shaxe.EnchantmentGroups;
import shaxe.Heads;
import shaxe.logic.DurabilitySegments;

final class HeadStatusGameTests {
    private HeadStatusGameTests() {}

    private static boolean translated(List<Component> lines, String key) {
        return lines.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents text
                && text.getKey().equals(key));
    }

    static void run(GameTestHelper helper) {
        ItemStack full = Heads.create(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_AXE), new ItemStack(Items.DIAMOND_SHOVEL));
        if (HeadStatus.showDurability(full)) helper.fail("Full three-head tool displayed durability bars");
        ItemStack worn = Heads.get(full, HeadKind.SHOVEL);
        worn.setDamageValue(1);
        Heads.set(full, HeadKind.SHOVEL, worn);
        if (!HeadStatus.showDurability(full) || HeadStatus.filledPixels(Heads.get(full, HeadKind.PICKAXE), 4) != 4) {
            helper.fail("One damaged head did not retain all equal-width segments");
        }
        var enchants = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (HeadKind kind : HeadKind.values()) {
            ItemStack head = Heads.get(full, kind);
            head.enchant(enchants.getOrThrow(Enchantments.MENDING), 1);
            head.enchant(enchants.getOrThrow(Enchantments.UNBREAKING), 3);
            head.enchant(enchants.getOrThrow(Enchantments.EFFICIENCY), kind == HeadKind.PICKAXE ? 7 : 5);
            Heads.set(full, kind, head);
        }
        ItemStack beforeGrouping = full.copy();
        if (EnchantmentGroups.rows(full).size() != 4 || !ItemStack.isSameItemSameComponents(beforeGrouping, full)) {
            helper.fail("Common enchantment display duplicated equal entries, merged different levels, or changed stored enchants");
        }
        ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.setDamageValue(pick.getMaxDamage());
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        axe.setDamageValue(axe.getMaxDamage() / 2);
        ItemStack shaxe = Heads.create(pick, axe, ItemStack.EMPTY);
        var lookup = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        shaxe.enchant(lookup.getOrThrow(Enchantments.EFFICIENCY), 2);
        List<Component> lines = shaxe.getTooltipLines(Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL);
        if (!translated(lines, "tooltip.shaxe.head") || !translated(lines, "tooltip.shaxe.missing")
                || !translated(lines, "tooltip.shaxe.global") || !translated(lines, "tooltip.shaxe.bar_order")) {
            helper.fail("Native item tooltip omitted a head, missing slot, global scope, or segment order");
        }
        if (HeadStatus.filledPixels(pick, 4) != 0 || HeadStatus.filledPixels(axe, 4) != 2
                || HeadStatus.filledPixels(ItemStack.EMPTY, 3) != 0
                || DurabilitySegments.fill(Integer.MAX_VALUE, Integer.MAX_VALUE, 4) != 0
                || DurabilitySegments.fill(0, Integer.MAX_VALUE, 4) != 4) {
            helper.fail("Durability segments disagree with source head wear");
        }
        ItemStack unbreakable = new ItemStack(Items.GOLDEN_SHOVEL);
        unbreakable.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        if (HeadStatus.filledPixels(unbreakable, 3) != 3 || !(HeadStatus.durability(unbreakable).getContents()
                instanceof TranslatableContents text && text.getKey().equals("tooltip.shaxe.unbreakable"))) {
            helper.fail("Unbreakable head displayed as exhausted");
        }
        if (!Heads.get(shaxe, HeadKind.PICKAXE).isBroken() || HeadWear.detach(Heads.get(shaxe, HeadKind.AXE)).getDamageValue()
                != axe.getDamageValue()) helper.fail("Tooltip generation changed native durability");
        helper.succeed();
    }
}
