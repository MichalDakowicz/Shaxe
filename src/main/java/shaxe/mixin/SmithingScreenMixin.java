package shaxe.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.ItemCombinerScreen;
import net.minecraft.client.gui.screens.inventory.SmithingScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.SmithingMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import shaxe.HeadKind;
import shaxe.ShaxeSmithing;

@Mixin(SmithingScreen.class)
abstract class SmithingScreenMixin extends ItemCombinerScreen<SmithingMenu> {
    @Unique private Button shaxe$hammer;

    private SmithingScreenMixin(SmithingMenu menu, Inventory inventory, Component title, Identifier texture) {
        super(menu, inventory, title, texture);
    }

    @Unique private ShaxeSmithing shaxe$menu() { return (ShaxeSmithing) this.menu; }
    @Unique private boolean shaxe$mode() { return this.shaxe$menu().shaxe$isUpgrading(); }

    @Inject(method = "subInit", at = @At("TAIL"))
    private void shaxe$addHammer(CallbackInfo ci) {
        this.shaxe$hammer = this.addRenderableWidget(Button.builder(Component.empty(), button -> {
            if (this.minecraft.gameMode != null) {
                this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, ShaxeSmithing.HAMMER_BUTTON);
            }
        }).bounds(this.leftPos + 145, this.topPos + 40, 22, 20)
            .tooltip(Tooltip.create(Component.translatable("container.shaxe.hammer"))).build());
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void shaxe$positionSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        boolean upgrading = this.shaxe$mode();
        shaxe$position(0, upgrading ? 118 : 8, upgrading ? 18 : 48);
        shaxe$position(1, upgrading ? 8 : 26, upgrading ? 42 : 48);
        shaxe$position(2, upgrading ? 118 : 44, upgrading ? 42 : 48);
        shaxe$position(3, upgrading ? -1000 : 98, 48);
        if (this.shaxe$hammer != null) {
            this.shaxe$hammer.visible = upgrading;
            this.shaxe$hammer.active = upgrading && this.shaxe$menu().shaxe$canUpgrade();
        }
    }

    @Unique
    private void shaxe$position(int index, int x, int y) {
        ((SlotAccessor) this.menu.getSlot(index)).shaxe$setX(x);
        ((SlotAccessor) this.menu.getSlot(index)).shaxe$setY(y);
    }

    @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
    private void shaxe$background(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!this.shaxe$mode()) return;
        ci.cancel();
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("textures/gui/container/smithing.png"),
            x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
        graphics.fill(x + 4, y + 4, x + 172, y + 71, 0xFFC6C6C6);
        shaxe$slot(graphics, x + 8, y + 42);
        for (int i = 0; i < 3; i++) {
            if (i == this.shaxe$menu().shaxe$selectedHead()) {
                graphics.fill(x + 42 + i * 22, y + 40, x + 62 + i * 22, y + 60, 0xFFFFD76A);
            }
            shaxe$slot(graphics, x + 44 + i * 22, y + 42);
        }
        shaxe$slot(graphics, x + 118, y + 42);
        if (this.shaxe$menu().shaxe$showsTemplate()) shaxe$slot(graphics, x + 118, y + 18);
        graphics.text(this.font, Component.literal("→"), x + 29, y + 46, 0xFF404040, false);
        graphics.text(this.font, Component.literal("+"), x + 107, y + 46, 0xFF404040, false);
    }

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void shaxe$hammerIcon(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!this.shaxe$mode()) return;
        int x = this.leftPos + 149;
        int y = this.topPos + 43;
        // A small vanilla-style iron hammer makes the operation visible without using a font glyph
        // whose shape and availability vary between resource packs.
        int iron = this.shaxe$hammer.active ? 0xFFE2E6E7 : 0xFF929292;
        graphics.fill(x + 5, y + 4, x + 8, y + 13, 0xFF674728);
        graphics.fill(x + 1, y + 1, x + 13, y + 6, 0xFF343434);
        graphics.fill(x + 2, y + 2, x + 12, y + 5, iron);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (this.shaxe$mode()) {
            graphics.text(this.font, Component.translatable("container.shaxe.upgrades"), 8, 6, 0xFF404040, false);
            graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
        } else {
            super.extractLabels(graphics, mouseX, mouseY);
        }
    }

    @Unique
    private static void shaxe$slot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFFFFFFFF);
        graphics.fill(x - 1, y - 1, x + 16, y + 16, 0xFF373737);
        graphics.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
    }

    @Inject(method = "extractOnboardingTooltips", at = @At("HEAD"), cancellable = true)
    private void shaxe$tooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (!this.shaxe$mode()) return;
        ci.cancel();
        if (this.hoveredSlot == null) return;
        int index = this.hoveredSlot.index;
        if (index >= ShaxeSmithing.HEAD_START && index < ShaxeSmithing.HEAD_END && !this.hoveredSlot.hasItem()) {
            graphics.setTooltipForNextFrame(this.font, Component.translatable("head.shaxe."
                + HeadKind.values()[index - ShaxeSmithing.HEAD_START].getSerializedName()), mouseX, mouseY);
        } else if (!this.hoveredSlot.hasItem() && (index == 0 || index == 2)) {
            graphics.setTooltipForNextFrame(this.font, Component.translatable(index == 0
                ? "container.shaxe.template" : "container.shaxe.material"), mouseX, mouseY);
        }
    }
}
