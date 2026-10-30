package shaxe.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import shaxe.HeadItem;
import shaxe.HeadKind;

final class HeadCraftingGameTests {
    private HeadCraftingGameTests() {}

    private static void require(GameTestHelper helper, boolean value, String message) {
        if (!value) {
            helper.fail(message);
        }
    }

    static void materials(GameTestHelper helper) {
        Item[][] materials = {
            {Items.OAK_PLANKS, Items.WOODEN_PICKAXE, Items.WOODEN_AXE, Items.WOODEN_SHOVEL},
            {Items.COBBLESTONE, Items.STONE_PICKAXE, Items.STONE_AXE, Items.STONE_SHOVEL},
            {Items.COPPER_INGOT, Items.COPPER_PICKAXE, Items.COPPER_AXE, Items.COPPER_SHOVEL},
            {Items.IRON_INGOT, Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL},
            {Items.GOLD_INGOT, Items.GOLDEN_PICKAXE, Items.GOLDEN_AXE, Items.GOLDEN_SHOVEL},
            {Items.DIAMOND, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL},
            {Items.NETHERITE_INGOT, Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL}
        };
        for (Item[] material : materials) {
            for (HeadKind kind : HeadKind.values()) {
                String[] pattern = switch (kind) {
                    case PICKAXE -> new String[] {"XXX", " F "};
                    case AXE -> new String[] {"XX", "XF"};
                    case SHOVEL -> new String[] {"X", "F", "F"};
                };
                List<ItemStack> items = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
                for (int y = 0; y < pattern.length; y++) {
                    for (int x = 0; x < pattern[y].length(); x++) {
                        char symbol = pattern[y].charAt(x);
                        if (symbol != ' ') {
                            items.set(x + y * 3, new ItemStack(symbol == 'F' ? Items.FLINT : material[0]));
                        }
                    }
                }
                CraftingInput input = CraftingInput.of(3, 3, items);
                var selected = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow();
                ItemStack result = selected.value().assemble(input);
                require(helper, result.getItem() instanceof HeadItem && HeadItem.unwrap(result).is(material[kind.ordinal() + 1]),
                    "Recipe manager selected wrong material head: " + material[0] + " / " + kind);
                require(helper, result.getCount() == 1, "Material head recipe output count is not one");
            }
        }
        for (Item inputItem : new Item[] {Items.IRON_INGOT, Items.GOLD_INGOT, Items.COPPER_INGOT, Items.OAK_PLANKS}) {
            CraftingInput input = CraftingInput.of(1, 1, List.of(new ItemStack(inputItem)));
            var selected = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow();
            require(helper, !(selected.value().assemble(input).getItem() instanceof HeadItem),
                "Material head recipe stole native single-material recipe: " + inputItem);
        }
        CraftingInput flintSteel = CraftingInput.of(1, 2, List.of(new ItemStack(Items.IRON_INGOT), new ItemStack(Items.FLINT)));
        var nativeFireStarter = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, flintSteel, helper.getLevel()).orElseThrow();
        require(helper, nativeFireStarter.value().assemble(flintSteel).is(Items.FLINT_AND_STEEL), "Head recipe stole native flint-and-steel");
        helper.succeed();
    }

    static void conversion(GameTestHelper helper) {
        ItemStack source = new ItemStack(MaterialFixture.PICKAXE.get());
        source.setDamageValue(13);
        source.set(MaterialFixture.PAYLOAD.get(), "roundtrip foreign metadata");
        source.set(DataComponents.CUSTOM_NAME, Component.literal("Keep the entire source"));
        var player = helper.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        BlockPos table = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
        CraftingMenu menu = new CraftingMenu(31, player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), table));
        menu.getSlot(1).set(source.copy());
        ItemStack head = menu.getSlot(0).safeTake(1, 1, player);
        require(helper, head.getItem() instanceof HeadItem, "Native crafting menu did not produce detached head");
        require(helper, ItemStack.isSameItemSameComponents(source, HeadItem.unwrap(head)), "Detaching changed foreign source");
        require(helper, menu.getSlot(1).getItem().isEmpty() && menu.getSlot(0).getItem().isEmpty(), "Detaching duplicated source or output");
        menu.getSlot(1).set(head.copy());
        ItemStack restored = menu.getSlot(0).safeTake(1, 1, player);
        require(helper, restored.getCount() == 1 && ItemStack.isSameItemSameComponents(source, restored),
            "Native crafting roundtrip lost source item/components");
        require(helper, menu.getSlot(1).getItem().isEmpty() && menu.getSlot(0).getItem().isEmpty(), "Unwrapping duplicated head or output");
        require(helper, player.getInventory().isEmpty(), "Conversion returned an extra source crafting remainder");

        CraftingInput wrong = CraftingInput.of(2, 1, List.of(source, new ItemStack(Items.FLINT)));
        require(helper, helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, wrong, helper.getLevel()).isEmpty(),
            "Conversion accepted an unrelated second ingredient");
        CraftingInput twoHeads = CraftingInput.of(2, 1, List.of(head, head.copy()));
        require(helper, helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, twoHeads, helper.getLevel()).isEmpty(),
            "Vanilla crafting repair would erase the source of generic head items");
        player.discard();
        helper.succeed();
    }

    static void wrapperEdits(GameTestHelper helper) {
        ItemStack source = new ItemStack(MaterialFixture.PICKAXE.get());
        source.set(MaterialFixture.PAYLOAD.get(), "original foreign component");
        source.setDamageValue(20);
        source.set(DataComponents.CUSTOM_NAME, Component.literal("Original name"));
        ItemStack head = HeadItem.create(HeadKind.PICKAXE, source);
        require(helper, head.getMaxDamage() == source.getMaxDamage() && head.getDamageValue() == 20,
            "Head wrapper does not expose native durability");
        require(helper, head.get(DataComponents.ENCHANTABLE).equals(source.get(DataComponents.ENCHANTABLE)),
            "Head wrapper does not expose native enchantability");
        require(helper, head.isValidRepairItem(new ItemStack(Items.DIAMOND)), "Head wrapper lost native repair ingredient");
        head.setDamageValue(3);
        head.set(DataComponents.REPAIR_COST, 9);
        head.remove(DataComponents.CUSTOM_NAME);
        var unbreaking = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING);
        EnchantmentHelper.updateEnchantments(head, enchants -> enchants.set(unbreaking, 3));
        ItemStack restored = HeadItem.unwrap(head);
        require(helper, restored.getDamageValue() == 3 && restored.getOrDefault(DataComponents.REPAIR_COST, 0) == 9,
            "Wrapper repair/durability edits were discarded");
        require(helper, !restored.has(DataComponents.CUSTOM_NAME) && restored.getEnchantmentLevel(unbreaking) == 3,
            "Wrapper enchant/name edits were discarded");
        require(helper, "original foreign component".equals(restored.get(MaterialFixture.PAYLOAD.get())),
            "Wrapper edits erased source-only mod component");
        require(helper, head.supportsEnchantment(unbreaking) == restored.supportsEnchantment(unbreaking)
            && head.isPrimaryItemFor(unbreaking) == restored.isPrimaryItemFor(unbreaking), "Wrapper enchantment eligibility differs from native source");
        helper.succeed();
    }
}
