package shaxe;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;

public final class HeadItem extends Item {
    private static final List<DataComponentType<?>> EDITABLE = List.of(
        DataComponents.ENCHANTABLE, DataComponents.MAX_DAMAGE, DataComponents.DAMAGE, DataComponents.ENCHANTMENTS,
        DataComponents.REPAIRABLE, DataComponents.REPAIR_COST, DataComponents.CUSTOM_NAME, DataComponents.UNBREAKABLE);
    private final HeadKind kind;

    public HeadItem(HeadKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public HeadKind kind() {
        return this.kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
            net.minecraft.world.item.component.TooltipDisplay display,
            java.util.function.Consumer<net.minecraft.network.chat.Component> output,
            net.minecraft.world.item.TooltipFlag flag) {
        ItemStack source = unwrap(stack);
        if (!source.isEmpty() && display.shows(Shaxe.SOURCE_TOOL.get())) {
            output.accept(net.minecraft.network.chat.Component.translatable("tooltip.shaxe.source", source.getHoverName())
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
            output.accept(HeadStatus.durability(source));
            output.accept(net.minecraft.network.chat.Component.translatable("tooltip.shaxe.head_use")
                    .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        }
    }

    public static ItemStack create(HeadKind kind, ItemStack source) {
        if (!kind.accepts(source) || source.getItem() instanceof HeadItem) {
            throw new IllegalArgumentException("Source tool does not match detached head kind " + kind);
        }
        Item item = switch (kind) {
            case PICKAXE -> Shaxe.PICKAXE_HEAD.get();
            case AXE -> Shaxe.AXE_HEAD.get();
            case SHOVEL -> Shaxe.SHOVEL_HEAD.get();
        };
        ItemStack result = new ItemStack(item);
        result.set(Shaxe.SOURCE_TOOL.get(), ItemContainerContents.fromItems(List.of(source.copyWithCount(1))));
        copyEditable(source, result);
        return result;
    }

    public static ItemStack unwrap(ItemStack stack) {
        if (!(stack.getItem() instanceof HeadItem item)) {
            return ItemStack.EMPTY;
        }
        ItemStack source = stack.getOrDefault(Shaxe.SOURCE_TOOL.get(), ItemContainerContents.EMPTY).copyOne();
        if (source.getItem() instanceof HeadItem || !item.kind.accepts(source)) {
            return ItemStack.EMPTY;
        }
        // Vanilla enchanting/anvil operations edit the wrapper; their edits must override the stored snapshot.
        copyEditable(stack, source);
        return source;
    }

    public static boolean sameSourceType(ItemStack first, ItemStack second) {
        ItemStack left = unwrap(first);
        ItemStack right = unwrap(second);
        if (left.isEmpty() || right.isEmpty() || first.getItem() != second.getItem()) {
            return false;
        }
        // Generic material-based tools may share an item ID, so their immutable mod components matter too.
        for (DataComponentType<?> type : List.of(DataComponents.DAMAGE, DataComponents.ENCHANTMENTS,
            DataComponents.REPAIR_COST, DataComponents.CUSTOM_NAME)) {
            left.remove(type);
            right.remove(type);
        }
        return ItemStack.isSameItemSameComponents(left, right);
    }

    private static void copyEditable(ItemStack from, ItemStack to) {
        for (DataComponentType<?> type : EDITABLE) {
            copyComponent(from, to, type);
        }
    }

    private static <T> void copyComponent(ItemStack from, ItemStack to, DataComponentType<T> type) {
        T value = from.get(type);
        if (value == null) {
            to.remove(type);
        } else {
            to.set(type, value);
        }
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        ItemStack source = unwrap(stack);
        return !source.isEmpty() && source.supportsEnchantment(enchantment);
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        ItemStack source = unwrap(stack);
        return !source.isEmpty() && source.isPrimaryItemFor(enchantment);
    }

    @Override
    public boolean isCombineRepairable(ItemStack stack) {
        // Vanilla's crafting repair makes a bare generic item and would erase the entire native source stack.
        return false;
    }
}
