package shaxe;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import shaxe.logic.EnchantTransferCost;

public final class ShaxeNetwork {
    private ShaxeNetwork() {}

    public static final int MOVE = 0;
    public static final int REMOVE = 1;

    /**
     * Client intent only. The server re-derives the stack from its own menu, so a forged slot, column or enchantment
     * can at worst be rejected; it can never name an item the player is not actually holding.
     */
    public record ManageEnchants(int containerId, int slot, int op, int from, int to, Identifier enchantment)
        implements CustomPacketPayload {
        public static final Type<ManageEnchants> TYPE = new Type<>(Shaxe.id("manage_enchants"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ManageEnchants> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, ManageEnchants::containerId, ByteBufCodecs.VAR_INT, ManageEnchants::slot,
            ByteBufCodecs.VAR_INT, ManageEnchants::op, ByteBufCodecs.VAR_INT, ManageEnchants::from,
            ByteBufCodecs.VAR_INT, ManageEnchants::to, Identifier.STREAM_CODEC, ManageEnchants::enchantment,
            ManageEnchants::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(IEventBus bus) {
        bus.addListener(RegisterPayloadHandlersEvent.class, event ->
            event.registrar("1").playToServer(ManageEnchants.TYPE, ManageEnchants.CODEC, ShaxeNetwork::handle));
    }

    private static void handle(ManageEnchants payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                apply(player, payload);
            }
        });
    }

    static void apply(ServerPlayer player, ManageEnchants payload) {
        var menu = player.containerMenu;
        if (menu.containerId != payload.containerId() || payload.slot() < 0 || payload.slot() >= menu.slots.size()) {
            return;
        }
        ItemStack shaxe = menu.getSlot(payload.slot()).getItem();
        if (!(shaxe.getItem() instanceof ShaxeItem)) {
            return;
        }
        var enchantment = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
            .get(ResourceKey.create(Registries.ENCHANTMENT, payload.enchantment())).orElse(null);
        if (enchantment == null) {
            return;
        }
        boolean free = player.hasInfiniteMaterials();
        int level = EnchantManager.enchantments(shaxe, payload.from()).getLevel(enchantment);
        if (level <= 0) {
            return;
        }
        if (payload.op() == MOVE) {
            int cost = EnchantTransferCost.moveLevels(level);
            if (!free && player.experienceLevel < cost) {
                notice(player, "message.shaxe.manager.xp", cost);
                return;
            }
            var result = EnchantManager.move(shaxe, payload.from(), payload.to(), enchantment);
            if (result != EnchantManager.Result.OK) {
                notice(player, "message.shaxe.manager." + result.name().toLowerCase(java.util.Locale.ROOT), 0);
                return;
            }
            if (!free) {
                player.giveExperienceLevels(-cost);
            }
        } else if (payload.op() == REMOVE) {
            ItemStack carried = menu.getCarried();
            int cost = EnchantTransferCost.REMOVE_LEVELS;
            if (enchantment.is(net.minecraft.tags.EnchantmentTags.CURSE)) {
                notice(player, "message.shaxe.manager.not_extractable", 0);
                return;
            }
            if (!carried.is(Items.BOOK)) {
                notice(player, "message.shaxe.manager.need_book", 0);
                return;
            }
            if (!free && player.experienceLevel < cost) {
                notice(player, "message.shaxe.manager.xp", cost);
                return;
            }
            var result = EnchantManager.remove(shaxe, payload.from(), enchantment);
            if (result != EnchantManager.Result.OK) {
                notice(player, "message.shaxe.manager." + result.name().toLowerCase(java.util.Locale.ROOT), 0);
                return;
            }
            ItemStack book = EnchantManager.bookOf(enchantment, level);
            if (!free) {
                player.giveExperienceLevels(-cost);
                carried.shrink(1);
            }
            // The cursor is the natural place for the result when the last plain book was consumed; otherwise (a
            // stack of books, or creative where books are free) the enchanted book goes to the inventory so the
            // player keeps the stack in hand for the next removal.
            if (carried.isEmpty()) {
                menu.setCarried(book);
            } else if (!player.getInventory().add(book)) {
                player.drop(book, false);
            }
        }
        menu.slotsChanged(player.getInventory());
        menu.broadcastChanges();
    }

    private static void notice(ServerPlayer player, String key, int cost) {
        player.sendOverlayMessage(Component.translatable(key, cost));
    }
}
