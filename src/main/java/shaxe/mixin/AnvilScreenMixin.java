package shaxe.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundRenameItemPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import shaxe.ShaxeAnvil;
import shaxe.client.AnvilInspection;

@Mixin(AnvilScreen.class)
abstract class AnvilScreenMixin extends ItemCombinerScreen<AnvilMenu> {
    @Shadow private EditBox name;
    @Unique private Button shaxe$combine;
    @Unique private Button shaxe$install;
    @Unique private Button shaxe$hammer;
    @Unique private int shaxe$lastTarget = -1;
    @Unique private int shaxe$scroll;

    private AnvilScreenMixin(AnvilMenu menu, Inventory inventory, Component title, Identifier texture) {
        super(menu, inventory, title, texture);
    }

    @Unique private ShaxeAnvil shaxe$menu() { return (ShaxeAnvil) this.menu; }
    @Unique private boolean shaxe$mode() { return this.shaxe$menu().shaxe$isAnvil(); }
    @Unique private void shaxe$send(int button) {
        if (this.minecraft.gameMode != null) this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, button);
    }

    @Inject(method = "subInit", at = @At("TAIL"))
    private void shaxe$buttons(CallbackInfo ci) {
        this.shaxe$createButtons();
    }

    /**
     * Also called from the render path: with other anvil-screen mods installed (Easy Anvils, RP Renames) the
     * screen can be rendered without our subInit tail having run, and an unguarded read of the hammer button
     * crashed the game as soon as a Shaxe entered the anvil. Building them lazily instead of null-checking
     * everywhere keeps the custom layout usable rather than silently button-less.
     */
    @Unique private void shaxe$createButtons() {
        this.shaxe$combine = this.addRenderableWidget(Button.builder(Component.translatable("container.shaxe.combine"),
            button -> this.shaxe$send(ShaxeAnvil.COMBINE)).bounds(0, 0, 94, 20).build());
        this.shaxe$install = this.addRenderableWidget(Button.builder(Component.translatable("container.shaxe.install"),
            button -> this.shaxe$send(ShaxeAnvil.INSTALL)).bounds(0, 0, 94, 20)
            .tooltip(Tooltip.create(Component.translatable("container.shaxe.install_hint"))).build());
        this.shaxe$hammer = this.addRenderableWidget(Button.builder(Component.literal(""),
            button -> this.shaxe$send(ShaxeAnvil.HAMMER)).bounds(0, 0, 22, 20)
            .tooltip(Tooltip.create(Component.translatable("container.shaxe.apply"))).build());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        boolean custom = this.shaxe$mode();
        ((ContainerScreenAccessor) this).shaxe$setImageWidth(custom ? Math.min(420, this.width - 8) : 176);
        ((ContainerScreenAccessor) this).shaxe$setImageHeight(custom ? 230 : 166);
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        this.inventoryLabelY = custom ? 130 : 72;
        this.inventoryLabelX = custom ? 20 : 8;
        shaxe$position(0, custom ? 8 : 27, custom ? 60 : 47);
        shaxe$position(1, custom ? 154 : 76, custom ? 60 : 47);
        shaxe$position(2, custom ? -1000 : 134, 47);
        for (int i = 0; i < 36; i++) {
            shaxe$position(3 + i, (custom ? 20 : 8) + i % 9 * 18,
                (custom ? 142 : 84) + (i < 27 ? i / 9 * 18 : 58));
        }
        this.name.setX(this.leftPos + (custom ? 9 : 62));
        this.name.setY(this.topPos + (custom ? 25 : 24));
        this.name.setWidth(custom ? 195 : 103);
        if (custom && this.shaxe$lastTarget != this.shaxe$menu().shaxe$target()) {
            this.shaxe$lastTarget = this.shaxe$menu().shaxe$target();
            this.shaxe$scroll = 0;
            this.shaxe$setName();
        } else if (!custom) this.shaxe$lastTarget = -1;
        if (custom && this.shaxe$hammer == null) this.shaxe$createButtons();
        if (this.shaxe$hammer != null) {
            this.shaxe$combine.visible = this.shaxe$install.visible = this.shaxe$hammer.visible = custom;
            this.shaxe$combine.setPosition(this.leftPos + 8, this.topPos + 92);
            this.shaxe$install.setPosition(this.leftPos + 110, this.topPos + 92);
            this.shaxe$hammer.setPosition(this.leftPos + 181, this.topPos + 58);
            this.shaxe$combine.active = custom && this.shaxe$menu().shaxe$isInstalling();
            this.shaxe$install.active = custom && this.shaxe$menu().shaxe$target() > 0 && !this.shaxe$menu().shaxe$isInstalling();
            this.shaxe$hammer.active = custom && this.menu.getSlot(2).hasItem() && this.menu.getSlot(2).mayPickup(this.minecraft.player);
        }
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        if (custom) {
            int x = this.leftPos + 185;
            int y = this.topPos + 61;
            graphics.fill(x + 5, y + 4, x + 8, y + 13, 0xFF674728);
            graphics.fill(x + 1, y + 1, x + 13, y + 6, 0xFF343434);
            graphics.fill(x + 2, y + 2, x + 12, y + 5, this.shaxe$hammer.active ? 0xFFE2E6E7 : 0xFF929292);
            this.shaxe$inspection(graphics, mouseX, mouseY);
            if (this.hoveredSlot != null && this.hoveredSlot.index == 1 && !this.hoveredSlot.hasItem()) {
                graphics.setTooltipForNextFrame(this.font, Component.translatable("container.shaxe.donor"), mouseX, mouseY);
            }
        }
    }

    @Unique private void shaxe$setName() {
        ItemStack target = this.shaxe$menu().shaxe$targetStack();
        this.name.setValue(target.isEmpty() ? "" : target.getHoverName().getString());
        this.name.setEditable(!target.isEmpty());
    }

    @Inject(method = "slotChanged", at = @At("TAIL"))
    private void shaxe$targetName(AbstractContainerMenu menu, int slot, ItemStack stack, CallbackInfo ci) {
        if (slot == 0 && this.shaxe$mode()) this.shaxe$setName();
    }

    @Inject(method = "onNameChanged", at = @At("HEAD"), cancellable = true)
    private void shaxe$renameTarget(String text, CallbackInfo ci) {
        if (!this.shaxe$mode()) return;
        ci.cancel();
        ItemStack target = this.shaxe$menu().shaxe$targetStack();
        if (target.isEmpty()) return;
        String value = !target.has(DataComponents.CUSTOM_NAME) && text.equals(target.getHoverName().getString()) ? "" : text;
        if (this.menu.setItemName(value)) this.minecraft.player.connection.send(new ServerboundRenameItemPacket(value));
    }

    @Unique private void shaxe$position(int index, int x, int y) {
        ((SlotAccessor) this.menu.getSlot(index)).shaxe$setX(x);
        ((SlotAccessor) this.menu.getSlot(index)).shaxe$setY(y);
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void shaxe$background(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!this.shaxe$mode()) return;
        ci.cancel();
        int x = this.leftPos, y = this.topPos;
        graphics.fill(x, y, x + this.imageWidth, y + 230, 0xFF373737);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 228, 0xFFC6C6C6);
        graphics.fill(x + 222, y + 6, x + this.imageWidth - 6, y + 222, 0xFF252525);
        graphics.fill(x + 7, y + 21, x + 207, y + 38, 0xFF373737);
        shaxe$slot(graphics, x + 8, y + 60);
        shaxe$slot(graphics, x + 154, y + 60);
        for (int i = 0; i < 4; i++) {
            if (i == this.shaxe$menu().shaxe$target()) graphics.fill(x + 42 + i * 22, y + 58, x + 62 + i * 22, y + 78, 0xFFFFD76A);
            shaxe$slot(graphics, x + 44 + i * 22, y + 60);
        }
        for (int i = 0; i < 36; i++) shaxe$slot(graphics, x + 20 + i % 9 * 18, y + 142 + (i < 27 ? i / 9 * 18 : 58));
    }

    @Inject(method = "extractLabels", at = @At("HEAD"), cancellable = true)
    private void shaxe$labels(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (!this.shaxe$mode()) return;
        ci.cancel();
        graphics.text(this.font, Component.translatable("container.shaxe.anvil"), 8, 6, 0xFF404040, false);
        graphics.text(this.font, Component.translatable(this.shaxe$menu().shaxe$target() == 0 ? "container.shaxe.whole" :
            "head.shaxe." + shaxe.HeadKind.values()[this.shaxe$menu().shaxe$target() - 1].getSerializedName()), 44, 46, 0xFF404040, false);
        graphics.text(this.font, this.playerInventoryTitle, 20, 130, 0xFF404040, false);
        int cost = this.menu.getCost();
        if (cost > 0) graphics.text(this.font, Component.translatable(cost >= 40 && !this.minecraft.player.hasInfiniteMaterials()
            ? "container.repair.expensive" : "container.repair.cost", cost), 8, 117,
            this.menu.getSlot(2).mayPickup(this.minecraft.player) ? 0xFF408010 : 0xFFAA2020, false);
    }

    @Unique private void shaxe$inspection(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        var rows = AnvilInspection.rows(this.menu.getSlot(0).getItem(), this.shaxe$menu().shaxe$target(), this.menu.getSlot(2).getItem());
        this.shaxe$scroll = Math.max(0, Math.min(this.shaxe$scroll, Math.max(0, rows.size() - 18)));
        int x = this.leftPos + 228, y = this.topPos + 10;
        for (int i = 0; i < 18 && i + this.shaxe$scroll < rows.size(); i++) {
            Component row = rows.get(i + this.shaxe$scroll);
            int available = Math.max(60, this.imageWidth - 240);
            var text = this.font.split(row, available).getFirst();
            graphics.text(this.font, text, x, y + i * 11, 0xFFFFFFFF, false);
            if (mouseX >= x && mouseX < x + available && mouseY >= y + i * 11 && mouseY < y + i * 11 + 10) {
                Component detail = AnvilInspection.tooltip(this.menu.getSlot(0).getItem(), this.menu.getSlot(2).getItem(), row);
                graphics.setTooltipForNextFrame(this.font, this.font.split(detail, 240), mouseX, mouseY);
            }
        }
        if (this.menu.getSlot(2).hasItem() && this.menu.getSlot(1).hasItem()) {
            int count = this.menu.repairItemCountCost > 0 ? this.menu.repairItemCountCost : this.menu.getSlot(1).getItem().getCount();
            Component consumed = Component.translatable("container.shaxe.consumes", count, this.menu.getSlot(1).getItem().getHoverName());
            graphics.text(this.font, this.font.split(consumed, 198).getFirst(), this.leftPos + 8, this.topPos + 82, 0xFF404040, false);
        }
        if (rows.size() > 18) graphics.text(this.font, this.font.split(Component.translatable("container.shaxe.scroll"),
            Math.max(60, this.imageWidth - 240)).getFirst(), x, this.topPos + 210, 0xFFAAAAAA, false);
    }

    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (this.shaxe$mode() && x >= this.leftPos + 222 && x < this.leftPos + this.imageWidth - 6 && y >= this.topPos + 6 && y < this.topPos + 222) {
            this.shaxe$scroll -= (int) Math.signum(scrollY) * 3;
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Unique private static void shaxe$slot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFFFFFFFF);
        graphics.fill(x - 1, y - 1, x + 16, y + 16, 0xFF373737);
        graphics.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
    }
}
