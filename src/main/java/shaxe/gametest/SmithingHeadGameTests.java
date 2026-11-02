package shaxe.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.block.Blocks;
import shaxe.HeadItem;
import shaxe.HeadKind;
import shaxe.HeadTemplates;
import shaxe.Heads;
import shaxe.Shaxe;

final class SmithingHeadGameTests {
    private SmithingHeadGameTests() {}

    private static void require(GameTestHelper helper, boolean value, String message) {
        if (!value) {
            helper.fail(message);
        }
    }

    private static ItemStack source(HeadKind kind) {
        Item item = switch (kind) {
            case PICKAXE -> MaterialFixture.PICKAXE.get();
            case AXE -> Items.DIAMOND_AXE;
            case SHOVEL -> Items.GOLDEN_SHOVEL;
        };
        ItemStack result = new ItemStack(item);
        result.setDamageValue(7);
        result.set(MaterialFixture.PAYLOAD.get(), "source payload " + kind);
        result.set(DataComponents.CUSTOM_NAME, Component.literal("Original " + kind));
        result.set(DataComponents.REPAIR_COST, 3);
        return result;
    }

    static void install(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        BlockPos table = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(table, Blocks.SMITHING_TABLE.defaultBlockState());
        ItemStack frame = new ItemStack(Shaxe.SHAXE.get());
        frame.set(MaterialFixture.PAYLOAD.get(), "global frame component");
        frame.set(DataComponents.CUSTOM_NAME, Component.literal("Keep frame name"));
        frame.set(DataComponents.REPAIR_COST, 11);
        for (HeadKind kind : HeadKind.values()) {
            ItemStack nativeSource = source(kind);
            ItemStack addition = HeadItem.create(kind, nativeSource);
            ItemStack originalFrame = frame.copy();
            ItemStack originalAddition = addition.copy();
            SmithingMenu menu = new SmithingMenu(60 + kind.ordinal(), player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), table));
            require(helper, menu.getSlot(0).mayPlace(new ItemStack(HeadTemplates.item(kind))), "Native template property set rejected Shaxe template");
            require(helper, menu.getSlot(1).mayPlace(frame), "Native base property set rejected Shaxe frame");
            require(helper, menu.getSlot(2).mayPlace(addition), "Native addition property set rejected detached head");
            menu.getSlot(0).set(new ItemStack(HeadTemplates.item(kind), 2));
            menu.getSlot(1).set(frame);
            menu.getSlot(2).set(addition);
            require(helper, !menu.getSlot(3).getItem().isEmpty(), "Native smithing menu did not select installation");
            require(helper, ItemStack.isSameItemSameComponents(originalFrame, frame)
                && ItemStack.isSameItemSameComponents(originalAddition, addition), "Smithing preview mutated input components");
            ItemStack installed = menu.getSlot(3).safeTake(1, 1, player);
            require(helper, installed.getCount() == 1 && menu.getSlot(0).getItem().getCount() == 1
                && menu.getSlot(1).getItem().isEmpty() && menu.getSlot(2).getItem().isEmpty(), "Native smithing consumed wrong inputs/counts");
            require(helper, ItemStack.isSameItemSameComponents(nativeSource, shaxe.HeadWear.detach(Heads.get(installed, kind))), "Installation lost original native source state");
            for (HeadKind other : HeadKind.values()) {
                if (other != kind) {
                    require(helper, ItemStack.isSameItemSameComponents(Heads.get(originalFrame, other), Heads.get(installed, other)),
                        "Installation changed another native head");
                }
            }
            require(helper, "global frame component".equals(installed.get(MaterialFixture.PAYLOAD.get()))
                && installed.getOrDefault(DataComponents.REPAIR_COST, 0) == 11
                && installed.getHoverName().getString().equals("Keep frame name"), "Installation erased global frame state");
            frame = installed;
        }
        ItemStack addition = HeadItem.create(HeadKind.PICKAXE, source(HeadKind.PICKAXE));
        for (SmithingRecipeInput bad : List.of(
            new SmithingRecipeInput(new ItemStack(Shaxe.PICKAXE_TEMPLATE.get()), frame, addition),
            new SmithingRecipeInput(new ItemStack(Shaxe.AXE_TEMPLATE.get()), new ItemStack(Shaxe.SHAXE.get()), addition),
            new SmithingRecipeInput(new ItemStack(Shaxe.PICKAXE_TEMPLATE.get()), new ItemStack(Items.STICK), addition),
            new SmithingRecipeInput(new ItemStack(Shaxe.PICKAXE_TEMPLATE.get()), new ItemStack(Shaxe.SHAXE.get()), new ItemStack(Shaxe.PICKAXE_HEAD.get())),
            new SmithingRecipeInput(new ItemStack(Shaxe.PICKAXE_TEMPLATE.get()), new ItemStack(Shaxe.SHAXE.get()), new ItemStack(Items.DIAMOND))
        )) {
            require(helper, helper.getLevel().recipeAccess().getRecipeFor(RecipeType.SMITHING, bad, helper.getLevel()).isEmpty(),
                "Smithing accepted occupied slot, mismatched template, malformed head, wrong base or material");
        }
        player.discard();
        helper.succeed();
    }

    static void extract(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        BlockPos table = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
        ItemStack frame = Heads.create(source(HeadKind.PICKAXE), source(HeadKind.AXE), source(HeadKind.SHOVEL));
        frame.set(MaterialFixture.PAYLOAD.get(), "extract keeps global");
        frame.set(DataComponents.CUSTOM_NAME, Component.literal("Frame stays named"));
        for (HeadKind kind : HeadKind.values()) {
            CraftingMenu menu = new CraftingMenu(70 + kind.ordinal(), player.getInventory(), ContainerLevelAccess.create(helper.getLevel(), table));
            ItemStack original = frame.copy();
            menu.getSlot(1).set(frame);
            menu.getSlot(5).set(new ItemStack(HeadTemplates.item(kind), 2));
            require(helper, ItemStack.isSameItemSameComponents(original, frame), "Extraction preview mutated the input");
            ItemStack extracted = menu.getSlot(0).safeTake(1, 1, player);
            require(helper, extracted.getCount() == 1 && extracted.getItem() instanceof HeadItem
                && ItemStack.isSameItemSameComponents(shaxe.HeadWear.detach(Heads.get(original, kind)), HeadItem.unwrap(extracted)), "Extraction lost native head/components");
            ItemStack remainder = menu.getSlot(1).getItem();
            require(helper, remainder.is(Shaxe.SHAXE.get()) && remainder.getCount() == 1 && Heads.get(remainder, kind).isEmpty(),
                "Extraction did not return exactly one frame with target removed");
            require(helper, menu.getSlot(5).getItem().getCount() == 1 && menu.getSlot(0).getItem().isEmpty(), "Extraction duplicated output or consumed wrong template count");
            for (HeadKind other : HeadKind.values()) {
                if (other != kind) {
                    require(helper, ItemStack.isSameItemSameComponents(Heads.get(original, other), Heads.get(remainder, other)),
                        "Extraction changed an unrelated head");
                }
            }
            require(helper, "extract keeps global".equals(remainder.get(MaterialFixture.PAYLOAD.get()))
                && remainder.getHoverName().getString().equals("Frame stays named"), "Extraction erased global frame state");
            menu.getSlot(1).set(ItemStack.EMPTY);
            frame = remainder;
        }
        CraftingInput empty = CraftingInput.of(2, 1, List.of(frame, new ItemStack(Shaxe.PICKAXE_TEMPLATE.get())));
        require(helper, helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, empty, helper.getLevel()).isEmpty(),
            "Extraction accepted an empty head slot");
        require(helper, player.getInventory().isEmpty(), "Extraction generated extra inventory remainders");
        player.discard();
        helper.succeed();
    }

    static void recipes(GameTestHelper helper) {
        CraftingInput frame = CraftingInput.of(1, 3, List.of(new ItemStack(Items.IRON_NUGGET), new ItemStack(Items.STICK), new ItemStack(Items.STICK)));
        var frameRecipe = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, frame, helper.getLevel()).orElseThrow();
        require(helper, frameRecipe.value().assemble(frame).is(Shaxe.SHAXE.get()), "Frame recipe manager selected wrong output");
        for (HeadKind kind : HeadKind.values()) {
            List<ItemStack> ingredients = switch (kind) {
                case PICKAXE -> List.of(new ItemStack(Items.PAPER), new ItemStack(Items.PAPER), new ItemStack(Items.PAPER),
                    ItemStack.EMPTY, new ItemStack(Items.FLINT), ItemStack.EMPTY);
                case AXE -> List.of(new ItemStack(Items.PAPER), new ItemStack(Items.PAPER), new ItemStack(Items.PAPER), new ItemStack(Items.FLINT));
                case SHOVEL -> List.of(new ItemStack(Items.PAPER), new ItemStack(Items.FLINT), new ItemStack(Items.FLINT));
            };
            int width = switch (kind) { case PICKAXE -> 3; case AXE -> 2; case SHOVEL -> 1; };
            CraftingInput input = CraftingInput.of(width, ingredients.size() / width, ingredients);
            var selected = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow();
            ItemStack output = selected.value().assemble(input);
            require(helper, output.is(HeadTemplates.item(kind)) && output.getCount() == 4, "Template recipe did not yield four matching templates");
        }
        helper.succeed();
    }
}
