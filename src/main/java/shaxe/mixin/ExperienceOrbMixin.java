package shaxe.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import org.spongepowered.asm.mixin.Mixin;
import shaxe.ShaxeEnchantments;

@Mixin(ExperienceOrb.class)
abstract class ExperienceOrbMixin {
    @WrapMethod(method = "repairPlayerItems")
    private int shaxe$repairHeads(ServerPlayer player, int amount, Operation<Integer> original) {
        // Pickup events cannot safely change one unit of a merged orb's shared value. Wrapping repair retains
        // cancellation, native count consumption and armor repair without a second pickup event or lost XP.
        return original.call(player, ShaxeEnchantments.repairFromXp(player, amount));
    }
}
