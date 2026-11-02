package shaxe.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import shaxe.EnchantManager;
import shaxe.HeadKind;
import shaxe.Heads;
import shaxe.Shaxe;
import shaxe.ShaxeItem;
import shaxe.ShaxeNetwork;
import shaxe.logic.EnchantTransferCost;

/**
 * Modal panel drawn on top of an open container screen, not a screen of its own. Switching screens would run
 * {@code AbstractContainerScreen.removed}, closing the container and dropping the book on the cursor that removal
 * needs; an overlay keeps the real menu, cursor stack and slot sync alive, and the server's normal slot broadcast
 * redraws the rows after every change, so no reply packet exists.
 */
final class EnchantManagerOverlay {
    private static final int COLUMN = 100;
    private static final int ROW = 11;
    private static final int HEAD = 26;
    private static final int WIDTH = COLUMN * 4 + 16;
    private static final int HEIGHT = 140;

    static final KeyMapping KEY = new KeyMapping("key.shaxe.manage_enchants", KeyConflictContext.GUI,
        InputConstants.Type.KEYSYM, InputConstants.KEY_N, new KeyMapping.Category(Shaxe.id("main")));

    private static int containerId = -1;
    private static int slotIndex = -1;
    private static boolean open;
    /** A press the panel swallowed; its release must be swallowed too or the screen reads it as a drop outside. */
    private static boolean captured;
    private static int dragFrom = -1;
    private static Holder<Enchantment> dragging;

    private EnchantManagerOverlay() {}

