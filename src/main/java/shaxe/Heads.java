package shaxe;

import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public final class Heads {
    private Heads() {}

    /** Returns a detached copy: mutable stacks must never escape a data component. */
    public static ItemStack get(ItemStack shaxe, HeadKind kind) {
        NonNullList<ItemStack> heads = NonNullList.withSize(HeadKind.values().length, ItemStack.EMPTY);
        shaxe.getOrDefault(Shaxe.HEADS.get(), ItemContainerContents.EMPTY).copyInto(heads);
        return heads.get(kind.ordinal());
    }

    public static void set(ItemStack shaxe, HeadKind kind, ItemStack head) {
        if (!(shaxe.getItem() instanceof ShaxeItem)) {
            throw new IllegalArgumentException("Heads can only be installed in a shaxe");
        }
        if (!head.isEmpty() && !kind.accepts(head)) {
            throw new IllegalArgumentException("Tool does not match " + kind);
        }
        SharedIntegrity.normalize(shaxe);
        NonNullList<ItemStack> heads = NonNullList.withSize(HeadKind.values().length, ItemStack.EMPTY);
        shaxe.getOrDefault(Shaxe.HEADS.get(), ItemContainerContents.EMPTY).copyInto(heads);
        SharedIntegrity.adopt(shaxe, head);
        ItemStack stored = HeadWear.install(head);
        SharedIntegrity.strip(stored);
        heads.set(kind.ordinal(), stored);
        shaxe.set(Shaxe.HEADS.get(), ItemContainerContents.fromItems(heads));
        refreshCombat(shaxe);
    }

    public static ItemStack create(ItemStack pickaxe, ItemStack axe, ItemStack shovel) {
        ItemStack result = new ItemStack(Shaxe.SHAXE.get());
        set(result, HeadKind.PICKAXE, pickaxe);
        set(result, HeadKind.AXE, axe);
        set(result, HeadKind.SHOVEL, shovel);
        return result;
    }

    public static boolean intact(ItemStack head) {
        return !head.isEmpty() && !head.isBroken();
    }

    public static @Nullable HeadKind miningHead(ItemStack shaxe, BlockState state) {
        HeadKind best = null;
        float bestSpeed = -1.0F;
        boolean bestDrops = false;
        for (HeadKind kind : HeadKind.values()) {
            ItemStack head = get(shaxe, kind);
            if (!intact(head)) {
                continue;
            }
            boolean drops = head.isCorrectToolForDrops(state);
            float speed = head.getDestroySpeed(state);
            // Correct harvest level wins before speed, so a fast gold pick never suppresses a capable head.
            if (best == null || (drops && !bestDrops) || (drops == bestDrops && speed > bestSpeed)) {
                best = kind;
                bestSpeed = speed;
                bestDrops = drops;
            }
        }
        return best;
    }

    public static @Nullable HeadKind combatHead(ItemStack shaxe) {
        for (HeadKind kind : List.of(HeadKind.AXE, HeadKind.PICKAXE, HeadKind.SHOVEL)) {
            if (intact(get(shaxe, kind))) {
                return kind;
            }
        }
        return null;
    }

    public static void refreshCombat(ItemStack shaxe) {
        HeadKind kind = combatHead(shaxe);
        ItemStack head = kind == null ? ItemStack.EMPTY : get(shaxe, kind);
        shaxe.set(DataComponents.ATTRIBUTE_MODIFIERS,
            head.isEmpty() ? ItemAttributeModifiers.EMPTY : head.getAttributeModifiers());
        Weapon weapon = head.get(DataComponents.WEAPON);
        // Native ItemStack.postHurtEnemy damages WEAPON after our callback; zero prevents a second charge.
        shaxe.set(DataComponents.WEAPON, new Weapon(0, weapon == null ? 0.0F : weapon.disableBlockingForSeconds()));
        int enchantability = 0;
        for (HeadKind headKind : HeadKind.values()) {
            var enchantable = get(shaxe, headKind).get(DataComponents.ENCHANTABLE);
            if (enchantable != null) {
                enchantability = Math.max(enchantability, enchantable.value());
            }
        }
        if (enchantability > 0) {
            shaxe.set(DataComponents.ENCHANTABLE, new net.minecraft.world.item.enchantment.Enchantable(enchantability));
        } else {
            shaxe.remove(DataComponents.ENCHANTABLE);
        }
    }

    static void storeAfterUse(ItemStack shaxe, HeadKind kind, ItemStack before, ItemStack after) {
        if (after.isEmpty()) {
            // Preserve the exhausted head for repair/replacement; native hurtAndBreak consumed only its copy.
            after = before.copyWithCount(1);
            if (after.isDamageableItem()) {
                after.setDamageValue(after.getMaxDamage());
            }
        }
        set(shaxe, kind, after);
    }
}
