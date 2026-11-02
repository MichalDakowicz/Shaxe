package shaxe;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.ItemAbility;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class ShaxeItem extends Item {
    public ShaxeItem(Properties properties) {
        super(properties);
    }

    @Override public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level,
        net.minecraft.world.entity.Entity owner, net.minecraft.world.entity.EquipmentSlot slot) {
        SharedIntegrity.normalize(stack);
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) {
        return AetherialUse.canHold(user, stack) ? 72000 : super.getUseDuration(stack, user);
    }

    @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        AetherialUse.tick(level, user, stack, remaining);
    }

    @Override public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        AetherialUse.end(user);
        return super.releaseUsing(stack, level, user, remaining);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
            net.minecraft.world.item.component.TooltipDisplay display,
            java.util.function.Consumer<net.minecraft.network.chat.Component> output,
            net.minecraft.world.item.TooltipFlag flag) {
        if (display.shows(Shaxe.HEADS.get())) HeadStatus.append(stack, output);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return false;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        HeadKind kind = Heads.miningHead(stack, state);
        ShaxeEnchantments.select(stack, kind);
        return kind == null ? 1.0F : ShaxeEnchantments.effective(stack, kind).getDestroySpeed(state);
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        HeadKind kind = Heads.miningHead(stack, state);
        return kind != null && Heads.get(stack, kind).isCorrectToolForDrops(state);
    }

    @Override
    public boolean canDestroyBlock(ItemStack stack, BlockState state, Level level, BlockPos pos, LivingEntity user) {
        HeadKind kind = Heads.miningHead(stack, state);
        if (kind == null) {
            return super.canDestroyBlock(stack, state, level, pos, user);
        }
        ItemStack head = Heads.get(stack, kind);
        return head.getItem().canDestroyBlock(head, state, level, pos, user);
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner) {
        HeadKind kind = Heads.miningHead(stack, state);
        if (kind == null) {
            return false;
        }
        ItemStack before = Heads.get(stack, kind);
        ItemStack head = ShaxeEnchantments.effective(stack, kind);
        boolean result = head.getItem().mineBlock(head, level, state, pos, owner);
        if (!level.isClientSide()) {
            ShaxeEnchantments.storeAfterUse(stack, kind, before, head);
        }
        return result;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        HeadKind kind = Heads.combatHead(stack);
        if (kind != null) {
            ItemStack before = Heads.get(stack, kind);
            ItemStack head = ShaxeEnchantments.effective(stack, kind);
            head.getItem().hurtEnemy(head, target, attacker);
            ShaxeEnchantments.storeAfterUse(stack, kind, before, head);
        }
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        HeadKind kind = Heads.combatHead(stack);
        if (kind != null) {
            ItemStack before = Heads.get(stack, kind);
            ItemStack head = ShaxeEnchantments.effective(stack, kind);
            head.postHurtEnemy(target, attacker);
            ShaxeEnchantments.storeAfterUse(stack, kind, before, head);
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        for (HeadKind kind : new HeadKind[] {HeadKind.AXE, HeadKind.SHOVEL}) {
            ItemStack before = Heads.get(context.getItemInHand(), kind);
            ItemStack head = ShaxeEnchantments.effective(context.getItemInHand(), kind);
            if (!Heads.intact(head)) {
                continue;
            }
            UseOnContext delegated = new UseOnContext(context.getLevel(), context.getPlayer(), context.getHand(), head,
                new BlockHitResult(context.getClickLocation(), context.getClickedFace(), context.getClickedPos(), context.isInside()));
            InteractionResult result = head.getItem().useOn(delegated);
            if (!context.getLevel().isClientSide()) {
                ShaxeEnchantments.storeAfterUse(context.getItemInHand(), kind, before, head);
            }
            if (result != InteractionResult.PASS) {
                return result;
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean canPerformAction(ItemInstance stack, ItemAbility ability) {
        if (stack instanceof ItemStack shaxe) {
            for (HeadKind kind : HeadKind.values()) {
                ItemStack head = Heads.get(shaxe, kind);
                if (Heads.intact(head) && head.getItem().canPerformAction(head, ability)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public ItemEnchantments getAllEnchantments(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup) {
        ItemStack source = ShaxeEnchantments.active(stack);
        return source.isEmpty() ? stack.getTagEnchantments() : source.getAllEnchantments(lookup);
    }

    @Override
    public int getEnchantmentLevel(ItemInstance stack, Holder<Enchantment> enchantment) {
        if (stack instanceof ItemStack shaxe) {
            ItemStack source = ShaxeEnchantments.active(shaxe);
            return source.isEmpty() ? shaxe.getTagEnchantments().getLevel(enchantment) : source.getEnchantmentLevel(enchantment);
        }
        return stack.getTagEnchantments().getLevel(enchantment);
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        for (HeadKind kind : HeadKind.values()) {
            ItemStack source = Heads.get(stack, kind);
            if (!source.isEmpty() && source.supportsEnchantment(enchantment)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        for (HeadKind kind : HeadKind.values()) {
            ItemStack source = Heads.get(stack, kind);
            if (!source.isEmpty() && source.isPrimaryItemFor(enchantment)) {
                return true;
            }
        }
        return false;
    }
}
