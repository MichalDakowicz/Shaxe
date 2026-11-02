package shaxe.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import shaxe.*;

final class AnvilWorkshopGameTests {
    private AnvilWorkshopGameTests() {}
    private static void require(GameTestHelper helper, boolean value, String message) { if (!value) helper.fail(message); }
    private static ItemStack book(GameTestHelper helper, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> key, int level) {
        return EnchantmentGameplayGameTests.tool(helper, Items.ENCHANTED_BOOK, key, level);
    }

    static void run(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        player.experienceLevel = 1000;
        player.getAbilities().instabuild = false;
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(pos, Blocks.ANVIL.defaultBlockState());
        var access = ContainerLevelAccess.create(helper.getLevel(), pos);
        ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.setDamageValue(800);
        pick.enchant(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.EFFICIENCY), 7);
        pick.set(MaterialFixture.PAYLOAD.get(), "pick state");
        ItemStack shovel = new ItemStack(Items.IRON_SHOVEL);
        shovel.enchant(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.SILK_TOUCH), 1);
        ItemStack frame = Heads.create(pick, new ItemStack(Items.GOLDEN_AXE), shovel);
        int originalHeadDamage = Heads.get(frame, HeadKind.PICKAXE).getDamageValue();
        frame.set(DataComponents.CUSTOM_NAME, Component.literal("Frame name"));
        frame.set(MaterialFixture.PAYLOAD.get(), "frame state");
        AnvilMenu menu = new AnvilMenu(101, player.getInventory(), access);
        menu.getSlot(0).set(frame);
        ShaxeAnvil workshop = (ShaxeAnvil) menu;
        require(helper, workshop.shaxe$isAnvil() && menu.slots.size() == ShaxeAnvil.TARGET_END, "Anvil selectors missing");
        menu.clicked(ShaxeAnvil.TARGET_START + 1, 0, ContainerInput.PICKUP, player);
        require(helper, workshop.shaxe$target() == 1 && menu.getCarried().isEmpty()
            && menu.quickMoveStack(player, ShaxeAnvil.TARGET_START + 1).isEmpty(), "Selector extracted a duplicate head");
        menu.getSlot(1).set(new ItemStack(Items.DIAMOND, 2));
        ItemStack preview = menu.getSlot(2).getItem();
        require(helper, !preview.isEmpty() && Heads.get(preview, HeadKind.PICKAXE).getDamageValue() < originalHeadDamage
            && Heads.get(frame, HeadKind.PICKAXE).getDamageValue() == originalHeadDamage, "Head repair preview failed or mutated input");
        int cost = menu.getCost();
        int levels = player.experienceLevel;
        require(helper, menu.clickMenuButton(player, ShaxeAnvil.HAMMER) && player.experienceLevel == levels - cost
            && menu.getSlot(1).getItem().isEmpty(), "Hammer did not use native XP/material costs");
        ItemStack repaired = menu.getSlot(0).getItem();
        require(helper, repaired.getHoverName().equals(frame.getHoverName())
            && "frame state".equals(repaired.get(MaterialFixture.PAYLOAD.get()))
            && ItemStack.isSameItemSameComponents(HeadWear.detach(Heads.get(repaired, HeadKind.SHOVEL)), shovel)
            && Heads.get(repaired, HeadKind.PICKAXE).getTagEnchantments().getLevel(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.EFFICIENCY)) == 7,
            "Head repair lost frame/local metadata or over-cap levels");
        menu.getSlot(1).set(book(helper, Enchantments.UNBREAKING, 3));
        require(helper, menu.clickMenuButton(player, ShaxeAnvil.HAMMER), "Selected head book failed");
        ItemStack current = menu.getSlot(0).getItem();
        require(helper, current.getTagEnchantments().isEmpty()
            && Heads.get(current, HeadKind.PICKAXE).getTagEnchantments().getLevel(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.UNBREAKING)) == 3,
            "Head book leaked into shared enchantments");
        menu.getSlot(1).set(book(helper, Enchantments.EFFICIENCY, 1));
        require(helper, menu.getSlot(2).getItem().isEmpty() && !menu.clickMenuButton(player, ShaxeAnvil.HAMMER)
            && menu.getSlot(1).hasItem(), "Lower book truncated imported Efficiency VII or charged for no improvement");
        menu.getSlot(1).set(ItemStack.EMPTY);
        menu.setItemName("Local name");
        require(helper, menu.clickMenuButton(player, ShaxeAnvil.HAMMER)
            && menu.getSlot(0).getItem().getHoverName().getString().equals("Frame name")
            && Heads.get(menu.getSlot(0).getItem(), HeadKind.PICKAXE).getHoverName().getString().equals("Local name"),
            "Head rename renamed the entire Shaxe");
        menu.clickMenuButton(player, 3);
        menu.getSlot(1).set(book(helper, Enchantments.FORTUNE, 3));
        require(helper, menu.getSlot(2).getItem().isEmpty() && !menu.clickMenuButton(player, ShaxeAnvil.HAMMER)
            && !menu.getSlot(1).getItem().isEmpty(), "Conflicting Fortune/Silk operation consumed inputs");
        menu.getSlot(1).set(book(helper, Enchantments.MENDING, 1));
        menu.clickMenuButton(player, 0);
        ItemStack localBefore = Heads.get(menu.getSlot(0).getItem(), HeadKind.PICKAXE);
        require(helper, menu.clickMenuButton(player, ShaxeAnvil.HAMMER)
            && menu.getSlot(0).getItem().getTagEnchantments().getLevel(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.MENDING)) == 1
            && ItemStack.isSameItemSameComponents(localBefore, Heads.get(menu.getSlot(0).getItem(), HeadKind.PICKAXE)),
            "Whole-Shaxe book changed local head data");
        menu.getSlot(1).set(ItemStack.EMPTY);
        menu.clickMenuButton(player, 1);
        menu.clickMenuButton(player, ShaxeAnvil.INSTALL);
        ItemStack donor = new ItemStack(Items.NETHERITE_PICKAXE);
        donor.enchant(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.FORTUNE), 5);
        donor.enchant(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.EFFICIENCY), 7);
        donor.setDamageValue(77);
        donor.set(DataComponents.CUSTOM_NAME, Component.literal("Imported pick"));
        donor.set(MaterialFixture.PAYLOAD.get(), "donor metadata");
        player.getInventory().clearContent();
        menu.getSlot(1).set(donor);
        require(helper, menu.getCost() == 1 && menu.clickMenuButton(player, ShaxeAnvil.HAMMER)
            && ItemStack.isSameItemSameComponents(donor, HeadWear.detach(Heads.get(menu.getSlot(0).getItem(), HeadKind.PICKAXE)))
            && menu.getSlot(1).getItem().isEmpty(), "Install did not preserve the exact enchanted donor");
        require(helper, player.getInventory().contains(stack -> stack.getItem() instanceof HeadItem
            && ItemStack.isSameItemSameComponents(HeadItem.unwrap(stack), HeadWear.detach(localBefore))), "Replaced head was lost or changed");
        ItemStack installedBefore = menu.getSlot(0).getItem().copy();
        menu.clickMenuButton(player, ShaxeAnvil.COMBINE);
        menu.getSlot(1).set(book(helper, Enchantments.MENDING, 1));
        player.experienceLevel = 0;
        require(helper, !menu.clickMenuButton(player, ShaxeAnvil.HAMMER)
            && ItemStack.isSameItemSameComponents(installedBefore, menu.getSlot(0).getItem()) && menu.getSlot(1).hasItem(),
            "Unaffordable operation changed inventory");
        menu.removed(player);
        require(helper, player.getInventory().contains(stack -> stack.is(Shaxe.SHAXE.get()))
            && player.getInventory().contains(stack -> stack.is(Items.ENCHANTED_BOOK)), "Closing lost unspent inputs");
        player.discard();
        helper.succeed();
    }
}