    static void registerKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(KEY.getCategory());
        event.register(KEY);
    }

    static void install() {
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.addListener(EnchantManagerOverlay::onKey);
        bus.addListener(EnchantManagerOverlay::onPress);
        bus.addListener(EnchantManagerOverlay::onRelease);
        bus.addListener(EnchantManagerOverlay::onRender);
        bus.addListener(EnchantManagerOverlay::onClose);
    }

    private static ItemStack stack(Screen screen) {
        if (!open || !(screen instanceof AbstractContainerScreen<?> container)
            || container.getMenu().containerId != containerId || slotIndex >= container.getMenu().slots.size()) {
            return ItemStack.EMPTY;
        }
        return container.getMenu().getSlot(slotIndex).getItem();
    }

    private static void onKey(ScreenEvent.KeyPressed.Pre event) {
        Screen screen = event.getScreen();
        if (open) {
            if (KEY.matches(event.getKeyEvent()) || event.getKeyCode() == InputConstants.KEY_ESCAPE) {
                reset();
                event.setCanceled(true);
            }
            return;
        }
        if (!KEY.matches(event.getKeyEvent()) || !(screen instanceof AbstractContainerScreen<?> container)
            || screen instanceof CreativeModeInventoryScreen || screen.getFocused() instanceof EditBox) {
            return;
        }
        Slot hovered = ((shaxe.mixin.ContainerScreenAccessor) container).shaxe$getHoveredSlot();
        if (hovered != null && hovered.getItem().getItem() instanceof ShaxeItem) {
            open = true;
            containerId = container.getMenu().containerId;
            slotIndex = hovered.index;
            event.setCanceled(true);
        }
    }

    private static void onClose(ScreenEvent.Closing event) {
        reset();
    }

    private static void reset() {
        open = false;
        dragFrom = -1;
        dragging = null;
    }

    private static int left(Screen screen) {
        return (screen.width - WIDTH) / 2;
    }

    private static int top(Screen screen) {
        return 2;
    }

    private static int columnAt(Screen screen, double x, double y) {
        int px = left(screen), py = top(screen);
        if (y < py + 20 || y > py + HEIGHT - 26 || x < px + 8 || x >= px + 8 + COLUMN * 4) {
            return -1;
        }
        return (int) ((x - px - 8) / COLUMN);
    }

    private static List<Holder<Enchantment>> rows(ItemStack shaxe, int column) {
        List<Holder<Enchantment>> rows = new ArrayList<>(EnchantManager.enchantments(shaxe, column).keySet());
        rows.sort(Comparator.comparing(holder -> holder.unwrapKey().map(key -> key.identifier().toString()).orElse("")));
        return rows;
    }

    private static Holder<Enchantment> chipAt(Screen screen, ItemStack shaxe, int column, double x, double y) {
        if (column < 0 || (column > 0 && Heads.get(shaxe, EnchantManager.headOf(column)).isEmpty())) {
            return null;
        }
        int index = (int) Math.floor((y - top(screen) - 20 - HEAD) / ROW);
        var rows = rows(shaxe, column);
        return index >= 0 && index < rows.size() ? rows.get(index) : null;
    }

    private static void onPress(ScreenEvent.MouseButtonPressed.Pre event) {
        Screen screen = event.getScreen();
        if (!open) {
            return;
        }
        ItemStack shaxe = stack(screen);
        if (shaxe.isEmpty()) {
            reset();
            return;
        }
        double x = event.getMouseX(), y = event.getMouseY();
        int column = columnAt(screen, x, y);
        boolean inside = x >= left(screen) && x <= left(screen) + WIDTH && y >= top(screen) && y <= top(screen) + HEIGHT;
        // Only the panel is modal. Clicks elsewhere fall through so the player can still pick up the book from the
        // inventory underneath; the first version swallowed them and made removal impossible.
        if (inside) {
            captured = true;
            event.setCanceled(true);
        }
        if (column < 0) {
            return;
        }
        Holder<Enchantment> chip = chipAt(screen, shaxe, column, x, y);
        if (chip == null || event.getButton() != 0) {
            return;
        }
        if (((AbstractContainerScreen<?>) screen).getMenu().getCarried().is(Items.BOOK)) {
            // Server re-checks curses; skipping the send here just avoids a pointless packet and message.
            if (!chip.is(net.minecraft.tags.EnchantmentTags.CURSE)) send(ShaxeNetwork.REMOVE, column, column, chip);
        } else {
            dragFrom = column;
            dragging = chip;
        }
    }

    private static void onRelease(ScreenEvent.MouseButtonReleased.Pre event) {
        if (!open) {
            return;
        }
        // Cause of the "book drops when I click an enchant" bug: removal never starts a drag, so the release used to
        // reach AbstractContainerScreen, which treats a release outside the inventory frame as throwing the cursor stack.
        if (captured) {
            captured = false;
            event.setCanceled(true);
        }
        if (dragging != null) {
            event.setCanceled(true);
            int target = columnAt(event.getScreen(), event.getMouseX(), event.getMouseY());
            if (target >= 0 && target != dragFrom) {
                send(ShaxeNetwork.MOVE, dragFrom, target, dragging);
            }
        }
        dragFrom = -1;
        dragging = null;
    }

    private static void send(int op, int from, int to, Holder<Enchantment> enchantment) {
        Identifier id = enchantment.unwrapKey().orElseThrow().identifier();
        ClientPacketDistributor.sendToServer(new ShaxeNetwork.ManageEnchants(containerId, slotIndex, op, from, to, id));
    }

    private static void onRender(ScreenEvent.Render.Foreground event) {
        Screen screen = event.getScreen();
        ItemStack shaxe = stack(screen);
        if (!open) {
            return;
        }
        if (shaxe.isEmpty()) {
            reset();
            return;
        }
        GuiGraphicsExtractor graphics = event.getGuiGraphics();
        Minecraft game = Minecraft.getInstance();
        var font = game.font;
        int mx = event.getMouseX(), my = event.getMouseY();
        int px = left(screen), py = top(screen);
        graphics.nextStratum();
        graphics.fill(px, py, px + WIDTH, py + HEIGHT, 0xF0140C1E);
        graphics.outline(px, py, WIDTH, HEIGHT, 0xFF8B5CF6);
        graphics.text(font, Component.translatable("gui.shaxe.manager.title"), px + 8, py + 6, 0xFFFFFFFF);
        // The tool sits in a socket so the panel reads as "this tool is loaded". It stays in its real inventory slot:
        // a socket that owned the stack would need its own menu, and the cursor must stay free to hold the book.
        graphics.fill(px + WIDTH - 26, py + 2, px + WIDTH - 8, py + 18, 0xFF373737);
        graphics.outline(px + WIDTH - 26, py + 2, 18, 16, 0xFF8B8B8B);
        graphics.item(shaxe, px + WIDTH - 25, py + 2);
        int hoverColumn = columnAt(screen, mx, my);
        Component tip = null;
        for (int column = 0; column <= HeadKind.values().length; column++) {
            int cx = px + 8 + column * COLUMN;
            int cy = py + 20;
            boolean target = dragging != null && column == hoverColumn && column != dragFrom;
            graphics.fill(cx + 1, cy, cx + COLUMN - 1, py + HEIGHT - 26, target ? 0x5584FF84 : 0x33FFFFFF);
            HeadKind kind = EnchantManager.headOf(column);
            ItemStack icon = kind == null ? shaxe : Heads.get(shaxe, kind);
            if (!icon.isEmpty()) {
                graphics.item(icon, cx + 4, cy + 3);
            }
            Component label = kind == null ? Component.translatable("gui.shaxe.manager.shared")
                : icon.isEmpty() ? Component.translatable("gui.shaxe.manager.no_head") : icon.getHoverName();
            graphics.text(font, font.substrByWidth(label, COLUMN - 28).getString(), cx + 24, cy + 7, 0xFFE0E0E0);
            if (kind != null && icon.isEmpty()) {
                continue;
            }
            var rows = rows(shaxe, column);
            if (rows.isEmpty()) {
                graphics.text(font, Component.translatable("gui.shaxe.manager.empty"), cx + 6, cy + HEAD + 3, 0xFF808080);
            }
            for (int i = 0; i < rows.size(); i++) {
                var holder = rows.get(i);
                int ry = cy + HEAD + i * ROW;
                if (ry + ROW > py + HEIGHT - 24) {
                    break;
                }
                boolean lifted = dragging != null && column == dragFrom && holder.equals(dragging);
                boolean hovered = dragging == null && column == hoverColumn && my >= ry && my < ry + ROW;
                graphics.fill(cx + 3, ry, cx + COLUMN - 3, ry + ROW - 1, hovered ? 0x778B5CF6 : 0x44000000);
                int level = EnchantManager.enchantments(shaxe, column).getLevel(holder);
                var name = Enchantment.getFullname(holder, level);
                graphics.text(font, font.substrByWidth(name, COLUMN - 14).getString(), cx + 6, ry + 3,
                    lifted ? 0xFF808080 : 0xFFFFFFFF);
                if (hovered) {
                    boolean book = game.player != null && game.player.containerMenu.getCarried().is(Items.BOOK);
                    tip = book && holder.is(net.minecraft.tags.EnchantmentTags.CURSE)
                        ? Component.translatable("gui.shaxe.manager.not_extractable")
                        : Component.translatable(book ? "gui.shaxe.manager.remove_cost" : "gui.shaxe.manager.move_cost",
                            book ? EnchantTransferCost.REMOVE_LEVELS : EnchantTransferCost.moveLevels(level));
                }
            }
        }
        int fy = py + HEIGHT - 22;
        graphics.text(font, font.substrByWidth(Component.translatable("gui.shaxe.manager.help"), WIDTH - 16).getString(),
            px + 8, fy, 0xFFB0B0B0);
        if (game.player != null) {
            graphics.text(font, Component.translatable("gui.shaxe.manager.levels", game.player.experienceLevel),
                px + 8, fy + 10, 0xFF80FF20);
        }
        if (dragging != null) {
            int level = EnchantManager.enchantments(shaxe, dragFrom).getLevel(dragging);
            graphics.nextStratum();
            graphics.text(font, Enchantment.getFullname(dragging, level), mx + 8, my - 4, 0xFFFFFFFF);
        } else if (tip != null) {
            graphics.setTooltipForNextFrame(font, tip, mx, my);
        }
    }
}
