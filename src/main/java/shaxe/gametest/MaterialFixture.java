package shaxe.gametest;

import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ToolMaterial;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import shaxe.Shaxe;

/** A foreign material/component fixture exists only in the isolated gametest JVM. */
final class MaterialFixture {
    static final boolean ENABLED = Boolean.getBoolean("shaxe.tests");
    static final DeferredItem<Item> PICKAXE = ENABLED ? Shaxe.ITEMS.registerItem("fixture_pickaxe", Item::new,
        properties -> properties.pickaxe(new ToolMaterial(
            TagKey.create(Registries.BLOCK, Shaxe.id("fixture_incorrect")), 73, 17.25F, 4.5F, 7,
            ItemTags.DIAMOND_TOOL_MATERIALS), 1.0F, -2.3F).craftRemainder(net.minecraft.world.item.Items.STICK)) : null;
    static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> PAYLOAD = ENABLED
        ? Shaxe.COMPONENTS.registerComponentType("fixture_payload", builder -> builder.persistent(Codec.STRING)
            .networkSynchronized(ByteBufCodecs.STRING_UTF8)) : null;

    private MaterialFixture() {}

    static void initialize() {
        // Loading here registers before the registry events without leaking fixture entries into production.
    }
}
