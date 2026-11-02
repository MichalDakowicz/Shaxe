package shaxe.gametest;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;
import shaxe.HeadKind;
import shaxe.Heads;
import shaxe.Shaxe;

final class EnchantmentGameplayGameTests {
    private EnchantmentGameplayGameTests() {}

    static Holder<Enchantment> enchantment(GameTestHelper helper, ResourceKey<Enchantment> key) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    static void require(GameTestHelper helper, boolean value, String message) {
        if (!value) {
            helper.fail(message);
        }
    }

    static ItemStack tool(GameTestHelper helper, net.minecraft.world.item.Item item, ResourceKey<Enchantment> key, int level) {
        ItemStack result = new ItemStack(item);
        result.enchant(enchantment(helper, key), level);
        return result;
    }

    static void loot(GameTestHelper helper) {
        ItemStack pick = tool(helper, Items.DIAMOND_PICKAXE, Enchantments.SILK_TOUCH, 1);
        ItemStack shovel = tool(helper, Items.DIAMOND_SHOVEL, Enchantments.FORTUNE, 3);
        ItemStack stack = Heads.create(pick, new ItemStack(Items.IRON_AXE), shovel);
        stack.enchant(enchantment(helper, Enchantments.FORTUNE), 2);
        ServerPlayer player = (ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos stone = new BlockPos(1, 1, 1);
        helper.setBlock(stone, Blocks.STONE);
        require(helper, player.gameMode.destroyBlock(helper.absolutePos(stone)), "Silk pick failed survival block break");
        helper.assertItemEntityPresent(Items.STONE, stone, 1.0);
        helper.assertItemEntityNotPresent(Items.COBBLESTONE, stone, 1.0);
        ItemEnchantments.Mutable globals = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        globals.set(enchantment(helper, Enchantments.SILK_TOUCH), 1);
        stack.set(DataComponents.ENCHANTMENTS, globals.toImmutable());
        for (int i = 0; i < 8; i++) {
            BlockPos gravel = new BlockPos(3, 1, 1);
            helper.setBlock(gravel, Blocks.GRAVEL);
            require(helper, player.gameMode.destroyBlock(helper.absolutePos(gravel)), "Fortune shovel failed survival block break");
        }
        helper.assertItemEntityCountIs(Items.FLINT, new BlockPos(3, 1, 1), 1.0, 8);
        helper.assertItemEntityNotPresent(Items.GRAVEL);
        require(helper, stack.getTagEnchantments().getLevel(enchantment(helper, Enchantments.SILK_TOUCH)) == 1
            && stack.getTagEnchantments().getLevel(enchantment(helper, Enchantments.FORTUNE)) == 0,
            "Action merge permanently modified global enchantments");
        require(helper, Heads.get(stack, HeadKind.PICKAXE).getTagEnchantments().equals(pick.getTagEnchantments())
            && Heads.get(stack, HeadKind.SHOVEL).getTagEnchantments().equals(shovel.getTagEnchantments()), "Mining leaked global enchants into heads");
        helper.succeed();
    }

    static void efficiency(GameTestHelper helper) {
        ItemStack pick = tool(helper, Items.DIAMOND_PICKAXE, Enchantments.EFFICIENCY, 5);
        ItemStack stack = Heads.create(pick, new ItemStack(Items.IRON_AXE), new ItemStack(Items.DIAMOND_SHOVEL));
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setOnGround(true);
        stack.getDestroySpeed(Blocks.STONE.defaultBlockState());
        // Reproduce the modifiers installed by vanilla equipment processing, then switch without a tick.
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            var instance = player.getAttribute(attribute);
            if (instance != null) {
                instance.removeModifier(modifier.id());
                instance.addTransientModifier(modifier);
            }
        });
        require(helper, Math.abs(player.getDestroySpeed(Blocks.STONE.defaultBlockState()) - 34.0F) < 0.001F, "Local Efficiency V did not affect actual Player mining speed");
        require(helper, Math.abs(player.getDestroySpeed(Blocks.DIRT.defaultBlockState()) - 8.0F) < 0.001F, "Stale pick Efficiency leaked into unenchanted shovel");
        stack.enchant(enchantment(helper, Enchantments.EFFICIENCY), 2);
        require(helper, Math.abs(player.getDestroySpeed(Blocks.DIRT.defaultBlockState()) - 13.0F) < 0.001F, "Global Efficiency II did not affect shovel immediately");
        require(helper, Math.abs(player.getDestroySpeed(Blocks.STONE.defaultBlockState()) - 34.0F) < 0.001F, "Global/local Efficiency did not select highest level");
        var bonus = new AttributeModifier(Shaxe.id("test_external_efficiency"), 3.0, AttributeModifier.Operation.ADD_VALUE);
        player.getAttribute(Attributes.MINING_EFFICIENCY).addTransientModifier(bonus);
        require(helper, Math.abs(player.getDestroySpeed(Blocks.DIRT.defaultBlockState()) - 16.0F) < 0.001F, "Efficiency correction erased unrelated modifier");
        helper.succeed();
    }

    static void unbreaking(GameTestHelper helper) {
        ItemStack pick = tool(helper, Items.DIAMOND_PICKAXE, Enchantments.UNBREAKING, 1);
        ItemStack stack = Heads.create(pick, new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL));
        stack.enchant(enchantment(helper, Enchantments.UNBREAKING), 3);
        ItemStack nativeTool = tool(helper, Items.DIAMOND_PICKAXE, Enchantments.UNBREAKING, 3);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().getRandom().setSeed(77319L);
        for (int i = 0; i < 200; i++) {
            nativeTool.getItem().mineBlock(nativeTool, helper.getLevel(), Blocks.STONE.defaultBlockState(), pos, player);
        }
        helper.getLevel().getRandom().setSeed(77319L);
        for (int i = 0; i < 200; i++) {
            stack.getItem().mineBlock(stack, helper.getLevel(), Blocks.STONE.defaultBlockState(), pos, player);
        }
        int wear = Heads.get(stack, HeadKind.PICKAXE).getDamageValue();
        require(helper, wear == nativeTool.getDamageValue() && wear > 0 && wear < 120, "Global/local Unbreaking wear differs from native highest level");
        require(helper, Heads.get(stack, HeadKind.PICKAXE).getTagEnchantments().getLevel(enchantment(helper, Enchantments.UNBREAKING)) == 1,
            "Unbreaking merge was written permanently into head");
        require(helper, Heads.get(stack, HeadKind.AXE).getDamageValue() == 0 && Heads.get(stack, HeadKind.SHOVEL).getDamageValue() == 0,
            "Unbreaking mining wore unrelated heads");
        helper.succeed();
    }

    static void combat(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        player.getAbilities().instabuild = false;
        player.setNoGravity(true);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))));
        ItemStack axe = tool(helper, Items.IRON_AXE, Enchantments.SHARPNESS, 3);
        player.setItemInHand(InteractionHand.MAIN_HAND, axe);
        var first = helper.spawn(EntityTypes.COW, new BlockPos(1, 1, 1));
        first.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        first.setHealth(100.0F);
        first.setNoAi(true);
        // Mock players have no movement packets to drive ServerPlayer.doTick; invoke the real tick explicitly.
        for (int i = 0; i < 30; i++) {
            player.doTick();
        }
        player.setOnGround(true);
        player.attack(first);
        float nativeDamage = 100.0F - first.getHealth();
        ItemStack stack = Heads.create(new ItemStack(Items.DIAMOND_PICKAXE), axe.copy(), new ItemStack(Items.IRON_SHOVEL));
        stack.enchant(enchantment(helper, Enchantments.SHARPNESS), 2);
        stack.getDestroySpeed(Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var second = helper.spawn(EntityTypes.COW, new BlockPos(3, 1, 1));
        second.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
        second.setHealth(100.0F);
        second.setNoAi(true);
        for (int i = 0; i < 30; i++) {
            player.doTick();
        }
        player.setOnGround(true);
        player.attack(second);
        require(helper, nativeDamage > 9.0F && Math.abs((100.0F - second.getHealth()) - nativeDamage) < 0.001F,
            "Actual Shaxe Sharpness attack differs: native=" + nativeDamage + ", shaxe=" + (100.0F - second.getHealth())
                + ", attackAttribute=" + player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        player.discard();
        helper.succeed();
    }

    static void mending(GameTestHelper helper) {
        var player = helper.makeMockServerPlayerInLevel();
        player.getInventory().clearContent();
        ItemStack pick = tool(helper, Items.WOODEN_PICKAXE, Enchantments.MENDING, 1);
        pick.setDamageValue(pick.getMaxDamage());
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        axe.setDamageValue(20);
        ItemStack stack = Heads.create(pick, axe, new ItemStack(Items.IRON_SHOVEL));
        int installedPickCapacity = Heads.get(stack, HeadKind.PICKAXE).getMaxDamage();
        int installedAxeDamage = Heads.get(stack, HeadKind.AXE).getDamageValue();
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var pos = helper.absolutePos(new BlockPos(1, 1, 1));
        ExperienceOrb orb = new ExperienceOrb(helper.getLevel(), pos.getX(), pos.getY(), pos.getZ(), 3);
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
        orb.saveWithoutId(output);
        var tag = output.buildResult();
        tag.putInt("Count", 2);
        orb.load(TagValueInput.create(ProblemReporter.DISCARDING, helper.getLevel().registryAccess(), tag));
        helper.getLevel().addFreshEntity(orb);
        Consumer<PlayerXpEvent.PickupXp> cancel = event -> {
            if (event.getOrb() == orb) {
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(cancel);
        try {
            player.takeXpDelay = 0;
            orb.playerTouch(player);
            require(helper, Heads.get(stack, HeadKind.PICKAXE).isBroken() && !orb.isRemoved(), "Canceled pickup repaired a head or consumed orb");
        } finally {
            NeoForge.EVENT_BUS.unregister(cancel);
        }
        player.takeXpDelay = 0;
        orb.playerTouch(player);
        require(helper, Heads.get(stack, HeadKind.PICKAXE).getDamageValue() == installedPickCapacity - 6
            && !Heads.get(stack, HeadKind.PICKAXE).isBroken(), "Actual XP pickup failed to restore broken head with local Mending");
        require(helper, !orb.isRemoved() && orb.getValue() == 3, "Repair changed shared merged-orb value or consumed multiple counts");
        player.takeXpDelay = 0;
        orb.playerTouch(player);
        require(helper, Heads.get(stack, HeadKind.PICKAXE).getDamageValue() == installedPickCapacity - 12
            && orb.isRemoved(), "Second merged-orb unit lost XP or was not consumed");
        require(helper, Heads.get(stack, HeadKind.AXE).getDamageValue() == installedAxeDamage, "Local Mending repaired an unrelated head");
        stack.enchant(enchantment(helper, Enchantments.MENDING), 1);
        ItemStack fixed = Heads.get(stack, HeadKind.PICKAXE);
        fixed.setDamageValue(0);
        Heads.set(stack, HeadKind.PICKAXE, fixed);
        ExperienceOrb global = new ExperienceOrb(helper.getLevel(), pos.getX(), pos.getY(), pos.getZ(), 3);
        player.takeXpDelay = 0;
        global.playerTouch(player);
        require(helper, Heads.get(stack, HeadKind.AXE).getDamageValue() == installedAxeDamage - 6, "Global Mending did not repair another eligible head");
        player.discard();
        helper.succeed();
    }
}
