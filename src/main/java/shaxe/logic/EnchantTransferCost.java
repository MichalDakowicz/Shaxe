package shaxe.logic;

/**
 * Experience prices for the enchant manager. Game-free so the numbers can be tuned and tested instantly.
 *
 * <p>The brief asked for "small" costs. Charging the full enchant level would make a Sharpness V shuffle cost five
 * levels, more than re-enchanting from scratch, so the price grows at half speed instead: rearranging is a
 * convenience, never a cheaper or dearer way to enchant.
 */
public final class EnchantTransferCost {
    /** Removing is deliberately flat: the player already pays with a book, so the xp is only a nuisance fee. */
    public static final int REMOVE_LEVELS = 1;

    private EnchantTransferCost() {}

    /** Levels 1-2 cost 1, 3-4 cost 2, 5-6 cost 3 ... capped so an over-cap Aetherial level stays affordable. */
    public static int moveLevels(int enchantLevel) {
        return Math.min(5, Math.max(1, (Math.max(1, enchantLevel) + 1) / 2));
    }
}
