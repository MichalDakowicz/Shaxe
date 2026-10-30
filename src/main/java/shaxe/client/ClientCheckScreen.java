package shaxe.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import shaxe.HeadItem;
import shaxe.HeadKind;
import shaxe.Heads;
import shaxe.Shaxe;

/** Opt-in development harness; the ordinary game never opens this screen. */
final class ClientCheckScreen extends Screen {
    private final List<ItemStack> examples = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private static boolean opened;

    static void install() {
        if (Boolean.getBoolean("shaxe.clientCheck")) NeoForge.EVENT_BUS.addListener(ClientCheckScreen::onClientTick);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (!opened && game.level != null && game.gui.overlay() == null) {
            opened = true;
            game.gui.setScreen(new ClientCheckScreen());
        }
    }

    private ClientCheckScreen() {
        super(Component.literal("Shaxe client verification"));
        for (String material : new String[]{"wooden", "stone", "copper", "iron", "golden", "diamond", "netherite"}) {
            this.examples.add(Heads.create(tool(material,"pickaxe"), tool(material,"axe"), tool(material,"shovel")));
            this.labels.add(material);
        }
        ItemStack localGlintAxe = new ItemStack(Items.IRON_AXE);
        localGlintAxe.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
        this.examples.add(Heads.create(new ItemStack(Items.DIAMOND_PICKAXE),localGlintAxe,new ItemStack(Items.GOLDEN_SHOVEL)));
        this.labels.add("mixed/glint");
        for (HeadKind kind : HeadKind.values()) {
            this.examples.add(HeadItem.create(kind, tool("diamond",kind.name().toLowerCase(java.util.Locale.ROOT))));
            this.labels.add(kind.name());
        }
        ItemStack broken = Heads.create(tool("iron","pickaxe"),tool("diamond","axe"),tool("golden","shovel"));
        ItemStack pick = Heads.get(broken, HeadKind.PICKAXE); pick.setDamageValue(pick.getMaxDamage());
        Heads.set(broken,HeadKind.PICKAXE,pick);
        this.examples.add(broken); this.labels.add("broken pick");
        this.examples.add(new ItemStack(Shaxe.PICKAXE_TEMPLATE.get())); this.labels.add("pick template");
        this.examples.add(new ItemStack(Shaxe.AXE_TEMPLATE.get())); this.labels.add("axe template");
        this.examples.add(new ItemStack(Shaxe.SHOVEL_TEMPLATE.get())); this.labels.add("shovel tmpl");
        ItemStack glint = this.examples.get(7).copy();
        glint.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
        this.examples.add(glint); this.labels.add("shared glint");
    }

    private static ItemStack tool(String material, String kind) {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(material+"_"+kind)));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta) {
        graphics.fill(0,0,this.width,this.height,0xFF23262B);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics,int mouseX,int mouseY,float delta) {
        graphics.text(this.font,"Shaxe: actual generated item models / F3+T reload check",12,12,0xFFFFFFFF);
        int columns = 4;
        for (int i=0;i<this.examples.size();i++) {
            int x = 12+(i%columns)*98, y = 36+(i/columns)*64;
            graphics.pose().pushMatrix();
            graphics.pose().translate(x,y); graphics.pose().scale(2.5f,2.5f);
            graphics.item(this.examples.get(i),0,0);
            graphics.itemDecorations(this.font,this.examples.get(i),0,0);
            graphics.pose().popMatrix();
            graphics.text(this.font,this.labels.get(i),x,y+44,0xFFFFFFFF);
            if (mouseX>=x && mouseX<x+40 && mouseY>=y && mouseY<y+40) {
                graphics.setTooltipForNextFrame(this.font,this.examples.get(i),mouseX,mouseY);
            }
        }
        super.extractRenderState(graphics,mouseX,mouseY,delta);
    }
}
