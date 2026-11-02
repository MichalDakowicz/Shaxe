package shaxe;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import shaxe.logic.DurabilitySegments;

public final class HeadStatus {
    private HeadStatus() {}

    public static boolean showDurability(ItemStack stack) {
        for (HeadKind kind : HeadKind.values()) {
            ItemStack head = Heads.get(stack, kind);
            if (head.isEmpty() || head.isDamaged() || head.isBroken()) return true;
        }
        return false;
    }

    public static int filledPixels(ItemStack head, int width) {
        if (head.isEmpty()) return 0;
        return !head.isDamageableItem() ? width
                : DurabilitySegments.fill(head.getDamageValue(), head.getMaxDamage(), width);
    }

    public static Component durability(ItemStack head) {
        if (head.has(DataComponents.UNBREAKABLE)) {
            return Component.translatable("tooltip.shaxe.unbreakable").withStyle(ChatFormatting.AQUA);
        }
        if (!head.isDamageableItem()) {
            return Component.translatable("tooltip.shaxe.no_wear").withStyle(ChatFormatting.GRAY);
        }
        int remaining = Math.max(0, head.getMaxDamage() - head.getDamageValue());
        return Component.translatable(head.isBroken() ? "tooltip.shaxe.broken" : "tooltip.shaxe.durability",
                remaining, head.getMaxDamage()).withStyle(head.isBroken() ? ChatFormatting.RED : ChatFormatting.GRAY);
    }

    public static void append(ItemStack shaxe, Consumer<Component> output) {
        for (HeadKind kind : HeadKind.values()) {
            ItemStack head = Heads.get(shaxe, kind);
            Component label = Component.translatable("head.shaxe." + kind.getSerializedName());
            if (head.isEmpty()) {
                output.accept(Component.translatable("tooltip.shaxe.missing", label).withStyle(ChatFormatting.DARK_GRAY));
                continue;
            }
            output.accept(Component.translatable("tooltip.shaxe.head", label, head.getHoverName())
                    .withStyle(ChatFormatting.GRAY));
            output.accept(Component.literal("  ").append(durability(head)));
        }
        EnchantmentGroups.rows(shaxe).forEach(output);
        output.accept(Component.translatable("tooltip.shaxe.bar_order").withStyle(ChatFormatting.DARK_GRAY));
        output.accept(Component.translatable("tooltip.shaxe.extract").withStyle(ChatFormatting.DARK_GRAY));
        if (!shaxe.getTagEnchantments().isEmpty()) {
            // Vanilla prints the raw root enchantments after appendHoverText; label that following block once.
            output.accept(Component.translatable("tooltip.shaxe.global").withStyle(ChatFormatting.AQUA));
        }
    }
}
