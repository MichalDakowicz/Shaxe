package shaxe.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import shaxe.ShaxeEnchantments;
import shaxe.ShaxeItem;

/** Aetherial's action readers intentionally use raw components; expose only this action's effective head. */
@Pseudo
@Mixin(targets = {"aetherial.enchant.AeEnchantmentLevels", "aetherial.enchant.AeUtilityHandler",
    "aetherial.enchant.AeNativePowerHandler", "aetherial.enchant.AeBacklashRoll", "aetherial.enchant.AeFragility"}, remap = false)
abstract class AetherialEnchantmentsMixin {
    @WrapOperation(method = "*", at = @At(value = "INVOKE", target =
        "Lnet/minecraft/world/item/ItemStack;getOrDefault(Lnet/minecraft/core/component/DataComponentType;Ljava/lang/Object;)Ljava/lang/Object;"), require = 0)
    private static Object shaxe$effective(ItemStack stack, DataComponentType<?> type, Object fallback, Operation<Object> original) {
        if (type == DataComponents.ENCHANTMENTS && stack.getItem() instanceof ShaxeItem) {
            return ShaxeEnchantments.active(stack).isEmpty() ? stack.getTagEnchantments()
                : ShaxeEnchantments.active(stack).getTagEnchantments();
        }
        return original.call(stack, type, fallback);
    }
}
