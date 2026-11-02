package shaxe.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import shaxe.*;

@Pseudo
@Mixin(targets = "aetherial.enchant.AeQuickstripper", remap = false)
abstract class AetherialQuickstripperMixin {
    @WrapMethod(method = "isEnchantedAxe")
    private static boolean shaxe$axe(LivingEntity user, ItemStack stack, Operation<Boolean> original) {
        if (stack.getItem() instanceof ShaxeItem) {
            ItemStack axe = ShaxeEnchantments.effective(stack, HeadKind.AXE);
            return Heads.intact(axe) && original.call(user, axe);
        }
        return original.call(user, stack);
    }

    @WrapMethod(method = "begin")
    private static void shaxe$heldIdentity(UseOnContext context, BlockState before, BlockState after, Operation<Void> original) {
        var player = context.getPlayer();
        ItemStack held = player == null ? ItemStack.EMPTY : player.getItemInHand(context.getHand());
        if (held.getItem() instanceof ShaxeItem) {
            context = new UseOnContext(context.getLevel(), player, context.getHand(), held,
                new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside()));
        }
        original.call(context, before, after);
    }
}
