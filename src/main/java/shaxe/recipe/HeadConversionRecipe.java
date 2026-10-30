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
import shaxe.HeadItem;
import shaxe.HeadKind;

public final class HeadConversionRecipe extends CustomRecipe {
    public static final HeadConversionRecipe INSTANCE = new HeadConversionRecipe();
    public static final MapCodec<HeadConversionRecipe> CODEC = MapCodec.unit(INSTANCE);
    public static final StreamCodec<RegistryFriendlyByteBuf, HeadConversionRecipe> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    private HeadConversionRecipe() {}

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !this.assemble(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        if (input.ingredientCount() != 1) {
            return ItemStack.EMPTY;
        }
        for (ItemStack source : input.items()) {
            if (source.isEmpty()) {
                continue;
            }
            if (source.getItem() instanceof HeadItem) {
                return HeadItem.unwrap(source);
            }
            for (HeadKind kind : HeadKind.values()) {
                if (kind.accepts(source)) {
                    return HeadItem.create(kind, source);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        // The output already contains the source: a source-defined remainder would duplicate it.
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);
    }

    @Override
    public RecipeSerializer<HeadConversionRecipe> getSerializer() {
        return ShaxeRecipes.CONVERSION.get();
    }
}
