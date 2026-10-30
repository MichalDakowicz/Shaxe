package shaxe;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SmithingTemplateItem;
import org.jspecify.annotations.Nullable;

public final class HeadTemplates {
    private HeadTemplates() {}

    public static SmithingTemplateItem create(HeadKind kind, Item.Properties properties) {
        String prefix = "item.shaxe." + kind.getSerializedName() + "_template";
        return new SmithingTemplateItem(Component.translatable("item.shaxe.template.applies_to"),
            Component.translatable(prefix + ".ingredients"), Component.translatable("item.shaxe.template.base_slot"),
            Component.translatable(prefix + ".addition_slot"),
            List.of(Identifier.withDefaultNamespace("container/slot/hoe")),
            List.of(Identifier.withDefaultNamespace("container/slot/" + kind.getSerializedName())), properties);
    }

    public static Item item(HeadKind kind) {
        return switch (kind) {
            case PICKAXE -> Shaxe.PICKAXE_TEMPLATE.get();
            case AXE -> Shaxe.AXE_TEMPLATE.get();
            case SHOVEL -> Shaxe.SHOVEL_TEMPLATE.get();
        };
    }

    public static @Nullable HeadKind kind(ItemStack stack) {
        for (HeadKind kind : HeadKind.values()) {
            if (stack.is(item(kind))) {
                return kind;
            }
        }
        return null;
    }
}
