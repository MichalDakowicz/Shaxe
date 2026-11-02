package shaxe.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import shaxe.Shaxe;

@Mod(value = Shaxe.MOD_ID, dist = Dist.CLIENT)
public final class ShaxeClient {
    public ShaxeClient(IEventBus bus) {
        bus.addListener(ShaxeClient::models);
        bus.addListener(GuiItemLighting::register);
        bus.addListener(SplitDurability::register);
        bus.addListener(EnchantManagerOverlay::registerKeys);
        EnchantManagerOverlay.install();
        ClientCheckScreen.install();
    }

    private static void models(RegisterItemModelsEvent event) {
        event.register(Shaxe.id("generated"), GeneratedShaxeModel.Unbaked.CODEC);
    }
}
