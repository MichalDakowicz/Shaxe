package shaxe;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;

/** Common enchantments share a display row, never storage or gameplay scope. */
public final class EnchantmentGroups {
    private EnchantmentGroups() {}

    public static List<Component> rows(ItemStack frame) {
        Map<String, Component> labels = new TreeMap<>();
        Map<String, List<Component>> scopes = new TreeMap<>();
        for (HeadKind kind : HeadKind.values()) {
            for (var entry : Heads.get(frame, kind).getTagEnchantments().entrySet()) {
                String key = entry.getKey().unwrapKey().map(value -> value.identifier().toString()).orElse("") + "/" + entry.getIntValue();
                labels.put(key, Enchantment.getFullname(entry.getKey(), entry.getIntValue()));
                scopes.computeIfAbsent(key, ignored -> new ArrayList<>()).add(Component.translatable("head.shaxe." + kind.getSerializedName()));
            }
        }
        List<Component> rows = new ArrayList<>();
        labels.forEach((key, label) -> {
            List<Component> scope = scopes.get(key);
            var names = Component.empty();
            if (scope.size() == 3) names.append(Component.translatable("container.shaxe.all_heads"));
            else for (int i = 0; i < scope.size(); i++) {
                if (i > 0) names.append(", ");
                names.append(scope.get(i));
            }
            rows.add(label.copy().append(Component.literal(" · ").append(names).withStyle(ChatFormatting.GRAY)));
        });
        return List.copyOf(rows);
    }
}
