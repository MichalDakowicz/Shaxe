package shaxe;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Optional Aetherial component bridge: Shaxe owns one pool without requiring Aetherial to be installed. */
public final class SharedIntegrity {
    private SharedIntegrity() {}

    @SuppressWarnings("unchecked")
    public static DataComponentType<Object> type() {
        return (DataComponentType<Object>) BuiltInRegistries.DATA_COMPONENT_TYPE.getValue(
            Identifier.fromNamespaceAndPath("aetherial", "integrity"));
    }

    private record Access(Method current, Method max, Constructor<?> constructor) {}
    private static final ClassValue<Access> ACCESS = new ClassValue<>() {
        @Override protected Access computeValue(Class<?> type) {
            try {
                return new Access(type.getMethod("current"), type.getMethod("max"), type.getConstructor(int.class, int.class));
            } catch (ReflectiveOperationException error) {
                throw new IllegalStateException("Unsupported Aetherial integrity component", error);
            }
        }
    };

    public static int current(Object pool) { return number(pool, false); }
    public static int max(Object pool) { return number(pool, true); }

    private static int number(Object pool, boolean maximum) {
        if (pool == null) return 0;
        try {
            Access access = ACCESS.get(pool.getClass());
            return (int) (maximum ? access.max() : access.current()).invoke(pool);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot read Aetherial integrity", error);
        }
    }

    private static Object withCurrent(Object pool, int points) {
        try {
            return ACCESS.get(pool.getClass()).constructor().newInstance(points, max(pool));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot preserve Aetherial integrity", error);
        }
    }

    public static Object largest(Object first, Object second) {
        if (first == null) return second;
        if (second == null) return first;
        return max(second) > max(first) || (max(second) == max(first) && current(second) > current(first)) ? second : first;
    }

    public static void adopt(ItemStack owner, ItemStack source) {
        if (source.isEmpty()) return;
        var type = type();
        if (type == null) return;
        Object pool = largest(owner.get(type), source.get(type));
        if (pool != null) {
            Object existing = owner.get(type);
            Object incoming = source.get(type);
            if (existing != null && incoming != null && owner.has(Shaxe.INTEGRITY_LINEAGE.get())
                && owner.get(Shaxe.INTEGRITY_LINEAGE.get()).equals(source.get(Shaxe.INTEGRITY_LINEAGE.get()))) {
                pool = withCurrent(pool, (int) Math.min(max(pool), (long) current(existing) + current(incoming)));
            }
            owner.set(type, pool);
            ensureIdentity(owner);
        }
    }

    public static void strip(ItemStack head) {
        if (head.isEmpty()) return;
        var type = type();
        if (type != null) head.remove(type);
        head.remove(Shaxe.INTEGRITY_LINEAGE.get());
    }

    public static void ensureIdentity(ItemStack owner) {
        var type = type();
        if (type != null && owner.has(type) && !owner.has(Shaxe.INTEGRITY_LINEAGE.get())) {
            owner.set(Shaxe.INTEGRITY_LINEAGE.get(), java.util.UUID.randomUUID());
        }
    }

    public static void normalize(ItemStack owner) {
        var type = type();
        var heads = net.minecraft.core.NonNullList.withSize(3, ItemStack.EMPTY);
        owner.getOrDefault(Shaxe.HEADS.get(), net.minecraft.world.item.component.ItemContainerContents.EMPTY).copyInto(heads);
        boolean changed = false;
        for (int i = 0; i < heads.size(); i++) {
            ItemStack head = heads.get(i);
            if (!head.isEmpty() && type != null && head.has(type)) {
                adopt(owner, head);
                strip(head);
                changed = true;
            }
            if (!head.isEmpty() && !head.has(Shaxe.WEAR_ORIGIN.get()) && head.getMaxDamage() > 0) {
                heads.set(i, HeadWear.install(head));
                changed = true;
            }
        }
        if (changed) owner.set(Shaxe.HEADS.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(heads));
        ensureIdentity(owner);
    }

    public static void project(ItemStack owner, ItemStack view) {
        var type = type();
        if (type == null) return;
        Object pool = owner.get(type);
        if (pool == null) view.remove(type); else view.set(type, pool);
    }

    public static void storeUsed(ItemStack owner, ItemStack used) {
        var type = type();
        if (type != null && used.has(type)) owner.set(type, used.get(type));
    }

    public static ItemStack takeHead(ItemStack owner, HeadKind kind) {
        normalize(owner);
        ItemStack head = Heads.get(owner, kind);
        var type = type();
        Object pool = type == null ? null : owner.get(type);
        if (!head.isEmpty() && pool != null) {
            ensureIdentity(owner);
            int installed = 0;
            for (HeadKind candidate : HeadKind.values()) if (!Heads.get(owner, candidate).isEmpty()) installed++;
            int share = current(pool) / Math.max(1, installed);
            // Extraction/swap returns an owned share, never a fresh full pool or a duplicate balance.
            head.set(type, withCurrent(pool, share));
            head.set(Shaxe.INTEGRITY_LINEAGE.get(), owner.get(Shaxe.INTEGRITY_LINEAGE.get()));
            owner.set(type, withCurrent(pool, current(pool) - share));
        }
        Heads.set(owner, kind, ItemStack.EMPTY);
        return HeadWear.detach(head);
    }
}
