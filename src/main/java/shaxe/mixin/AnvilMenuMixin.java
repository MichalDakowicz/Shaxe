package shaxe.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import shaxe.*;

@Mixin(AnvilMenu.class)
abstract class AnvilMenuMixin extends ItemCombinerMenu implements ShaxeAnvil {
    @Shadow private String itemName;
    @Shadow public int repairItemCountCost;
    @Shadow public abstract void setCost(int cost);
    @Unique private DataSlot shaxe$target;
    @Unique private DataSlot shaxe$install;
    @Unique private boolean shaxe$calculating;
    @Unique private ItemStack shaxe$input = ItemStack.EMPTY;
    @Unique private ItemStack shaxe$addition = ItemStack.EMPTY;
    @Unique private ItemStack shaxe$lastFrame = ItemStack.EMPTY;

    private AnvilMenuMixin(MenuType<?> type, int id, Inventory inventory, ContainerLevelAccess access,
        ItemCombinerMenuSlotDefinition slots) {
        super(type, id, inventory, access, slots);
    }

    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("RETURN"))
    private void shaxe$selectors(CallbackInfo ci) {
        this.shaxe$target = this.addDataSlot(DataSlot.standalone());
        this.shaxe$install = this.addDataSlot(DataSlot.standalone());
        SimpleContainer targets = new SimpleContainer(4) {
            @Override public ItemStack getItem(int index) {
                ItemStack frame = AnvilMenuMixin.this.inputSlots.getItem(0);
                if (index == 0) return frame.copy();
                ItemStack head = Heads.get(frame, HeadKind.values()[index - 1]);
                return head.isEmpty() ? ItemStack.EMPTY : HeadItem.create(HeadKind.values()[index - 1], head);
            }
        };
        for (int i = 0; i < 4; i++) {
            this.addSlot(new Slot(targets, i, 44 + 22 * i, 60) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) { return false; }
                @Override public boolean isActive() { return AnvilMenuMixin.this.shaxe$isAnvil(); }
            });
        }
    }

    @Override public boolean shaxe$isAnvil() { return this.inputSlots.getItem(0).is(Shaxe.SHAXE.get()); }
    @Override public int shaxe$target() { return this.shaxe$target == null ? 0 : this.shaxe$target.get(); }
    @Override public boolean shaxe$isInstalling() { return this.shaxe$install != null && this.shaxe$install.get() == 1; }
    @Override public ItemStack shaxe$targetStack() {
        ItemStack frame = this.inputSlots.getItem(0);
        return this.shaxe$target() == 0 ? frame.copy() : Heads.get(frame, HeadKind.values()[this.shaxe$target() - 1]);
    }

    @Unique private void shaxe$resetName() {
        ItemStack target = this.shaxe$targetStack();
        this.itemName = target.has(DataComponents.CUSTOM_NAME) ? target.getHoverName().getString() : "";
    }

    @WrapMethod(method = "createResult")
    private void shaxe$calculate(Operation<Void> original) {
        if (!this.shaxe$isAnvil()) {
            original.call();
            return;
        }
        ItemStack frame = this.inputSlots.getItem(0);
        SharedIntegrity.normalize(frame);
        if (frame != this.shaxe$lastFrame) {
            this.shaxe$lastFrame = frame;
            this.shaxe$resetName();
        }
        if (this.shaxe$isInstalling()) {
            ItemStack donor = this.inputSlots.getItem(1);
            ItemStack source = donor.getItem() instanceof HeadItem ? HeadItem.unwrap(donor) : donor;
            ItemStack result = ItemStack.EMPTY;
            if (this.shaxe$target() > 0 && HeadKind.values()[this.shaxe$target() - 1].accepts(source)) {
                result = frame.copyWithCount(1);
                SharedIntegrity.takeHead(result, HeadKind.values()[this.shaxe$target() - 1]);
                Heads.set(result, HeadKind.values()[this.shaxe$target() - 1], source);
            }
            this.repairItemCountCost = result.isEmpty() ? 0 : 1;
            this.setCost(result.isEmpty() ? 0 : 1);
            this.resultSlots.setItem(0, result);
            this.broadcastChanges();
            return;
        }
        this.shaxe$input = this.shaxe$targetStack();
        ItemStack donor = this.inputSlots.getItem(1);
        this.shaxe$addition = donor.getItem() instanceof HeadItem ? HeadItem.unwrap(donor) : donor;
        if (this.shaxe$target() > 0 && HeadKind.values()[this.shaxe$target() - 1].accepts(this.shaxe$addition)) {
            this.shaxe$addition = HeadWear.install(this.shaxe$addition);
        }
        this.shaxe$calculating = true;
        try {
            original.call();
            ItemStack result = this.resultSlots.getItem(0);
            if (!result.isEmpty()) {
                // Vanilla's level cap must not truncate an existing imported over-cap enchantment when
                // a lower book or an unrelated enchantment is combined into the same native tool.
                var preserved = new ItemEnchantments.Mutable(result.getTagEnchantments());
                for (var enchantment : this.shaxe$input.getTagEnchantments().entrySet()) {
                    preserved.upgrade(enchantment.getKey(), enchantment.getIntValue());
                }
                result.set(DataComponents.ENCHANTMENTS, preserved.toImmutable());
                ItemStack unchanged = this.shaxe$input.copy();
                ItemStack changed = result.copy();
                unchanged.remove(DataComponents.REPAIR_COST);
                changed.remove(DataComponents.REPAIR_COST);
                if (ItemStack.isSameItemSameComponents(unchanged, changed)) {
                    this.setCost(0);
                    this.resultSlots.setItem(0, ItemStack.EMPTY);
                } else if (this.shaxe$target() > 0) {
                    HeadKind kind = HeadKind.values()[this.shaxe$target() - 1];
                    if (kind.accepts(result)) {
                        ItemStack assembled = frame.copyWithCount(1);
                        Heads.set(assembled, kind, result);
                        this.resultSlots.setItem(0, assembled);
                    } else {
                        // Crash seen in the field (Heads.set "Tool does not match PICKAXE", raised from EasyAnvils'
                        // rename path while the screen rendered): another anvil mod can leave a native result that
                        // is not this head's kind. Throwing here killed the client; offering no result is harmless.
                        org.slf4j.LoggerFactory.getLogger("shaxe").warn(
                            "Anvil produced {} for the {} head; offering no result", result, kind);
                        this.setCost(0);
                        this.resultSlots.setItem(0, ItemStack.EMPTY);
                    }
                }
            }
        } finally {
            this.shaxe$calculating = false;
        }
        this.broadcastChanges();
    }

    @WrapOperation(method = {"createResult", "createResultInternal"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/Container;getItem(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack shaxe$nativeTarget(Container container, int index, Operation<ItemStack> original) {
        if (this.shaxe$calculating && container == this.inputSlots) {
            return index == 0 ? this.shaxe$input : this.shaxe$addition;
        }
        return original.call(container, index);
    }

    @Override public void broadcastChanges() {
        // Native calculation broadcasts internally. Only the final assembled result may leave the server;
        // a temporary native head result would appear as a second extractable item on the client.
        if (!this.shaxe$calculating) super.broadcastChanges();
    }

    @Override public void clicked(int slot, int button, ContainerInput input, Player player) {
        if (slot >= TARGET_START && slot < TARGET_END) {
            if (input == ContainerInput.PICKUP && button == 0) this.clickMenuButton(player, slot - TARGET_START);
            return;
        }
        super.clicked(slot, button, input, player);
    }

    @Override public ItemStack quickMoveStack(Player player, int slot) {
        return slot >= TARGET_START ? ItemStack.EMPTY : super.quickMoveStack(player, slot);
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (!this.shaxe$isAnvil()) return false;
        if (button >= 0 && button < 4) {
            this.shaxe$target.set(button);
            if (button == 0) this.shaxe$install.set(0);
            this.shaxe$resetName();
        } else if (button == COMBINE || button == INSTALL) {
            if (button == INSTALL && this.shaxe$target() == 0) return false;
            this.shaxe$install.set(button == INSTALL ? 1 : 0);
            this.shaxe$resetName();
        } else if (button == HAMMER && !player.level().isClientSide()) {
            this.createResult();
            Slot output = this.getSlot(2);
            if (!output.hasItem() || !output.mayPickup(player)) return false;
            ItemStack result = output.safeTake(1, 1, player);
            if (result.isEmpty() || !this.inputSlots.getItem(0).isEmpty()) {
                this.createResult();
                return false;
            }
            // Native onTake owns XP charges, material counts and anvil wear. The hammer only keeps the
            // resulting Shaxe in the work slot instead of requiring a remove/reinsert for every head.
            this.inputSlots.setItem(0, result);
        } else return false;
        this.createResult();
        this.broadcastChanges();
        return true;
    }

    @WrapMethod(method = "onTake")
    private void shaxe$returnOldHead(Player player, ItemStack carried, Operation<Void> original) {
        boolean installing = this.shaxe$isAnvil() && this.shaxe$isInstalling() && this.shaxe$target() > 0;
        ItemStack frame = this.inputSlots.getItem(0).copy();
        ItemStack old = installing ? SharedIntegrity.takeHead(frame, HeadKind.values()[this.shaxe$target() - 1]) : ItemStack.EMPTY;
        original.call(player, carried);
        if (installing && this.inputSlots.getItem(0).isEmpty() && !old.isEmpty()) {
            if (carried.has(Shaxe.INTEGRITY_LINEAGE.get())) old.set(Shaxe.INTEGRITY_LINEAGE.get(), carried.get(Shaxe.INTEGRITY_LINEAGE.get()));
            ItemStack returned = HeadItem.create(HeadKind.values()[this.shaxe$target() - 1], old);
            if (!player.getInventory().add(returned)) player.drop(returned, false);
        }
    }
}
