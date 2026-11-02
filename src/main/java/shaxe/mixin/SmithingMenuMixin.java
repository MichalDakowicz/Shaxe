package shaxe.mixin;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import shaxe.*;

@Mixin(SmithingMenu.class)
abstract class SmithingMenuMixin extends ItemCombinerMenu implements ShaxeSmithing {
    @Unique private DataSlot shaxe$selected;

    private SmithingMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access,
        ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inventory, access, slots);
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;Lnet/minecraft/world/level/Level;)V", at = @At("RETURN"))
    private void shaxe$initialize(CallbackInfo ci) {
        this.shaxe$selected = this.addDataSlot(DataSlot.standalone());
        // These are read-only projections, never stored copies. Selecting a head cannot extract it.
        SimpleContainer heads = new SimpleContainer(3) {
            @Override
            public ItemStack getItem(int index) {
                ItemStack source = Heads.get(SmithingMenuMixin.this.inputSlots.getItem(1), HeadKind.values()[index]);
                return source.isEmpty() ? ItemStack.EMPTY : HeadItem.create(HeadKind.values()[index], source);
            }
        };
        for (int i = 0; i < 3; i++) {
            this.addSlot(new Slot(heads, i, 44 + i * 22, 42) {
                @Override public boolean isActive() { return SmithingMenuMixin.this.shaxe$isUpgrading(); }
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) { return false; }
            });
        }
        for (int index : new int[] {0, 2}) {
            Slot original = this.slots.get(index);
            Slot replacement = new Slot(this.inputSlots, index, original.x, original.y) {
                @Override
                public boolean isActive() {
                    return index != 0 || !SmithingMenuMixin.this.shaxe$isUpgrading()
                        || SmithingMenuMixin.this.shaxe$showsTemplate();
                }

                @Override
                public boolean mayPlace(ItemStack stack) {
                    if (!SmithingMenuMixin.this.shaxe$isUpgrading()) return original.mayPlace(stack);
                    return index == 0 ? SmithingMenuMixin.this.shaxe$diamondSelected()
                        && stack.is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE) : ToolMaterials.material(stack) != null;
                }
            };
            replacement.index = index;
            this.slots.set(index, replacement);
        }
    }

    @Override
    public boolean shaxe$isUpgrading() {
        // A legacy head template retains the original installation path for existing saved heads.
        return this.inputSlots.getItem(1).is(Shaxe.SHAXE.get())
            && (this.inputSlots.getItem(0).isEmpty() || this.inputSlots.getItem(0).is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
    }

    @Override public int shaxe$selectedHead() { return this.shaxe$selected == null ? 0 : this.shaxe$selected.get(); }

    @Unique
    private boolean shaxe$diamondSelected() {
        HeadKind kind = HeadKind.values()[this.shaxe$selectedHead()];
        return ToolMaterials.source(Heads.get(this.inputSlots.getItem(1), kind), kind) == ToolMaterials.DIAMOND;
    }

    @Override
    public boolean shaxe$showsTemplate() {
        // An inserted template remains reachable when another head is selected.
        return this.shaxe$diamondSelected() || !this.inputSlots.getItem(0).isEmpty();
    }

    @Unique
    private ItemStack shaxe$upgradeResult() {
        return ShaxeUpgrades.upgrade(this.inputSlots.getItem(1), HeadKind.values()[this.shaxe$selectedHead()],
            this.inputSlots.getItem(2), this.inputSlots.getItem(0));
    }

    @Override public boolean shaxe$canUpgrade() { return this.shaxe$isUpgrading() && !this.shaxe$upgradeResult().isEmpty(); }

    @Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
    private void shaxe$hideVanillaResult(CallbackInfo ci) {
        if (this.shaxe$isUpgrading()) {
            this.resultSlots.setRecipeUsed(null);
            this.resultSlots.setItem(0, ItemStack.EMPTY);
            ci.cancel();
        }
    }

    @Inject(method = "hasRecipeError", at = @At("HEAD"), cancellable = true)
    private void shaxe$noVanillaError(CallbackInfoReturnable<Boolean> cir) {
        if (this.shaxe$isUpgrading()) cir.setReturnValue(false);
    }

    @Override
    public void clicked(int slot, int button, ContainerInput type, Player player) {
        if (slot >= HEAD_START && slot < HEAD_END) {
            if (this.shaxe$isUpgrading() && type == ContainerInput.PICKUP && button == 0) {
                this.shaxe$selected.set(slot - HEAD_START);
                this.broadcastChanges();
            }
            return;
        }
        super.clicked(slot, button, type, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (!this.shaxe$isUpgrading()) return false;
        if (button >= 0 && button < 3) {
            this.shaxe$selected.set(button);
            this.broadcastChanges();
            return true;
        }
        if (button != HAMMER_BUTTON || player.level().isClientSide()) return false;
        ItemStack result = this.shaxe$upgradeResult();
        if (result.isEmpty()) return false;
        this.inputSlots.setItem(1, result);
        this.inputSlots.removeItem(2, 1);
        if (this.inputSlots.getItem(0).is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE)) this.inputSlots.removeItem(0, 1);
        this.createResult();
        this.broadcastChanges();
        this.access.execute((level, pos) -> level.levelEvent(1044, pos, 0));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= HEAD_START) return ItemStack.EMPTY;
        if (this.shaxe$isUpgrading() && index >= 4 && index < HEAD_START) {
            Slot slot = this.slots.get(index);
            ItemStack stack = slot.getItem();
            ItemStack before = stack.copy();
            int destination = stack.is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE) ? 0 : 2;
            if (!this.getSlot(destination).mayPlace(stack) || !this.moveItemStackTo(stack, destination, destination + 1, false)) {
                return ItemStack.EMPTY;
            }
            slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
            slot.onTake(player, stack);
            return before;
        }
        return super.quickMoveStack(player, index);
    }
}
