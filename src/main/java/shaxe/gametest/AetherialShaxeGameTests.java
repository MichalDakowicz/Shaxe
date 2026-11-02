package shaxe.gametest;

import java.lang.reflect.Method;
import java.util.function.DoubleSupplier;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import shaxe.*;

final class AetherialShaxeGameTests {
    private AetherialShaxeGameTests() {}
    private static void require(GameTestHelper helper, boolean value, String message) { if (!value) helper.fail(message); }

    private static Object invoke(String owner, String name, Class<?>[] types, Object... arguments) throws ReflectiveOperationException {
        return Class.forName(owner).getMethod(name, types).invoke(null, arguments);
    }

    static void run(GameTestHelper helper) {
        if (!ModList.get().isLoaded("aetherial")) { helper.succeed(); return; }
        try {
            var registry = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
            var renewal = registry.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("aetherial", "renewal")));
            var timber = registry.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("aetherial", "timber")));
            var quickstripper = registry.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("aetherial", "quickstripper")));
            var integrity = SharedIntegrity.type();
            var constructor = Class.forName("aetherial.integrity.Integrity").getConstructor(int.class, int.class);
            ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
            pick.enchant(registry.getOrThrow(Enchantments.EFFICIENCY), 7);
            pick.enchant(registry.getOrThrow(Enchantments.FORTUNE), 5);
            pick.enchant(renewal, 3);
            pick.set(integrity, constructor.newInstance(37, 900));
            ItemStack axe = new ItemStack(Items.NETHERITE_AXE);
            axe.enchant(timber, 5);
            axe.enchant(quickstripper, 1);
            axe.enchant(renewal, 2);
            axe.set(integrity, constructor.newInstance(70, 700));
            ItemStack shovel = new ItemStack(Items.NETHERITE_SHOVEL);
            shovel.enchant(registry.getOrThrow(Enchantments.SILK_TOUCH), 1);
            shovel.set(integrity, constructor.newInstance(10, 300));
            ItemStack frame = Heads.create(pick, axe, shovel);
            ItemStack legacy = new ItemStack(Shaxe.SHAXE.get());
            legacy.set(Shaxe.HEADS.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(pick, axe, shovel)));
            SharedIntegrity.normalize(legacy);
            require(helper, SharedIntegrity.current(legacy.get(integrity)) == 37 && SharedIntegrity.max(legacy.get(integrity)) == 900
                && !Heads.get(legacy, HeadKind.AXE).has(integrity), "Existing per-head pools did not migrate to the largest shared pool");
            require(helper, SharedIntegrity.max(frame.get(integrity)) == 900 && SharedIntegrity.current(frame.get(integrity)) == 37,
                "Shared pool did not preserve largest original pool and current points");
            for (HeadKind kind : HeadKind.values()) require(helper, !Heads.get(frame, kind).has(integrity), "An installed head retained an independent integrity pool");
            invoke("aetherial.integrity.AeIntegrityGrant", "ensureFor", new Class<?>[] {RegistryAccess.class, ItemStack.class}, helper.getLevel().registryAccess(), frame);
            require(helper, SharedIntegrity.current(frame.get(integrity)) == 37 && SharedIntegrity.max(frame.get(integrity)) == 900,
                "Integrity sweep refilled or resized the shared imported pool");
            ShaxeEnchantments.select(frame, HeadKind.PICKAXE);
            Object pickLevel = invoke("aetherial.enchant.AeEnchantmentLevels", "of", new Class<?>[] {Level.class, ItemStack.class, ResourceKey.class},
                helper.getLevel(), frame, Enchantments.EFFICIENCY);
            require(helper, ((int) pickLevel) == 7, "Aetherial effect reader did not see imported pickaxe Efficiency VII");
            ShaxeEnchantments.select(frame, HeadKind.SHOVEL);
            require(helper, (int) invoke("aetherial.enchant.AeEnchantmentLevels", "of", new Class<?>[] {Level.class, ItemStack.class, ResourceKey.class},
                helper.getLevel(), frame, Enchantments.FORTUNE) == 0, "Pickaxe Fortune leaked into shovel effects");
            Method renewalLevel = Class.forName("aetherial.enchant.AeRenewalHandler").getDeclaredMethod("levelOf", ItemStack.class, ResourceKey.class,
                net.minecraft.server.level.ServerLevel.class);
            renewalLevel.setAccessible(true);
            require(helper, (int) renewalLevel.invoke(null, frame, renewal.unwrapKey().orElseThrow(), helper.getLevel()) == 3,
                "Renewal did not use the highest installed level once for the shared pool");
            var player = helper.makeMockServerPlayerInLevel();
            require(helper, AetherialUse.canHold(player, frame) && frame.getUseDuration(player) == 72000,
                "Quickstripper did not recognize the installed axe or its hold duration");
            player.discard();
            ShaxeEnchantments.select(frame, HeadKind.AXE);
            require(helper, (int) invoke("aetherial.enchant.AeEnchantmentLevels", "of", new Class<?>[] {Level.class, ItemStack.class, ResourceKey.class},
                helper.getLevel(), frame, timber.unwrapKey().orElseThrow()) == 5, "Timber V did not resolve from selected axe");
            invoke("aetherial.integrity.AeIntegrity", "spend", new Class<?>[] {ItemStack.class, int.class}, frame, 5);
            require(helper, SharedIntegrity.current(frame.get(integrity)) == 32, "Shared pool did not spend exactly once");
            ShaxeEnchantments.select(frame, HeadKind.PICKAXE);
            var actionType = Class.forName("aetherial.enchant.BacklashAction");
            Object blockBreak = java.util.Arrays.stream(actionType.getEnumConstants()).filter(value -> value.toString().equals("BLOCK_BREAK")).findFirst().orElseThrow();
            Object outcome = invoke("aetherial.enchant.AeBacklashRoll", "roll", new Class<?>[] {RegistryAccess.class, ItemStack.class, actionType, DoubleSupplier.class},
                helper.getLevel().registryAccess(), frame, blockBreak, (DoubleSupplier) () -> 0.0);
            int spent = (int) outcome.getClass().getMethod("integritySpent").invoke(outcome);
            require(helper, spent > 0 && SharedIntegrity.current(frame.get(integrity)) == 32 - spent,
                "Actual pickaxe backlash failed to consume the canonical shared pool");
            int beforeExtraction = SharedIntegrity.current(frame.get(integrity));
            ItemStack extracted = SharedIntegrity.takeHead(frame, HeadKind.AXE);
            require(helper, SharedIntegrity.current(frame.get(integrity)) + SharedIntegrity.current(extracted.get(integrity)) == beforeExtraction,
                "Extraction created or lost integrity points");
            Heads.set(frame, HeadKind.AXE, extracted);
            require(helper, SharedIntegrity.current(frame.get(integrity)) == beforeExtraction, "Reinstalling an owned integrity share lost points");
            helper.succeed();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Aetherial Shaxe compatibility regression", error);
        }
    }
}
