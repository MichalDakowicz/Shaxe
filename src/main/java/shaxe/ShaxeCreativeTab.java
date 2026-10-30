package shaxe;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ShaxeCreativeTab {
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Shaxe.MOD_ID);

    static {
        TABS.register("shaxe", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.shaxe"))
            .icon(() -> Heads.create(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.IRON_AXE),
                new ItemStack(Items.GOLDEN_SHOVEL)))
            .displayItems((parameters, output) -> {
                output.accept(new ItemStack(Shaxe.SHAXE.get()));
                output.accept(Shaxe.PICKAXE_TEMPLATE.get());
                output.accept(Shaxe.AXE_TEMPLATE.get());
                output.accept(Shaxe.SHOVEL_TEMPLATE.get());
                Item[][] tools = {
                    {Items.WOODEN_PICKAXE, Items.WOODEN_AXE, Items.WOODEN_SHOVEL},
                    {Items.STONE_PICKAXE, Items.STONE_AXE, Items.STONE_SHOVEL},
                    {Items.COPPER_PICKAXE, Items.COPPER_AXE, Items.COPPER_SHOVEL},
                    {Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL},
                    {Items.GOLDEN_PICKAXE, Items.GOLDEN_AXE, Items.GOLDEN_SHOVEL},
                    {Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL},
                    {Items.NETHERITE_PICKAXE, Items.NETHERITE_AXE, Items.NETHERITE_SHOVEL}
                };
                for (Item[] material : tools) {
                    for (HeadKind kind : HeadKind.values()) {
                        output.accept(HeadItem.create(kind, new ItemStack(material[kind.ordinal()])));
                    }
                }
                output.accept(Heads.create(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.IRON_AXE),
                    new ItemStack(Items.GOLDEN_SHOVEL)));
            }).build());
    }

    private ShaxeCreativeTab() {}

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }
}
