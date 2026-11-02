package shaxe.gametest;

import io.netty.buffer.Unpooled;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import shaxe.HeadKind;
import shaxe.Heads;
import shaxe.Shaxe;

public final class ShaxeGameTests {
    private static final DeferredRegister<Consumer<GameTestHelper>> TESTS =
        DeferredRegister.create(Registries.TEST_FUNCTION, Shaxe.MOD_ID);

    static {
        MaterialFixture.initialize();
        TESTS.register("mixed_heads", () -> ShaxeGameTests::mixedHeads);
        TESTS.register("head_breakage", () -> ShaxeGameTests::headBreakage);
        TESTS.register("head_persistence", () -> ShaxeGameTests::headPersistence);
        TESTS.register("native_interactions", () -> ShaxeGameTests::nativeInteractions);
        TESTS.register("combat_wear", () -> ShaxeGameTests::combatWear);
        TESTS.register("survival_block_drops", () -> ShaxeGameTests::survivalBlockDrops);
        TESTS.register("arbitrary_material", () -> ShaxeGameTests::arbitraryMaterial);
        TESTS.register("head_material_recipes", () -> HeadCraftingGameTests::materials);
        TESTS.register("head_conversion_roundtrip", () -> HeadCraftingGameTests::conversion);
        TESTS.register("head_wrapper_edits", () -> HeadCraftingGameTests::wrapperEdits);
        TESTS.register("smithing_head_installation", () -> SmithingHeadGameTests::install);
        TESTS.register("direct_crafting_and_upgrades", () -> ShaxeUpgradeGameTests::run);
        TESTS.register("crafting_head_extraction", () -> SmithingHeadGameTests::extract);
        TESTS.register("frame_and_template_recipes", () -> SmithingHeadGameTests::recipes);
        TESTS.register("enchantment_mining_loot", () -> EnchantmentGameplayGameTests::loot);
        TESTS.register("enchantment_efficiency_context", () -> EnchantmentGameplayGameTests::efficiency);
        TESTS.register("enchantment_unbreaking_native", () -> EnchantmentGameplayGameTests::unbreaking);
        TESTS.register("enchantment_combat", () -> EnchantmentGameplayGameTests::combat);
        TESTS.register("enchantment_mending_xp", () -> EnchantmentGameplayGameTests::mending);
        TESTS.register("enchantment_native_menus", () -> EnchantmentMenuGameTests::enchanting);
        TESTS.register("anvil_workshop", () -> AnvilWorkshopGameTests::run);
        TESTS.register("aetherial_shared_integrity", () -> AetherialShaxeGameTests::run);
        TESTS.register("half_durability", () -> HeadWearGameTests::run);
        TESTS.register("enchantment_workstation_guards", () -> EnchantmentMenuGameTests::guards);
        TESTS.register("enchantment_extract_reinstall", () -> EnchantmentMenuGameTests::reinstall);
        TESTS.register("head_status_tooltip", () -> HeadStatusGameTests::run);
        TESTS.register("enchant_manager", () -> EnchantManagerGameTests::run);
    }

    private ShaxeGameTests() {}

    public static void register(IEventBus bus) {
        TESTS.register(bus);
    }

