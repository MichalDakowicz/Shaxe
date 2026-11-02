package shaxe.recipe;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import shaxe.Shaxe;

public final class ShaxeRecipes {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, Shaxe.MOD_ID);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ShaxeCraftRecipe>> SHAXE_CRAFTING =
        SERIALIZERS.register("shaxe_crafting", () -> new RecipeSerializer<>(ShaxeCraftRecipe.CODEC, ShaxeCraftRecipe.STREAM_CODEC));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<HeadConversionRecipe>> CONVERSION =
        SERIALIZERS.register("head_conversion", () -> new RecipeSerializer<>(HeadConversionRecipe.CODEC, HeadConversionRecipe.STREAM_CODEC));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<HeadCraftRecipe>> HEAD_CRAFTING =
        SERIALIZERS.register("head_crafting", () -> new RecipeSerializer<>(HeadCraftRecipe.CODEC, HeadCraftRecipe.STREAM_CODEC));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<HeadInstallationRecipe>> INSTALLATION =
        SERIALIZERS.register("head_installation", () -> new RecipeSerializer<>(HeadInstallationRecipe.CODEC, HeadInstallationRecipe.STREAM_CODEC));
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<HeadExtractionRecipe>> EXTRACTION =
        SERIALIZERS.register("head_extraction", () -> new RecipeSerializer<>(HeadExtractionRecipe.CODEC, HeadExtractionRecipe.STREAM_CODEC));

    private ShaxeRecipes() {}

    public static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }
}
