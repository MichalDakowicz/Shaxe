package shaxe;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

public final class ShaxeEnchantments {
    private ShaxeEnchantments() {}

    public static void select(ItemStack stack, @Nullable HeadKind kind) {
        if (kind == null) {
            stack.remove(Shaxe.ACTIVE_HEAD.get());
        } else if (stack.get(Shaxe.ACTIVE_HEAD.get()) != kind) {
            stack.set(Shaxe.ACTIVE_HEAD.get(), kind);
        }
    }

    public static ItemStack active(ItemStack stack) {
        HeadKind kind = stack.get(Shaxe.ACTIVE_HEAD.get());
        if (kind == null) {
            kind = Heads.combatHead(stack);
        }
        return kind == null || !Heads.intact(Heads.get(stack, kind)) ? ItemStack.EMPTY : effective(stack, kind);
    }

    public static ItemStack effective(ItemStack stack, HeadKind kind) {
        ItemStack source = Heads.get(stack, kind);
        if (!source.isEmpty()) {
            source.set(DataComponents.ENCHANTMENTS, merge(stack.getTagEnchantments(), source.getTagEnchantments(), source));
            SharedIntegrity.project(stack, source);
        }
        return source;
    }

    public static ItemEnchantments merge(ItemEnchantments global, ItemEnchantments local, ItemStack source) {
        ItemEnchantments.Mutable result = new ItemEnchantments.Mutable(local);
        List<Holder<Enchantment>> accepted = new ArrayList<>(local.keySet());
        for (var entry : global.entrySet()) {
            Holder<Enchantment> enchantment = entry.getKey();
            if (!source.supportsEnchantment(enchantment)) {
                continue;
            }
            // A head's explicit choice wins over an incompatible global enchantment, including Silk/Fortune.
            if (accepted.stream().allMatch(other -> other.equals(enchantment) || Enchantment.areCompatible(other, enchantment))) {
                result.upgrade(enchantment, entry.getIntValue());
                accepted.add(enchantment);
            }
        }
        return result.toImmutable();
    }

    static void storeAfterUse(ItemStack stack, HeadKind kind, ItemStack original, ItemStack used) {
        if (!used.isEmpty()) {
            SharedIntegrity.storeUsed(stack, used);
            var local = original.get(DataComponents.ENCHANTMENTS);
            if (local == null) {
                used.remove(DataComponents.ENCHANTMENTS);
            } else {
                used.set(DataComponents.ENCHANTMENTS, local);
            }
        }
        Heads.storeAfterUse(stack, kind, original, used);
    }

    /** Called inside the native orb repair method, after pickup cancellation and before ordinary armor repair. */
    public static int repairFromXp(ServerPlayer player, int amount) {
        int remaining = amount;
        for (EquipmentSlot slot : EquipmentSlot.VALUES) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!(stack.getItem() instanceof ShaxeItem)) {
                continue;
            }
            for (HeadKind kind : HeadKind.values()) {
                if (remaining <= 0) {
                    return 0;
                }
                ItemStack original = Heads.get(stack, kind);
                if (!original.isDamaged()) {
                    continue;
                }
                ItemStack effective = effective(stack, kind);
                var enchants = effective.getAllEnchantments(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT));
                boolean eligible = enchants.keySet().stream().anyMatch(enchantment -> enchantment.value().matchingSlot(slot)
                    && enchantment.value().effects().has(EnchantmentEffectComponents.REPAIR_WITH_XP));
                if (!eligible) {
                    continue;
                }
                int capacity = EnchantmentHelper.modifyDurabilityToRepairFromXp(player.level(), effective,
                    (int) (remaining * effective.getXpRepairRatio()));
                if (capacity <= 0) {
                    continue;
                }
                int repair = Math.min(capacity, original.getDamageValue());
                original.setDamageValue(original.getDamageValue() - repair);
                Heads.set(stack, kind, original);
                remaining -= repair * remaining / capacity;
            }
        }
        return remaining;
    }
}
