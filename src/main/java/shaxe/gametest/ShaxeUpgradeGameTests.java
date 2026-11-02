package shaxe.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import shaxe.*;

final class ShaxeUpgradeGameTests {
    private ShaxeUpgradeGameTests() {}

    private static void require(GameTestHelper helper, boolean value, String message) {
        if (!value) helper.fail(message);
    }

    private static List<ItemStack> recipe(Item pick, Item axe, Item shovel, int count) {
        return List.of(new ItemStack(shovel, count), new ItemStack(pick, count), new ItemStack(pick, count),
            new ItemStack(axe, count), new ItemStack(Items.STICK, count), ItemStack.EMPTY,
            ItemStack.EMPTY, new ItemStack(Items.STICK, count), ItemStack.EMPTY);
    }

    static void run(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(pos, Blocks.SMITHING_TABLE.defaultBlockState());
        var access = ContainerLevelAccess.create(helper.getLevel(), pos);
        Item[] materials = {Items.OAK_PLANKS, Items.COBBLESTONE, Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND};
        ToolMaterials[] types = {ToolMaterials.WOOD, ToolMaterials.STONE, ToolMaterials.COPPER,
            ToolMaterials.IRON, ToolMaterials.GOLD, ToolMaterials.DIAMOND};
        for (int pick = 0; pick < 6; pick++) {
            for (int axe = 0; axe < 6; axe++) {
                for (int shovel = 0; shovel < 6; shovel++) {
                    var input = CraftingInput.of(3, 3, recipe(materials[pick], materials[axe], materials[shovel], 1));
                    var found = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel());
                    require(helper, found.isPresent(), "Missing direct Shaxe material recipe");
                    ItemStack result = found.get().value().assemble(input);
                    require(helper, result.is(Shaxe.SHAXE.get())
                        && Heads.get(result, HeadKind.PICKAXE).is(types[pick].tool(HeadKind.PICKAXE))
                        && Heads.get(result, HeadKind.AXE).is(types[axe].tool(HeadKind.AXE))
                        && Heads.get(result, HeadKind.SHOVEL).is(types[shovel].tool(HeadKind.SHOVEL)),
                        "Direct recipe assigned a material to the wrong head");
                }
            }
        }
        CraftingMenu crafting = new CraftingMenu(90, player.getInventory(), access);
        var ingredients = recipe(Items.IRON_INGOT, Items.COPPER_INGOT, Items.DIAMOND, 2);
        for (int i = 0; i < 9; i++) crafting.getSlot(i + 1).set(ingredients.get(i));
        ItemStack crafted = crafting.getSlot(0).safeTake(1, 1, player);
        require(helper, crafted.is(Shaxe.SHAXE.get()), "Native crafting did not yield Shaxe");
        for (int i : new int[] {1, 2, 3, 4, 5, 8}) {
            require(helper, crafting.getSlot(i).getItem().getCount() == 1, "Direct craft consumed wrong material count");
        }
        crafting.getSlot(3).set(new ItemStack(Items.GOLD_INGOT));
        require(helper, crafting.getSlot(0).getItem().isEmpty(), "Different pickaxe materials were accepted");
        crafting.removed(player);
        var netheriteCraft = CraftingInput.of(3, 3, recipe(Items.NETHERITE_INGOT, Items.NETHERITE_INGOT, Items.NETHERITE_INGOT, 1));
        require(helper, helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, netheriteCraft, helper.getLevel()).isEmpty(),
            "Direct netherite crafting bypassed the smithing template");
        for (var oldRecipe : List.of(
            CraftingInput.of(3, 2, List.of(new ItemStack(Items.NETHERITE_INGOT), new ItemStack(Items.NETHERITE_INGOT),
                new ItemStack(Items.NETHERITE_INGOT), ItemStack.EMPTY, new ItemStack(Items.FLINT), ItemStack.EMPTY)),
            CraftingInput.of(2, 2, List.of(new ItemStack(Items.NETHERITE_INGOT), new ItemStack(Items.NETHERITE_INGOT),
                new ItemStack(Items.NETHERITE_INGOT), new ItemStack(Items.FLINT))),
            CraftingInput.of(1, 3, List.of(new ItemStack(Items.NETHERITE_INGOT), new ItemStack(Items.FLINT), new ItemStack(Items.FLINT))))) {
            require(helper, helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, oldRecipe, helper.getLevel()).isEmpty(),
                "Old detached-head recipe bypassed the netherite template");
        }
        for (HeadKind kind : HeadKind.values()) {
            ItemStack local = new ItemStack(ToolMaterials.WOOD.tool(kind));
            local.enchant(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.UNBREAKING), 3);
            local.setDamageValue(11);
            local.set(DataComponents.CUSTOM_NAME, Component.literal("Named head"));
            local.set(MaterialFixture.PAYLOAD.get(), "local payload");
            ItemStack frame = Heads.create(new ItemStack(Items.WOODEN_PICKAXE), new ItemStack(Items.WOODEN_AXE),
                new ItemStack(Items.WOODEN_SHOVEL));
            Heads.set(frame, kind, local);
            frame.enchant(EnchantmentGameplayGameTests.enchantment(helper, Enchantments.EFFICIENCY), 4);
            frame.set(MaterialFixture.PAYLOAD.get(), "global payload");
            ItemStack before = frame.copy();
            SmithingMenu smithing = new SmithingMenu(91, player.getInventory(), access);
            smithing.getSlot(1).set(frame);
            ShaxeSmithing menu = (ShaxeSmithing) smithing;
            require(helper, menu.shaxe$isUpgrading() && smithing.slots.size() == ShaxeSmithing.HEAD_END,
                "Old workstation grid remains or Shaxe mode failed");
            smithing.clicked(ShaxeSmithing.HEAD_START + kind.ordinal(), 0, ContainerInput.PICKUP, player);
            require(helper, menu.shaxe$selectedHead() == kind.ordinal() && smithing.getCarried().isEmpty(),
                "Head selection picked up a duplicate source");
            require(helper, !smithing.getSlot(ShaxeSmithing.HEAD_START).mayPickup(player)
                && smithing.quickMoveStack(player, ShaxeSmithing.HEAD_START).isEmpty(), "Head selector allowed extraction");
            require(helper, !menu.shaxe$showsTemplate() && !smithing.getSlot(0).mayPlace(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)),
                "Netherite template offered below diamond");
            smithing.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
            require(helper, !smithing.clickMenuButton(player, ShaxeSmithing.HAMMER_BUTTON), "Non-diamond head upgraded to netherite");
            smithing.getSlot(2).set(new ItemStack(Items.IRON_INGOT, 2));
            require(helper, menu.shaxe$canUpgrade() && smithing.clickMenuButton(player, ShaxeSmithing.HAMMER_BUTTON), "Hammer failed iron upgrade");
            ItemStack upgraded = smithing.getSlot(1).getItem();
            ItemStack head = Heads.get(upgraded, kind);
            require(helper, head.is(ToolMaterials.IRON.tool(kind)) && head.getMaxDamage() == new ItemStack(ToolMaterials.IRON.tool(kind)).getMaxDamage() / 2
                && shaxe.HeadWear.detach(head).getDamageValue() == 11 && head.getTagEnchantments().equals(local.getTagEnchantments())
                && head.getHoverName().equals(local.getHoverName()) && "local payload".equals(head.get(MaterialFixture.PAYLOAD.get()))
                && upgraded.getTagEnchantments().equals(before.getTagEnchantments())
                && "global payload".equals(upgraded.get(MaterialFixture.PAYLOAD.get())) && smithing.getSlot(2).getItem().getCount() == 1,
                "Upgrade lost enchants, metadata or wear, retained wrong material defaults, or consumed more than one material");
            for (HeadKind other : HeadKind.values()) {
                if (other != kind) require(helper, ItemStack.isSameItemSameComponents(Heads.get(upgraded, other), Heads.get(before, other)),
                    "Upgrade changed an unselected head");
            }
            require(helper, !smithing.clickMenuButton(player, ShaxeSmithing.HAMMER_BUTTON), "Repeated hammer consumed same-tier material");
            smithing.getSlot(2).set(new ItemStack(Items.COPPER_INGOT));
            require(helper, !smithing.clickMenuButton(player, ShaxeSmithing.HAMMER_BUTTON), "Hammer accepted a downgrade");
            smithing.getSlot(2).set(new ItemStack(Items.DIAMOND));
            require(helper, smithing.clickMenuButton(player, ShaxeSmithing.HAMMER_BUTTON) && menu.shaxe$showsTemplate(), "Diamond upgrade did not expose template slot");
            smithing.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT, 2));
            require(helper, !smithing.clickMenuButton(player, ShaxeSmithing.HAMMER_BUTTON), "Netherite upgrade succeeded without template");
            smithing.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
            require(helper, smithing.clickMenuButton(player, ShaxeSmithing.HAMMER_BUTTON)
                && Heads.get(smithing.getSlot(1).getItem(), kind).is(ToolMaterials.NETHERITE.tool(kind))
                && smithing.getSlot(0).getItem().isEmpty() && smithing.getSlot(2).getItem().getCount() == 1
                && !menu.shaxe$showsTemplate(), "Netherite upgrade failed or consumed wrong inputs");
            player.getInventory().clearContent();
            smithing.removed(player);
            require(helper, player.getInventory().contains(stack -> stack.is(Shaxe.SHAXE.get()))
                && player.getInventory().contains(stack -> stack.is(Items.NETHERITE_INGOT)), "Closing lost frame or unused material");
        }
        SmithingMenu vanilla = new SmithingMenu(92, player.getInventory(), access);
        vanilla.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        vanilla.getSlot(1).set(new ItemStack(Items.DIAMOND_PICKAXE));
        vanilla.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
        require(helper, vanilla.getSlot(3).safeTake(1, 1, player).is(Items.NETHERITE_PICKAXE), "Normal smithing regressed");
        player.discard();
        helper.succeed();
    }
}
