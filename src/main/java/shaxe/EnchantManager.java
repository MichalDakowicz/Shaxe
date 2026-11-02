package shaxe;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

/**
 * Moves enchantments between a shaxe's shared pool and its three heads. Column 0 is the shared pool (the shaxe's own
 * enchantments, merged into whichever head is active); columns 1..3 are the heads in {@link HeadKind} order.
 *
 * <p>Everything here edits stacks only; xp and the book are the caller's business so tests can drive it directly.
 */
public final class EnchantManager {
    public static final int SHARED = 0;

    private EnchantManager() {}

    public enum Result { OK, BAD_COLUMN, MISSING_HEAD, NOT_PRESENT, UNSUPPORTED, CONFLICT, SAME_COLUMN }

    public static @Nullable HeadKind headOf(int column) {
        return column >= 1 && column <= HeadKind.values().length ? HeadKind.values()[column - 1] : null;
    }

    public static ItemEnchantments enchantments(ItemStack shaxe, int column) {
        if (column == SHARED) {
            return shaxe.getTagEnchantments();
        }
        HeadKind kind = headOf(column);
        return kind == null ? ItemEnchantments.EMPTY : Heads.get(shaxe, kind).getTagEnchantments();
    }

    public static Result move(ItemStack shaxe, int from, int to, Holder<Enchantment> enchantment) {
        if (from == to) {
            return Result.SAME_COLUMN;
        }
        Result check = check(shaxe, from, to);
        if (check != Result.OK) {
            return check;
        }
        int level = enchantments(shaxe, from).getLevel(enchantment);
        if (level <= 0) {
            return Result.NOT_PRESENT;
        }
        ItemEnchantments target = enchantments(shaxe, to);
        if (to == SHARED) {
            // A shared enchantment no head accepts would sit on the tool doing nothing: refuse it up front.
            boolean anyHead = false;
            for (HeadKind kind : HeadKind.values()) {
                ItemStack head = Heads.get(shaxe, kind);
                anyHead |= !head.isEmpty() && head.supportsEnchantment(enchantment);
            }
            if (!anyHead) {
                return Result.UNSUPPORTED;
            }
        } else if (!Heads.get(shaxe, headOf(to)).supportsEnchantment(enchantment)) {
            return Result.UNSUPPORTED;
        }
        for (var other : target.keySet()) {
            if (!other.equals(enchantment) && !Enchantment.areCompatible(other, enchantment)) {
                return Result.CONFLICT;
            }
        }
        // Landing on an existing copy keeps the higher level rather than silently downgrading it.
        int merged = Math.max(level, target.getLevel(enchantment));
        edit(shaxe, from, mutable -> mutable.removeIf(held -> held.equals(enchantment)));
        edit(shaxe, to, mutable -> mutable.set(enchantment, merged));
        Heads.refreshCombat(shaxe);
        return Result.OK;
    }

    /** Removes without placing anywhere; the caller turns it into a book. */
    public static Result remove(ItemStack shaxe, int column, Holder<Enchantment> enchantment) {
        Result check = check(shaxe, column, column);
        if (check != Result.OK) {
            return check;
        }
        if (enchantments(shaxe, column).getLevel(enchantment) <= 0) {
            return Result.NOT_PRESENT;
        }
        edit(shaxe, column, mutable -> mutable.removeIf(held -> held.equals(enchantment)));
        Heads.refreshCombat(shaxe);
        return Result.OK;
    }

    /** The enchanted book that a removal hands back, so the enchant is relocated rather than destroyed. */
    public static ItemStack bookOf(Holder<Enchantment> enchantment, int level) {
        ItemStack book = new ItemStack(Items.ENCHANTED_BOOK);
        ItemEnchantments.Mutable stored = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        stored.set(enchantment, level);
        book.set(DataComponents.STORED_ENCHANTMENTS, stored.toImmutable());
        return book;
    }

    private static Result check(ItemStack shaxe, int from, int to) {
        if (!(shaxe.getItem() instanceof ShaxeItem)) {
            return Result.BAD_COLUMN;
        }
        for (int column : new int[]{from, to}) {
            if (column < 0 || column > HeadKind.values().length) {
                return Result.BAD_COLUMN;
            }
            HeadKind kind = headOf(column);
            if (kind != null && Heads.get(shaxe, kind).isEmpty()) {
                return Result.MISSING_HEAD;
            }
        }
        return Result.OK;
    }

    private static void edit(ItemStack shaxe, int column, java.util.function.Consumer<ItemEnchantments.Mutable> change) {
        if (column == SHARED) {
            EnchantmentHelper.updateEnchantments(shaxe, change);
            return;
        }
        HeadKind kind = headOf(column);
        ItemStack head = Heads.get(shaxe, kind);
        EnchantmentHelper.updateEnchantments(head, change);
        Heads.set(shaxe, kind, head);
    }
}
