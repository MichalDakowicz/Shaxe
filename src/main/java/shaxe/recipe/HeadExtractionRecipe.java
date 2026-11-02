package shaxe.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;
import shaxe.HeadItem;
import shaxe.HeadKind;
import shaxe.HeadTemplates;
import shaxe.Heads;
import shaxe.Shaxe;

public final class HeadExtractionRecipe extends CustomRecipe {
    public static final HeadExtractionRecipe INSTANCE = new HeadExtractionRecipe();
    public static final MapCodec<HeadExtractionRecipe> CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, HeadExtractionRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    private HeadExtractionRecipe() {}

    private record Match(int frameSlot, HeadKind kind) {}

    private static @Nullable Match find(CraftingInput input) {
        if (input.ingredientCount() != 2) {
            return null;
        }
        int frameSlot = -1;
        HeadKind kind = null;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.is(Shaxe.SHAXE.get())) {
                if (frameSlot != -1) {
                    return null;
                }
                frameSlot = slot;
            } else if (!stack.isEmpty()) {
                HeadKind candidate = HeadTemplates.kind(stack);
                if (kind != null || candidate == null) {
                    return null;
                }
                kind = candidate;
            }
        }
        return frameSlot >= 0 && kind != null && kind.accepts(Heads.get(input.getItem(frameSlot), kind))
            ? new Match(frameSlot, kind) : null;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return find(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        Match match = find(input);
        return match == null ? ItemStack.EMPTY : HeadItem.create(match.kind(), shaxe.SharedIntegrity.takeHead(
            input.getItem(match.frameSlot()).copyWithCount(1), match.kind()));
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> result = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        Match match = find(input);
        if (match != null) {
            ItemStack frame = input.getItem(match.frameSlot()).copyWithCount(1);
            shaxe.SharedIntegrity.takeHead(frame, match.kind());
            result.set(match.frameSlot(), frame);
        }
        return result;
    }

    @Override
    public RecipeSerializer<HeadExtractionRecipe> getSerializer() {
        return ShaxeRecipes.EXTRACTION.get();
    }
}
