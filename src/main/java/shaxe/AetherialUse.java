package shaxe;

import java.lang.reflect.Method;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** Optional native hold-use bridge; ordinary mining/enchantment paths have no reflective calls. */
public final class AetherialUse {
    private AetherialUse() {}
    private static final class Methods {
        static final Class<?> TYPE = load();
        private static Class<?> load() {
            try { return Class.forName("aetherial.enchant.AeQuickstripper"); }
            catch (ClassNotFoundException error) { throw new IllegalStateException(error); }
        }
    }

    private static Object call(String name, Class<?>[] types, Object... arguments) {
        try {
            Method method = Methods.TYPE.getMethod(name, types);
            return method.invoke(null, arguments);
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Aetherial Quickstripper integration failed", error); }
    }

    public static boolean canHold(LivingEntity user, ItemStack stack) {
        return ModList.get().isLoaded("aetherial") && (boolean) call("isEnchantedAxe",
            new Class<?>[] {LivingEntity.class, ItemStack.class}, user, stack);
    }

    public static void tick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (ModList.get().isLoaded("aetherial")) call("tick", new Class<?>[] {Level.class, LivingEntity.class, ItemStack.class, int.class},
            level, user, stack, remaining);
    }

    public static void end(LivingEntity user) {
        if (ModList.get().isLoaded("aetherial")) call("end", new Class<?>[] {LivingEntity.class}, user);
    }
}
