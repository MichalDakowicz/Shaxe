package shaxe;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.GrindstoneEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

public final class ShaxeEvents {
    private ShaxeEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, ShaxeEvents::beforeBlockBreak);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, ShaxeEvents::beforeAttack);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, ShaxeEvents::beforeUse);
        NeoForge.EVENT_BUS.addListener(ShaxeEvents::miningSpeed);
        NeoForge.EVENT_BUS.addListener(ShaxeEvents::anvil);
        NeoForge.EVENT_BUS.addListener(ShaxeEvents::grindstone);
    }

    private static void beforeUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (stack.getItem() instanceof ShaxeItem) {
            var state = event.getLevel().getBlockState(event.getPos());
            HeadKind kind = state.getBlock() instanceof net.minecraft.world.level.block.CampfireBlock
                ? HeadKind.SHOVEL : Heads.miningHead(stack, state);
            ShaxeEnchantments.select(stack, kind);
        }
    }

    private static void beforeBlockBreak(BreakBlockEvent event) {
        ItemStack stack = event.getPlayer().getMainHandItem();
        if (stack.getItem() instanceof ShaxeItem) {
            // The pre-wear snapshot used for loot must already carry the correct head context.
            ShaxeEnchantments.select(stack, Heads.miningHead(stack, event.getState()));
        }
    }

    private static void beforeAttack(AttackEntityEvent event) {
        ItemStack stack = event.getEntity().getMainHandItem();
        if (stack.getItem() instanceof ShaxeItem) {
            ShaxeEnchantments.select(stack, Heads.combatHead(stack));
        }
    }

    private static void miningSpeed(PlayerEvent.BreakSpeed event) {
        ItemStack stack = event.getEntity().getMainHandItem();
        if (!(stack.getItem() instanceof ShaxeItem)) {
            return;
        }
        HeadKind kind = Heads.miningHead(stack, event.getState());
        float base = stack.getDestroySpeed(event.getState());
        AttributeInstance equipped = event.getEntity().getAttribute(Attributes.MINING_EFFICIENCY);
        if (kind == null || base <= 1.0F || equipped == null) {
            return;
        }
        AttributeInstance desired = new AttributeInstance(Attributes.MINING_EFFICIENCY, ignored -> {});
        desired.replaceFrom(equipped);
        // Equipment effects may still describe the previous mining head until the next entity tick. Recompute
        // only this hand's native efficiency modifiers, retaining armor, potion and other external modifiers.
        event.getEntity().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).listElements()
            .forEach(enchantment -> {
                if (enchantment.value().matchingSlot(EquipmentSlot.MAINHAND)) {
                    for (var effect : enchantment.value().getEffects(net.minecraft.world.item.enchantment.EnchantmentEffectComponents.ATTRIBUTES)) {
                        if (effect.attribute().equals(Attributes.MINING_EFFICIENCY)) {
                            desired.removeModifier(effect.getModifier(1, EquipmentSlot.MAINHAND).id());
                        }
                    }
                }
            });
        stack.getAttributeModifiers().forEach(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.equals(Attributes.MINING_EFFICIENCY)) {
                desired.removeModifier(modifier.id());
            }
        });
        for (HeadKind candidate : HeadKind.values()) {
            ItemStack source = ShaxeEnchantments.effective(stack, candidate);
            if (!source.isEmpty()) {
                source.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
                    if (attribute.equals(Attributes.MINING_EFFICIENCY)) {
                        desired.removeModifier(modifier.id());
                    }
                });
            }
        }
        ShaxeEnchantments.effective(stack, kind).forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.equals(Attributes.MINING_EFFICIENCY)) {
                desired.removeModifier(modifier.id());
                desired.addTransientModifier(modifier);
            }
        });
        double before = base + equipped.getValue();
        double after = base + desired.getValue();
        event.setNewSpeed((float) (event.getNewSpeed() * after / before));
    }

    private static void anvil(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (left.getItem() instanceof ShaxeItem && right.getItem() instanceof ShaxeItem) {
            event.setCanceled(true);
        } else if (left.getItem() instanceof HeadItem && right.getItem() instanceof HeadItem
            && !HeadItem.sameSourceType(left, right)) {
            event.setCanceled(true);
        }
    }

    private static void grindstone(GrindstoneEvent.OnPlaceItem event) {
        ItemStack top = event.getTopItem();
        ItemStack bottom = event.getBottomItem();
        if ((!top.isEmpty() && !bottom.isEmpty() && (top.getItem() instanceof ShaxeItem || bottom.getItem() instanceof ShaxeItem))
            || (top.getItem() instanceof HeadItem && bottom.getItem() instanceof HeadItem && !HeadItem.sameSourceType(top, bottom))) {
            event.setCanceled(true);
        }
    }
}
