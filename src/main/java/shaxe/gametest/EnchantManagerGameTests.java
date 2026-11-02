package shaxe.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import shaxe.*;
import shaxe.logic.EnchantTransferCost;

final class EnchantManagerGameTests {
    private EnchantManagerGameTests() {}

    private static void require(GameTestHelper helper, boolean value, String message) {
        if (!value) helper.fail(message);
    }

    static void run(GameTestHelper helper) {
        var efficiency = EnchantmentGameplayGameTests.enchantment(helper, Enchantments.EFFICIENCY);
        var sharpness = EnchantmentGameplayGameTests.enchantment(helper, Enchantments.SHARPNESS);
        var silk = EnchantmentGameplayGameTests.enchantment(helper, Enchantments.SILK_TOUCH);
        var fortune = EnchantmentGameplayGameTests.enchantment(helper, Enchantments.FORTUNE);

        ItemStack shaxe = Heads.create(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_AXE),
            new ItemStack(Items.DIAMOND_SHOVEL));
        shaxe.enchant(efficiency, 4);

        // Shared -> pickaxe head: leaves the pool, lands on the head only.
        require(helper, EnchantManager.move(shaxe, EnchantManager.SHARED, 1, efficiency) == EnchantManager.Result.OK,
            "Efficiency did not move to the pickaxe head");
        require(helper, shaxe.getTagEnchantments().getLevel(efficiency) == 0
            && Heads.get(shaxe, HeadKind.PICKAXE).getTagEnchantments().getLevel(efficiency) == 4,
            "Move left a copy behind or lost the level");
        require(helper, Heads.get(shaxe, HeadKind.AXE).getTagEnchantments().getLevel(efficiency) == 0,
            "Efficiency leaked onto another head");

        // Head -> head: Sharpness fits an axe but not a pickaxe.
        Heads.set(shaxe, HeadKind.AXE, withEnchant(Heads.get(shaxe, HeadKind.AXE), sharpness, 5));
        require(helper, EnchantManager.move(shaxe, 2, 1, sharpness) == EnchantManager.Result.UNSUPPORTED,
            "Sharpness was allowed on a pickaxe head");
        require(helper, Heads.get(shaxe, HeadKind.AXE).getTagEnchantments().getLevel(sharpness) == 5,
            "A rejected move still changed the source");

        // Conflicts are refused: fortune cannot join silk touch on one head.
        Heads.set(shaxe, HeadKind.PICKAXE, withEnchant(Heads.get(shaxe, HeadKind.PICKAXE), silk, 1));
        shaxe.enchant(fortune, 3);
        require(helper, EnchantManager.move(shaxe, EnchantManager.SHARED, 1, fortune) == EnchantManager.Result.CONFLICT,
            "Fortune was allowed beside Silk Touch");

        // Removal hands the exact level back as a book.
        require(helper, EnchantManager.remove(shaxe, 1, efficiency) == EnchantManager.Result.OK
            && Heads.get(shaxe, HeadKind.PICKAXE).getTagEnchantments().getLevel(efficiency) == 0,
            "Removal did not strip the head enchantment");
        ItemStack book = EnchantManager.bookOf(efficiency, 4);
        require(helper, book.is(Items.ENCHANTED_BOOK)
            && book.get(net.minecraft.core.component.DataComponents.STORED_ENCHANTMENTS).getLevel(efficiency) == 4,
            "Book does not carry the removed level");
        require(helper, EnchantManager.move(shaxe, 3, 1, efficiency) == EnchantManager.Result.NOT_PRESENT,
            "Moving an absent enchantment succeeded");

        require(helper, EnchantTransferCost.moveLevels(1) == 1 && EnchantTransferCost.moveLevels(5) == 3
            && EnchantTransferCost.moveLevels(99) == 5, "Move cost curve changed");
        helper.succeed();
    }

    private static ItemStack withEnchant(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> e,
                                         int level) {
        stack.enchant(e, level);
        return stack;
    }
}
