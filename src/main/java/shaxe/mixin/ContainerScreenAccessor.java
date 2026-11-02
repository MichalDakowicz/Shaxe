package shaxe.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
    @Accessor("hoveredSlot") net.minecraft.world.inventory.Slot shaxe$getHoveredSlot();
    @Mutable @Accessor("imageWidth") void shaxe$setImageWidth(int width);
    @Mutable @Accessor("imageHeight") void shaxe$setImageHeight(int height);
}
