package shaxe;

import net.minecraft.world.item.ItemStack;

public interface ShaxeAnvil {
    int TARGET_START = 39;
    int TARGET_END = 43;
    int COMBINE = 10;
    int INSTALL = 11;
    int HAMMER = 12;

    boolean shaxe$isAnvil();
    int shaxe$target();
    boolean shaxe$isInstalling();
    ItemStack shaxe$targetStack();
}
