package shaxe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/** Half-capacity heads retain a wear origin so detaching/reinstalling cannot round away damage. */
public final class HeadWear {
    private HeadWear() {}
    public record Origin(int capacity, int damage, int scaledDamage) {
        public static final Codec<Origin> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("capacity").forGetter(Origin::capacity),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("damage").forGetter(Origin::damage),
            Codec.intRange(0, Integer.MAX_VALUE).fieldOf("scaled_damage").forGetter(Origin::scaledDamage)
        ).apply(instance, Origin::new));
        public static final StreamCodec<RegistryFriendlyByteBuf, Origin> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Origin::capacity, ByteBufCodecs.VAR_INT, Origin::damage,
            ByteBufCodecs.VAR_INT, Origin::scaledDamage, Origin::new);
    }

    public static ItemStack install(ItemStack source) {
        ItemStack result = source.copyWithCount(source.isEmpty() ? 0 : 1);
        if (result.isEmpty() || result.has(Shaxe.WEAR_ORIGIN.get()) || result.getMaxDamage() <= 0) return result;
        int base = result.getMaxDamage();
        int half = Math.max(1, base / 2);
        int originalDamage = Math.clamp(result.getDamageValue(), 0, base);
        int scaled = (int) ((long) originalDamage * half / base);
        result.set(Shaxe.WEAR_ORIGIN.get(), new Origin(base, originalDamage, scaled));
        result.set(DataComponents.MAX_DAMAGE, half);
        // This is a change of durability units, not a repair. Calling the gameplay damage setter here
        // would let a repair-blocking curse veto the rescale and leave a worn import instantly broken.
        result.set(DataComponents.DAMAGE, scaled);
        return result;
    }

    public static ItemStack detach(ItemStack source) {
        ItemStack result = source.copyWithCount(source.isEmpty() ? 0 : 1);
        Origin origin = result.get(Shaxe.WEAR_ORIGIN.get());
        if (origin == null) return result;
        int half = Math.max(1, origin.capacity() / 2);
        long changed = ((long) result.getDamageValue() - origin.scaledDamage()) * origin.capacity() / half;
        int damage = (int) Math.clamp(origin.damage() + changed, 0L, origin.capacity());
        result.remove(Shaxe.WEAR_ORIGIN.get());
        result.set(DataComponents.MAX_DAMAGE, origin.capacity());
        result.set(DataComponents.DAMAGE, damage);
        return result;
    }
}
