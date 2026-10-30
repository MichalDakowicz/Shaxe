package shaxe;

import net.minecraft.tags.ItemTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.util.StringRepresentable;
import com.mojang.serialization.Codec;
import java.util.Locale;

public enum HeadKind implements StringRepresentable {
    PICKAXE(ItemTags.PICKAXES), AXE(ItemTags.AXES), SHOVEL(ItemTags.SHOVELS);

    public static final Codec<HeadKind> CODEC = StringRepresentable.fromEnum(HeadKind::values);
    private final TagKey<Item> tag;

    HeadKind(TagKey<Item> tag) {
        this.tag = tag;
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public boolean accepts(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof ShaxeItem) {
            return false;
        }
        // Tags admit tools from arbitrary materials; the class fallback also admits untagged native subclasses.
        if (stack.is(this.tag) || switch (this) {
            case PICKAXE -> false;
            case AXE -> stack.getItem() instanceof AxeItem;
            case SHOVEL -> stack.getItem() instanceof ShovelItem;
        }) return true;
        // Before joining a world the client has not received item-tag contents. Tool rules still carry
        // their named block tags, so creative previews and generated models can recognize plain Item picks.
        var tool = stack.get(DataComponents.TOOL);
        if (tool == null) return false;
        var mineable = switch (this) {
            case PICKAXE -> BlockTags.MINEABLE_WITH_PICKAXE;
            case AXE -> BlockTags.MINEABLE_WITH_AXE;
            case SHOVEL -> BlockTags.MINEABLE_WITH_SHOVEL;
        };
        return tool.rules().stream().anyMatch(rule -> rule.blocks().unwrapKey().filter(mineable::equals).isPresent()
                && rule.speed().isPresent());
    }
}
