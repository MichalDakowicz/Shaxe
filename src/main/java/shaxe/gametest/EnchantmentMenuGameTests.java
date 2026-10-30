package shaxe.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import shaxe.HeadItem;
import shaxe.HeadKind;
import shaxe.Heads;
import shaxe.Shaxe;

final class EnchantmentMenuGameTests {
    private EnchantmentMenuGameTests() {}

    private static void require(GameTestHelper helper, boolean value, String message) {
        EnchantmentGameplayGameTests.require(helper, value, message);
    }

    private static ItemStack mixed() {
        return Heads.create(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.GOLDEN_AXE), new ItemStack(Items.IRON_SHOVEL));
    }

    static void enchanting(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        player.experienceLevel = 100;
        BlockPos table = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(table, Blocks.ENCHANTING_TABLE.defaultBlockState());
        for (ItemStack input : new ItemStack[] {HeadItem.create(HeadKind.PICKAXE, new ItemStack(Items.GOLDEN_PICKAXE)), mixed()}) {
            ItemStack before = input.copy();
            EnchantmentMenu menu = new EnchantmentMenu(81, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), table));
            menu.getSlot(0).set(input);
            menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 64));
            int chosen = -1;
            for (int i = 0; i < 3; i++) {
                if (menu.costs[i] > 0 && menu.enchantClue[i] >= 0) {
                    chosen = i;
                }
            }
            require(helper, chosen >= 0, "Native enchanting table produced no valid offers for head/Shaxe");
            require(helper, menu.clickMenuButton(player, chosen) && !menu.getSlot(0).getItem().getTagEnchantments().isEmpty(),
                "Native enchanting table did not apply enchantments");
            ItemStack enchanted = menu.getSlot(0).getItem();
            if (enchanted.getItem() instanceof HeadItem) {
                require(helper, HeadItem.unwrap(enchanted).getTagEnchantments().equals(enchanted.getTagEnchantments()), "Table enchants did not unwrap into native head");
            } else {
                for (HeadKind kind : HeadKind.values()) {
                    require(helper, ItemStack.isSameItemSameComponents(Heads.get(before, kind), Heads.get(enchanted, kind)),
                        "Direct Shaxe table enchant changed local head state");
                }
            }
        }
        ItemStack head = HeadItem.create(HeadKind.PICKAXE, new ItemStack(Items.DIAMOND_PICKAXE));
        head.setDamageValue(100);
        head.set(MaterialFixture.PAYLOAD.get(), "outer head metadata");
        AnvilMenu repair = new AnvilMenu(82, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), table));
        repair.getSlot(0).set(head);
        repair.getSlot(1).set(new ItemStack(Items.DIAMOND));
        ItemStack fixed = repair.getSlot(2).safeTake(1, 1, player);
        require(helper, !fixed.isEmpty() && HeadItem.unwrap(fixed).getDamageValue() == 0 && repair.getSlot(1).getItem().isEmpty(),
            "Native anvil did not repair detached native tool with its material");
        ItemStack shaxe = mixed();
        ItemStack book = EnchantmentGameplayGameTests.tool(helper, Items.ENCHANTED_BOOK, Enchantments.EFFICIENCY, 3);
        AnvilMenu global = new AnvilMenu(83, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), table));
        global.getSlot(0).set(shaxe);
        global.getSlot(1).set(book);
        ItemStack result = global.getSlot(2).safeTake(1, 1, player);
        require(helper, !result.isEmpty() && result.getTagEnchantments().getLevel(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.EFFICIENCY)) == 3,
            "Native anvil did not apply global Shaxe book");
        for (HeadKind kind : HeadKind.values()) {
            require(helper, ItemStack.isSameItemSameComponents(Heads.get(shaxe, kind), Heads.get(result, kind)), "Global anvil book changed local head");
        }
        player.discard();
        helper.succeed();
    }

    static void guards(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        var access = ContainerLevelAccess.create(helper.getLevel(), pos);
        ItemStack wood = HeadItem.create(HeadKind.PICKAXE, new ItemStack(Items.WOODEN_PICKAXE));
        wood.setDamageValue(30);
        ItemStack netherite = HeadItem.create(HeadKind.PICKAXE, new ItemStack(Items.NETHERITE_PICKAXE));
        AnvilMenu anvil = new AnvilMenu(84, player.getInventory(), access);
        anvil.getSlot(0).set(wood);
        anvil.getSlot(1).set(netherite);
        require(helper, anvil.getSlot(2).getItem().isEmpty(), "Cross-material generic head anvil combination was accepted");
        ItemStack shaxe = mixed();
        shaxe.enchant(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.EFFICIENCY), 2);
        ItemStack localPick = EnchantmentGameplayGameTests.tool(helper, Items.DIAMOND_PICKAXE, Enchantments.SILK_TOUCH, 1);
        Heads.set(shaxe, HeadKind.PICKAXE, localPick);
        shaxe.set(MaterialFixture.PAYLOAD.get(), "keep global metadata");
        anvil.getSlot(0).set(shaxe.copy());
        anvil.getSlot(1).set(shaxe.copy());
        anvil.setItemName("No lossy combine");
        require(helper, anvil.getSlot(2).getItem().isEmpty(), "Assembled Shaxes combined in anvil");
        GrindstoneMenu grindstone = new GrindstoneMenu(85, player.getInventory(), access);
        grindstone.getSlot(0).set(wood);
        grindstone.getSlot(1).set(netherite);
        require(helper, grindstone.getSlot(2).getItem().isEmpty(), "Cross-material head grindstone combination was accepted");
        grindstone.getSlot(0).set(shaxe.copy());
        grindstone.getSlot(1).set(shaxe.copy());
        require(helper, grindstone.getSlot(2).getItem().isEmpty(), "Assembled Shaxes combined in grindstone");
        grindstone.getSlot(1).set(ItemStack.EMPTY);
        ItemStack cleaned = grindstone.getSlot(2).safeTake(1, 1, player);
        require(helper, !cleaned.isEmpty() && cleaned.getTagEnchantments().isEmpty(), "Single Shaxe could not remove global enchants in native grindstone");
        for (HeadKind kind : HeadKind.values()) {
            require(helper, ItemStack.isSameItemSameComponents(Heads.get(shaxe, kind), Heads.get(cleaned, kind)), "Global grinding erased local head state");
        }
        require(helper, "keep global metadata".equals(cleaned.get(MaterialFixture.PAYLOAD.get())), "Global grinding erased unrelated frame component");
        ItemStack enchantedHead = HeadItem.create(HeadKind.PICKAXE, localPick);
        grindstone.getSlot(0).set(enchantedHead);
        ItemStack cleanedHead = grindstone.getSlot(2).safeTake(1, 1, player);
        require(helper, !cleanedHead.isEmpty() && HeadItem.unwrap(cleanedHead).getTagEnchantments().isEmpty(), "Single head grinding retained removed source enchantments");
        player.discard();
        helper.succeed();
    }

    static void reinstall(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        ItemStack stack = Heads.create(EnchantmentGameplayGameTests.tool(helper, Items.DIAMOND_PICKAXE, Enchantments.SILK_TOUCH, 1),
            EnchantmentGameplayGameTests.tool(helper, Items.IRON_AXE, Enchantments.SHARPNESS, 3),
            EnchantmentGameplayGameTests.tool(helper, Items.DIAMOND_SHOVEL, Enchantments.FORTUNE, 3));
        stack.enchant(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.EFFICIENCY), 3);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Global name survives"));
        stack.set(MaterialFixture.PAYLOAD.get(), "global mod component");
        ItemStack before = stack.copy();
        var access = ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)));
        CraftingMenu crafting = new CraftingMenu(86, player.getInventory(), access);
        crafting.getSlot(1).set(stack);
        crafting.getSlot(2).set(new ItemStack(Shaxe.PICKAXE_TEMPLATE.get()));
        ItemStack head = crafting.getSlot(0).safeTake(1, 1, player);
        ItemStack frame = crafting.getSlot(1).getItem().copy();
        require(helper, !head.isEmpty() && !frame.isEmpty(), "Enchanted head extraction failed");
        SmithingMenu smithing = new SmithingMenu(87, player.getInventory(), access);
        smithing.getSlot(0).set(new ItemStack(Shaxe.PICKAXE_TEMPLATE.get()));
        smithing.getSlot(1).set(frame);
        smithing.getSlot(2).set(head);
        ItemStack reinstalled = smithing.getSlot(3).safeTake(1, 1, player);
        require(helper, ItemStack.isSameItemSameComponents(before, reinstalled), "Extraction/reinstall changed per-head/global enchants or components");
        player.discard();
        helper.succeed();
    }
}
