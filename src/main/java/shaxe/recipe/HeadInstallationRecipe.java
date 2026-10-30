package shaxe.recipe;

import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleSmithingRecipe;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;
import shaxe.HeadItem;
import shaxe.HeadKind;
import shaxe.HeadTemplates;
import shaxe.Heads;
import shaxe.Shaxe;

public final class HeadInstallationRecipe extends SimpleSmithingRecipe {
    public static final MapCodec<HeadInstallationRecipe> CODEC = HeadKind.CODEC
        .xmap(HeadInstallationRecipe::new, recipe -> recipe.kind).fieldOf("kind");
    public static final StreamCodec<RegistryFriendlyByteBuf, HeadInstallationRecipe> STREAM_CODEC =
        NeoForgeStreamCodecs.<RegistryFriendlyByteBuf, HeadKind>enumCodec(HeadKind.class)
            .map(HeadInstallationRecipe::new, recipe -> recipe.kind);
    private final HeadKind kind;

    public HeadInstallationRecipe(HeadKind kind) {
        super(new Recipe.CommonInfo(true));
        this.kind = kind;
    }

    private boolean accepts(SmithingRecipeInput input) {
        ItemStack source = HeadItem.unwrap(input.addition());
        // An occupied slot must be extracted first: replacing it directly would silently consume that native tool.
        return input.template().is(HeadTemplates.item(this.kind)) && input.base().is(Shaxe.SHAXE.get())
            && this.additionIngredient().orElseThrow().test(input.addition())
            && Heads.get(input.base(), this.kind).isEmpty() && this.kind.accepts(source);
    }

    @Override
    public boolean matches(SmithingRecipeInput input, Level level) {
        return this.accepts(input);
    }

    @Override
    public ItemStack assemble(SmithingRecipeInput input) {
        if (!this.accepts(input)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = input.base().copyWithCount(1);
        Heads.set(result, this.kind, HeadItem.unwrap(input.addition()));
        return result;
    }

    @Override
    public Optional<Ingredient> templateIngredient() {
        return Optional.of(Ingredient.of(HeadTemplates.item(this.kind)));
    }

    @Override
    public Ingredient baseIngredient() {
        return Ingredient.of(Shaxe.SHAXE.get());
    }

    @Override
    public Optional<Ingredient> additionIngredient() {
        return Optional.of(Ingredient.of(switch (this.kind) {
            case PICKAXE -> Shaxe.PICKAXE_HEAD.get();
            case AXE -> Shaxe.AXE_HEAD.get();
            case SHOVEL -> Shaxe.SHOVEL_HEAD.get();
        }));
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return PlacementInfo.createFromOptionals(List.of(this.templateIngredient(), Optional.of(this.baseIngredient()),
            this.additionIngredient()));
    }

    @Override
    public List<RecipeDisplay> display() {
        ItemStack source = new ItemStack(switch (this.kind) {
            case PICKAXE -> Items.IRON_PICKAXE;
            case AXE -> Items.IRON_AXE;
            case SHOVEL -> Items.IRON_SHOVEL;
        });
        ItemStack result = new ItemStack(Shaxe.SHAXE.get());
        Heads.set(result, this.kind, source);
        return List.of(new SmithingRecipeDisplay(this.templateIngredient().orElseThrow().display(), this.baseIngredient().display(),
            new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(HeadItem.create(this.kind, source))),
            new SlotDisplay.ItemStackSlotDisplay(ItemStackTemplate.fromNonEmptyStack(result)),
            new SlotDisplay.ItemSlotDisplay(Items.SMITHING_TABLE)));
    }

    @Override
    public RecipeSerializer<HeadInstallationRecipe> getSerializer() {
        return ShaxeRecipes.INSTALLATION.get();
    }
}
