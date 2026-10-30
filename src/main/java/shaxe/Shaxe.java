package shaxe;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.SmithingTemplateItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import shaxe.gametest.ShaxeGameTests;
import shaxe.recipe.ShaxeRecipes;

@Mod(Shaxe.MOD_ID)
public final class Shaxe {
    public static final String MOD_ID = "shaxe";
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(net.minecraft.core.registries.Registries.DATA_COMPONENT_TYPE, MOD_ID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> HEADS =
        COMPONENTS.registerComponentType("heads", builder -> builder
            .persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ItemContainerContents>> SOURCE_TOOL =
        COMPONENTS.registerComponentType("source_tool", builder -> builder
            .persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC));
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<HeadKind>> ACTIVE_HEAD =
        COMPONENTS.registerComponentType("active_head", builder -> builder.persistent(HeadKind.CODEC).networkSynchronized(
            net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs.enumCodec(HeadKind.class)));
    public static final DeferredItem<ShaxeItem> SHAXE = ITEMS.registerItem("shaxe", ShaxeItem::new,
        properties -> properties.stacksTo(1));
    public static final DeferredItem<HeadItem> PICKAXE_HEAD = ITEMS.registerItem("pickaxe_head",
        properties -> new HeadItem(HeadKind.PICKAXE, properties), properties -> properties.stacksTo(1));
    public static final DeferredItem<HeadItem> AXE_HEAD = ITEMS.registerItem("axe_head",
        properties -> new HeadItem(HeadKind.AXE, properties), properties -> properties.stacksTo(1));
    public static final DeferredItem<HeadItem> SHOVEL_HEAD = ITEMS.registerItem("shovel_head",
        properties -> new HeadItem(HeadKind.SHOVEL, properties), properties -> properties.stacksTo(1));
    public static final DeferredItem<SmithingTemplateItem> PICKAXE_TEMPLATE = ITEMS.registerItem("pickaxe_template",
        properties -> HeadTemplates.create(HeadKind.PICKAXE, properties));
    public static final DeferredItem<SmithingTemplateItem> AXE_TEMPLATE = ITEMS.registerItem("axe_template",
        properties -> HeadTemplates.create(HeadKind.AXE, properties));
    public static final DeferredItem<SmithingTemplateItem> SHOVEL_TEMPLATE = ITEMS.registerItem("shovel_template",
        properties -> HeadTemplates.create(HeadKind.SHOVEL, properties));

    public Shaxe(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
        ShaxeRecipes.register(modBus);
        ShaxeCreativeTab.register(modBus);
        ShaxeGameTests.register(modBus);
        ShaxeEvents.register();
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
