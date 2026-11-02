package shaxe.client;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import shaxe.*;

/** Display grouping never changes the actual local/shared enchantment components. */
public final class AnvilInspection {
    private AnvilInspection() {}

    public static Component tooltip(ItemStack frame, ItemStack proposed, Component row) {
        String text = row.getString();
        Set<Holder<Enchantment>> keys = new LinkedHashSet<>(frame.getTagEnchantments().keySet());
        keys.addAll(proposed.getTagEnchantments().keySet());
        for (HeadKind kind : HeadKind.values()) {
            keys.addAll(Heads.get(frame, kind).getTagEnchantments().keySet());
            keys.addAll(Heads.get(proposed, kind).getTagEnchantments().keySet());
        }
        for (var key : keys) {
            if (!text.contains(key.value().description().getString())) continue;
            var id = key.unwrapKey().map(value -> value.identifier()).orElse(null);
            if (id == null) continue;
            for (String suffix : List.of(".desc", ".description")) {
                String translation = "enchantment." + id.getNamespace() + "." + id.getPath().replace('/', '.') + suffix;
                if (net.minecraft.locale.Language.getInstance().has(translation)) {
                    return row.copy().append("\n").append(Component.translatable(translation).withStyle(ChatFormatting.GRAY));
                }
            }
        }
        return row;
    }

    public static List<Component> rows(ItemStack frame, int target, ItemStack proposed) {
        List<Component> rows = new ArrayList<>();
        rows.add(Component.translatable("container.shaxe.shared").withStyle(ChatFormatting.AQUA));
        enchants(rows, frame);
        if (target == 0) {
            rows.add(Component.translatable("container.shaxe.on_heads").withStyle(ChatFormatting.AQUA));
            rows.addAll(EnchantmentGroups.rows(frame));
        } else {
            HeadKind kind = HeadKind.values()[target - 1];
            ItemStack head = Heads.get(frame, kind);
            rows.add(Component.translatable("container.shaxe.local").withStyle(ChatFormatting.AQUA));
            rows.add(head.isEmpty() ? Component.translatable("tooltip.shaxe.missing", Component.translatable("head.shaxe." + kind.getSerializedName()))
                : HeadStatus.durability(head));
            enchants(rows, head);
            if (!frame.getTagEnchantments().isEmpty() && !head.isEmpty()) {
                rows.add(Component.translatable("container.shaxe.effective").withStyle(ChatFormatting.AQUA));
                ItemStack effective = ShaxeEnchantments.effective(frame, kind);
                enchants(rows, effective);
                for (var entry : frame.getTagEnchantments().entrySet()) {
                    if (effective.getTagEnchantments().getLevel(entry.getKey()) < entry.getIntValue()) {
                        rows.add(Component.translatable("container.shaxe.blocked", Enchantment.getFullname(entry.getKey(), entry.getIntValue()))
                            .withStyle(ChatFormatting.YELLOW));
                    }
                }
            }
        }
        rows.add(Component.translatable("container.shaxe.changes").withStyle(ChatFormatting.GOLD));
        if (proposed.isEmpty()) {
            rows.add(Component.translatable("container.shaxe.no_result").withStyle(ChatFormatting.GRAY));
        } else {
            ItemStack before = target == 0 ? frame : Heads.get(frame, HeadKind.values()[target - 1]);
            ItemStack after = target == 0 ? proposed : Heads.get(proposed, HeadKind.values()[target - 1]);
            if (target > 0 && before.getItem() != after.getItem()) rows.add(after.getHoverName());
            if (before.getDamageValue() != after.getDamageValue()) rows.add(HeadStatus.durability(after));
            Set<Holder<Enchantment>> keys = new LinkedHashSet<>(before.getTagEnchantments().keySet());
            keys.addAll(after.getTagEnchantments().keySet());
            keys.stream().sorted(Comparator.comparing(value -> value.unwrapKey().map(key -> key.identifier().toString()).orElse("")))
                .forEach(key -> {
                    int oldLevel = before.getTagEnchantments().getLevel(key);
                    int newLevel = after.getTagEnchantments().getLevel(key);
                    if (oldLevel != newLevel) rows.add(Component.literal(oldLevel + " → " + newLevel + "  ")
                        .append(key.value().description()).withStyle(newLevel >= oldLevel ? ChatFormatting.GREEN : ChatFormatting.RED));
                });
            if (!before.getHoverName().equals(after.getHoverName())) rows.add(Component.literal("→ ").append(after.getHoverName()));
        }
        var type = SharedIntegrity.type();
        Object pool = type == null ? null : frame.get(type);
        if (pool != null) rows.add(Component.translatable("container.shaxe.integrity", SharedIntegrity.current(pool), SharedIntegrity.max(pool))
            .withStyle(ChatFormatting.LIGHT_PURPLE));
        return List.copyOf(rows);
    }

    private static void enchants(List<Component> rows, ItemStack stack) {
        if (stack.getTagEnchantments().isEmpty()) rows.add(Component.translatable("container.shaxe.none").withStyle(ChatFormatting.GRAY));
        stack.getTagEnchantments().entrySet().stream().sorted(Comparator.comparing(entry ->
            entry.getKey().unwrapKey().map(key -> key.identifier().toString()).orElse(""))).forEach(entry ->
                rows.add(Enchantment.getFullname(entry.getKey(), entry.getIntValue())));
    }

}
