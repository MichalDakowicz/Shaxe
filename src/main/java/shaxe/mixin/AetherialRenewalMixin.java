package shaxe.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import shaxe.*;

@Pseudo
@Mixin(targets = "aetherial.enchant.AeRenewalHandler", remap = false)
abstract class AetherialRenewalMixin {
    @WrapOperation(method = "levelOf", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/item/ItemStack;getOrDefault(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"), require = 0)
    private static Object shaxe$renewal(ItemStack stack, DataComponentType<?> type, Object fallback, Operation<Object> original) {
        if (type != DataComponents.ENCHANTMENTS || !(stack.getItem() instanceof ShaxeItem)) return original.call(stack, type, fallback);
        var levels = new ItemEnchantments.Mutable(stack.getTagEnchantments());
        for (HeadKind kind : HeadKind.values()) {
            if (!Heads.intact(Heads.get(stack, kind))) continue;
            for (var entry : ShaxeEnchantments.effective(stack, kind).getTagEnchantments().entrySet()) {
                levels.upgrade(entry.getKey(), entry.getIntValue());
            }
        }
        // Only Renewal's level helper sees this aggregate; the native handler still visits the Shaxe once,
        // charges essence once and refills one pool. Action-specific effects never use this union.
        return levels.toImmutable();
    }
}
