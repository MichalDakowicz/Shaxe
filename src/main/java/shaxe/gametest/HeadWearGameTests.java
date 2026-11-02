package shaxe.gametest;

import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import shaxe.*;

final class HeadWearGameTests {
    private HeadWearGameTests() {}
    private static void require(GameTestHelper helper, boolean value, String message) { if (!value) helper.fail(message); }

    static void run(GameTestHelper helper) {
        for (ToolMaterials material : ToolMaterials.values()) {
            for (HeadKind kind : HeadKind.values()) {
                ItemStack source = new ItemStack(material.tool(kind));
                source.setDamageValue(1);
                source.set(MaterialFixture.PAYLOAD.get(), "wear metadata");
                ItemStack installed = HeadWear.install(source);
                require(helper, installed.getMaxDamage() == Math.max(1, source.getMaxDamage() / 2), "Head capacity is not half native capacity");
                for (int cycle = 0; cycle < 8; cycle++) {
                    require(helper, ItemStack.isSameItemSameComponents(source, HeadWear.detach(installed)), "Detach/reinstall rounded away imported wear or metadata");
                    installed = HeadWear.install(HeadWear.detach(installed));
                    require(helper, ItemStack.isSameItemSameComponents(installed, HeadWear.install(installed)), "Existing head durability was halved twice");
                }
                ItemStack frame = new ItemStack(Shaxe.SHAXE.get());
                Heads.set(frame, kind, source);
                int max = Heads.get(frame, kind).getMaxDamage();
                ItemStack worn = Heads.get(frame, kind);
                worn.setDamageValue(worn.getDamageValue() + 1);
                Heads.set(frame, kind, worn);
                require(helper, Heads.get(frame, kind).getMaxDamage() == max && HeadWear.detach(Heads.get(frame, kind)).getDamageValue() >= 3,
                    "One installed-head use did not consume roughly two native durability points");
            }
        }
        ItemStack legacyPick = new ItemStack(Items.DIAMOND_PICKAXE);
        legacyPick.setDamageValue(77);
        ItemStack legacy = new ItemStack(Shaxe.SHAXE.get());
        legacy.set(Shaxe.HEADS.get(), net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.List.of(legacyPick)));
        SharedIntegrity.normalize(legacy);
        require(helper, Heads.get(legacy, HeadKind.PICKAXE).getMaxDamage() == legacyPick.getMaxDamage() / 2
            && ItemStack.isSameItemSameComponents(HeadWear.detach(Heads.get(legacy, HeadKind.PICKAXE)), legacyPick), "Existing tool wear did not migrate safely");
        helper.succeed();
    }
}