    private static ItemStack mixed() {
        return Heads.create(new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.IRON_AXE),
            new ItemStack(Items.GOLDEN_SHOVEL));
    }

    private static void require(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }

    private static void mixedHeads(GameTestHelper helper) {
        ItemStack shaxe = mixed();
        for (var pair : new Object[][] {
            {HeadKind.PICKAXE, Blocks.OBSIDIAN}, {HeadKind.AXE, Blocks.OAK_LOG}, {HeadKind.SHOVEL, Blocks.DIRT}
        }) {
            var kind = (HeadKind) pair[0];
            var state = ((net.minecraft.world.level.block.Block) pair[1]).defaultBlockState();
            ItemStack head = Heads.get(shaxe, kind);
            require(helper, shaxe.getDestroySpeed(state) == head.getDestroySpeed(state), "Wrong native mining speed: " + kind);
            require(helper, shaxe.isCorrectToolForDrops(state) == head.isCorrectToolForDrops(state), "Wrong harvest tier: " + kind);
        }
        ItemStack copy = Heads.get(shaxe, HeadKind.AXE);
        copy.setDamageValue(10);
        require(helper, Heads.get(shaxe, HeadKind.AXE).getDamageValue() == 0, "Getter leaked mutable component state");
        require(helper, shaxe.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
            .equals(Heads.get(shaxe, HeadKind.AXE).getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)),
            "Axe combat attributes lost");
        helper.succeed();
    }

    private static void headBreakage(GameTestHelper helper) {
        ItemStack shaxe = mixed();
        ItemStack pick = Heads.get(shaxe, HeadKind.PICKAXE);
        pick.setDamageValue(pick.getMaxDamage() - 1);
        Heads.set(shaxe, HeadKind.PICKAXE, pick);
        var player = helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.MAINHAND, shaxe);
        shaxe.getItem().mineBlock(shaxe, helper.getLevel(), Blocks.STONE.defaultBlockState(),
            helper.absolutePos(new BlockPos(1, 1, 1)), player);
        require(helper, !shaxe.isEmpty(), "A head break destroyed the whole shaxe");
        require(helper, Heads.get(shaxe, HeadKind.PICKAXE).isBroken(), "Exhausted head was not retained broken");
        require(helper, !shaxe.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "Broken pickaxe still harvests obsidian");
        require(helper, shaxe.getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()) == new ItemStack(Items.IRON_AXE)
            .getDestroySpeed(Blocks.OAK_LOG.defaultBlockState()), "Intact axe stopped working");
        require(helper, Heads.get(shaxe, HeadKind.AXE).getDamageValue() == 0, "Mining wore an unrelated head");
        helper.succeed();
    }

    private static void headPersistence(GameTestHelper helper) {
        ItemStack shaxe = mixed();
        ItemStack pick = Heads.get(shaxe, HeadKind.PICKAXE);
        pick.setDamageValue(37);
        pick.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("A modded material name"));
        Heads.set(shaxe, HeadKind.PICKAXE, pick);
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var tag = ItemStack.CODEC.encodeStart(ops, shaxe).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(ops, tag).getOrThrow();
        require(helper, ItemStack.isSameItemSameComponents(shaxe, loaded), "Persistent codec lost head components");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            ItemStack.STREAM_CODEC.encode(buffer, shaxe);
            ItemStack networked = ItemStack.STREAM_CODEC.decode(buffer);
            require(helper, ItemStack.isSameItemSameComponents(shaxe, networked), "Network codec lost head components");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }

    private static void nativeInteractions(GameTestHelper helper) {
        ItemStack shaxe = mixed();
        var player = helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, shaxe);
        BlockPos log = new BlockPos(1, 1, 1);
        BlockPos dirt = new BlockPos(3, 1, 1);
        helper.setBlock(log, Blocks.OAK_LOG);
        helper.setBlock(dirt, Blocks.DIRT);
        helper.setBlock(dirt.above(), Blocks.AIR);
        for (BlockPos pos : new BlockPos[] {log, dirt}) {
            BlockPos absolute = helper.absolutePos(pos);
            shaxe.getItem().useOn(new UseOnContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, shaxe,
                new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false)));
        }
        require(helper, helper.getBlockState(log).is(Blocks.STRIPPED_OAK_LOG), "Native axe strip was not delegated");
        require(helper, helper.getBlockState(dirt).is(Blocks.DIRT_PATH), "Native shovel path was not delegated");
        require(helper, Heads.get(shaxe, HeadKind.AXE).getDamageValue() == 1, "Strip did not wear axe exactly once");
        require(helper, Heads.get(shaxe, HeadKind.SHOVEL).getDamageValue() == 1, "Path did not wear shovel exactly once");
        require(helper, Heads.get(shaxe, HeadKind.PICKAXE).getDamageValue() == 0, "Interaction wore pickaxe");
        helper.succeed();
    }

    private static void combatWear(GameTestHelper helper) {
        ItemStack shaxe = mixed();
        ItemStack axe = Heads.get(shaxe, HeadKind.AXE);
        axe.setDamageValue(axe.getMaxDamage() - 1);
        Heads.set(shaxe, HeadKind.AXE, axe);
        var player = helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, shaxe);
        var target = helper.spawn(EntityTypes.ZOMBIE, new BlockPos(1, 1, 1));
        shaxe.hurtEnemy(target, player);
        shaxe.postHurtEnemy(target, player);
        require(helper, !shaxe.isEmpty() && Heads.get(shaxe, HeadKind.AXE).isBroken(), "Combat did not exhaust only axe");
        require(helper, Heads.get(shaxe, HeadKind.PICKAXE).getDamageValue() == 0, "Attack wore fallback head twice");
        require(helper, Heads.combatHead(shaxe) == HeadKind.PICKAXE, "Combat did not switch to intact fallback");
        require(helper, shaxe.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)
            .equals(Heads.get(shaxe, HeadKind.PICKAXE)
                .getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY)), "Fallback attributes stale");
        helper.succeed();
    }

    private static void survivalBlockDrops(GameTestHelper helper) {
        ItemStack shaxe = mixed();
        ItemStack pick = Heads.get(shaxe, HeadKind.PICKAXE);
        pick.setDamageValue(pick.getMaxDamage() - 1);
        Heads.set(shaxe, HeadKind.PICKAXE, pick);
        var player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, shaxe);
        BlockPos first = new BlockPos(1, 1, 1);
        BlockPos second = new BlockPos(3, 1, 1);
        BlockPos log = new BlockPos(5, 1, 1);
        helper.setBlock(first, Blocks.OBSIDIAN);
        helper.setBlock(second, Blocks.OBSIDIAN);
        helper.setBlock(log, Blocks.OAK_LOG);
        require(helper, player.gameMode.destroyBlock(helper.absolutePos(first)), "Survival failed to break first obsidian");
        helper.assertItemEntityCountIs(Items.OBSIDIAN, first, 1.0, 1);
        require(helper, Heads.get(shaxe, HeadKind.PICKAXE).isBroken(), "Actual survival break did not exhaust pickaxe");
        require(helper, player.gameMode.destroyBlock(helper.absolutePos(second)), "Survival failed to break second obsidian");
        helper.assertItemEntityNotPresent(Items.OBSIDIAN, second, 0.8);
        require(helper, player.gameMode.destroyBlock(helper.absolutePos(log)), "Survival failed to break log with intact axe");
        helper.assertItemEntityCountIs(Items.OAK_LOG, log, 1.0, 1);
        require(helper, !shaxe.isEmpty() && Heads.get(shaxe, HeadKind.SHOVEL).getDamageValue() == 0,
            "Actual block breaking consumed shaxe or wore unrelated shovel");
        helper.succeed();
    }

    private static void arbitraryMaterial(GameTestHelper helper) {
        require(helper, MaterialFixture.ENABLED, "Fixture requires the isolated shaxe.tests JVM property");
        ItemStack source = new ItemStack(MaterialFixture.PICKAXE.get());
        source.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Unlisted material"));
        source.set(MaterialFixture.PAYLOAD.get(), "foreign component survives");
        source.setDamageValue(9);
        require(helper, HeadKind.PICKAXE.accepts(source), "Foreign plain Item was not recognized through loaded pickaxe tag");
        ItemStack shaxe = Heads.create(source, new ItemStack(Items.IRON_AXE), new ItemStack(Items.WOODEN_SHOVEL));
        require(helper, shaxe.getDestroySpeed(Blocks.OBSIDIAN.defaultBlockState()) == 17.25F,
            "Unknown material speed was replaced by a built-in tier");
        require(helper, shaxe.isCorrectToolForDrops(Blocks.OBSIDIAN.defaultBlockState()), "Foreign native harvest rule ignored");
        require(helper, !shaxe.isCorrectToolForDrops(Blocks.DIAMOND_ORE.defaultBlockState()),
            "Foreign deny rule was replaced by a guessed vanilla tier");
        var player = helper.makeMockServerPlayer(GameType.SURVIVAL);
        shaxe.getItem().mineBlock(shaxe, helper.getLevel(), Blocks.STONE.defaultBlockState(),
            helper.absolutePos(new BlockPos(1, 1, 1)), player);
        ItemStack worn = Heads.get(shaxe, HeadKind.PICKAXE);
        require(helper, worn.getDamageValue() == 5 && worn.getMaxDamage() == 36, "Foreign head did not receive half native durability");
        require(helper, "foreign component survives".equals(worn.get(MaterialFixture.PAYLOAD.get())), "Foreign component lost during wear");
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ItemStack loaded = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, shaxe).getOrThrow()).getOrThrow();
        require(helper, ItemStack.isSameItemSameComponents(shaxe, loaded), "Foreign registered item/component failed persistence");
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        try {
            ItemStack.STREAM_CODEC.encode(buffer, shaxe);
            require(helper, ItemStack.isSameItemSameComponents(shaxe, ItemStack.STREAM_CODEC.decode(buffer)),
                "Foreign registered item/component failed network synchronization");
        } finally {
            buffer.release();
        }
        helper.succeed();
    }
}
