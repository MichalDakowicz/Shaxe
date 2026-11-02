package shaxe.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.crafting.display.*;
import net.minecraft.world.level.Level;
import shaxe.Heads;

public final class ShaxeCraftRecipe extends NormalCraftingRecipe {
    public static final MapCodec<ShaxeCraftRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.pattern),
        ItemStackTemplate.CODEC.listOf().fieldOf("heads").forGetter(recipe -> recipe.heads)
    ).apply(instance, ShaxeCraftRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShaxeCraftRecipe> STREAM_CODEC = StreamCodec.composite(
        ShapedRecipePattern.STREAM_CODEC, recipe -> recipe.pattern,
        ItemStackTemplate.STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()), recipe -> recipe.heads,
        ShaxeCraftRecipe::new);
    private final ShapedRecipePattern pattern;
    private final List<ItemStackTemplate> heads;

    public ShaxeCraftRecipe(ShapedRecipePattern pattern, List<ItemStackTemplate> heads) {
        super(new Recipe.CommonInfo(true), new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.EQUIPMENT, "shaxe"));
        if (heads.size() != 3 || pattern.width() != 3 || pattern.height() != 3) {
            throw new IllegalArgumentException("Shaxe requires a 3x3 pattern and three native heads");
        }
        this.pattern = pattern;
        this.heads = List.copyOf(heads);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.width() != 3 || input.height() != 3) return false;
        // This deliberately does not mirror: each material position names a specific physical head.
        for (int i = 0; i < 9; i++) {
            var ingredient = this.pattern.ingredients().get(i);
            if (ingredient.isPresent() ? !ingredient.get().test(input.getItem(i)) : !input.getItem(i).isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return this.matches(input, null) ? Heads.create(this.heads.get(0).create(), this.heads.get(1).create(),
            this.heads.get(2).create()) : ItemStack.EMPTY;
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return PlacementInfo.createFromOptionals(this.pattern.ingredients());
    }

    @Override
    public List<RecipeDisplay> display() {
        ItemStack result = Heads.create(this.heads.get(0).create(), this.heads.get(1).create(), this.heads.get(2).create());
        return List.of(new ShapedCraftingRecipeDisplay(3, 3, this.pattern.ingredients().stream()
            .map(value -> value.map(Ingredient::display).orElse(SlotDisplay.Empty.INSTANCE)).toList(),
            new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(result)),
            new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)));
    }

    @Override
    public RecipeSerializer<ShaxeCraftRecipe> getSerializer() {
        return ShaxeRecipes.SHAXE_CRAFTING.get();
    }
}
