package shaxe.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import shaxe.*;

@Pseudo
@Mixin(targets = "aetherial.integrity.AeIntegrityGrant", remap = false)
abstract class AetherialIntegrityGrantMixin {
    @WrapMethod(method = "ensureFor")
    private static boolean shaxe$sharedPool(RegistryAccess access, ItemStack stack, Operation<Boolean> original) {
        if (!(stack.getItem() instanceof ShaxeItem)) return original.call(access, stack);
        SharedIntegrity.normalize(stack);
        var type = SharedIntegrity.type();
        Object before = stack.get(type);
        Object pool = null;
        for (HeadKind kind : HeadKind.values()) {
            ItemStack view = ShaxeEnchantments.effective(stack, kind);
            if (view.isEmpty()) continue;
            original.call(access, view);
            pool = SharedIntegrity.largest(pool, view.get(type));
        }
        // A larger required pool may widen capacity, but native ensureFor has already preserved current
        // points on the projected view. No active-head change clears or refills another head's pool.
        if (pool == null) stack.remove(type); else stack.set(type, SharedIntegrity.largest(before, pool));
        SharedIntegrity.ensureIdentity(stack);
        return !java.util.Objects.equals(before, stack.get(type));
    }
}
