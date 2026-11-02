package shaxe.client;

import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import shaxe.HeadKind;
import shaxe.Heads;
import shaxe.HeadStatus;
import shaxe.Shaxe;

final class SplitDurability {
    private SplitDurability() {}

    static void register(RegisterItemDecorationsEvent event) {
        event.register(Shaxe.SHAXE.get(), (graphics, font, stack, x, y) -> {
            if (!HeadStatus.showDurability(stack)) return false;
            // Fixed left-to-right pickaxe/axe/shovel sections retain identity even when one head is missing.
            for (HeadKind kind : HeadKind.values()) {
                int left = x + 1 + kind.ordinal() * 5;
                int width = 4;
                var head = Heads.get(stack, kind);
                graphics.fill(left, y + 13, left + width, y + 15, 0xFF151515);
                if (head.isEmpty()) {
                    graphics.fill(left, y + 14, left + width, y + 15, 0xFF606060);
                } else if (head.isBroken()) {
                    graphics.fill(left, y + 14, left + width, y + 15, 0xFFAD2727);
                } else {
                    int filled = HeadStatus.filledPixels(head, width);
                    float fraction = !head.isDamageableItem() ? 1.0f
                            : 1.0f - (float) head.getDamageValue() / head.getMaxDamage();
                    int color = 0xFF000000 | Mth.hsvToRgb(Math.max(0, fraction) / 3, 1, 1);
                    graphics.fill(left, y + 13, left + filled, y + 14, color);
                }
            }
            return false;
        });
    }
}
