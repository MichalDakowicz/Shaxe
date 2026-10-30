package shaxe.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import shaxe.HeadItem;
import shaxe.HeadKind;

public final class HeadCraftRecipe extends NormalCraftingRecipe {
    public static final MapCodec<HeadCraftRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
        CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(recipe -> recipe.bookInfo),
        ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.pattern),
        HeadKind.CODEC.fieldOf("kind").forGetter(recipe -> recipe.kind),
        ItemStackTemplate.CODEC.fieldOf("source_tool").forGetter(recipe -> recipe.source)
    ).apply(instance, HeadCraftRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, HeadCraftRecipe> STREAM_CODEC = StreamCodec.composite(
        Recipe.CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
        CraftingRecipe.CraftingBookInfo.STREAM_CODEC, recipe -> recipe.bookInfo,
        ShapedRecipePattern.STREAM_CODEC, recipe -> recipe.pattern,
        NeoForgeStreamCodecs.enumCodec(HeadKind.class), recipe -> recipe.kind,
        ItemStackTemplate.STREAM_CODEC, recipe -> recipe.source,
        HeadCraftRecipe::new);
    private final ShapedRecipePattern pattern;
    private final HeadKind kind;
    private final ItemStackTemplate source;

    public HeadCraftRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo,
        ShapedRecipePattern pattern, HeadKind kind, ItemStackTemplate source) {
        super(commonInfo, bookInfo);
        this.pattern = pattern;
        this.kind = kind;
        this.source = source;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return this.pattern.matches(input) && this.kind.accepts(this.source.create());
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        return this.pattern.matches(input) && this.kind.accepts(this.source.create())
            ? HeadItem.create(this.kind, this.source.create()) : ItemStack.EMPTY;
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return PlacementInfo.createFromOptionals(this.pattern.ingredients());
    }

    @Override
    public List<RecipeDisplay> display() {
        return List.of(new ShapedCraftingRecipeDisplay(this.pattern.width(), this.pattern.height(),
            this.pattern.ingredients().stream().map(ingredient -> ingredient.map(value -> value.display())
                .orElse(SlotDisplay.Empty.INSTANCE)).toList(),
            new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(HeadItem.create(this.kind, this.source.create()))),
            new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)));
    }

    @Override
    public RecipeSerializer<HeadCraftRecipe> getSerializer() {
        return ShaxeRecipes.HEAD_CRAFTING.get();
    }
}
