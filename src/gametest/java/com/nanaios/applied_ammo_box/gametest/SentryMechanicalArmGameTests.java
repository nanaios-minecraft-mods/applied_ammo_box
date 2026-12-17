package com.nanaios.applied_ammo_box.gametest;

import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionSource;
import appeng.api.orientation.RelativeSide;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import appeng.api.storage.cells.StorageCell;
import appeng.blockentity.networking.WirelessAccessPointBlockEntity;
import appeng.blockentity.storage.ChestBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.nanaios.applied_ammo_box.AppliedAmmoBox;
import com.nanaios.applied_ammo_box.item.WirelessAmmoBoxItem;
import com.nanaios.applied_ammo_box.util.LinkableHandler;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.item.builder.AmmoItemBuilder;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import euphy.upo.sentrymechanicalarm.content.SentryArmBlockEntity;
import euphy.upo.sentrymechanicalarm.registry.SentryRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

/// Create: Sentry Mechanical Arm に取り付けたワイヤレス弾薬箱のテスト
///
/// 実際のサーバー上に AE2 の小さなネットワーク (ワイヤレスアクセスポイント + クリエイティブエネルギーセル + ME チェスト)
/// とセントリーアームを置き、アームの tick を通して弾薬箱がネットワークから弾薬を取り出すかどうかを確かめる。
@GameTestHolder(AppliedAmmoBox.MODID)
@PrefixGameTestTemplate(false)
public class SentryMechanicalArmGameTests {
    /// TaCZ の既定の銃パックにある銃 (弾薬は tacz:9mm)
    private static final ResourceLocation GUN_ID = ResourceLocation.fromNamespaceAndPath("tacz", "glock_17");
    private static final ResourceLocation AMMO_ID = ResourceLocation.fromNamespaceAndPath("tacz", "9mm");
    /// ネットワークに入れておく弾薬数
    private static final int NETWORK_AMMO = 64;

    private static final BlockPos WAP_POS = new BlockPos(2, 1, 2);
    private static final BlockPos ARM_POS = new BlockPos(0, 1, 0);

    /// 電力の残っている弾薬箱は、アームからネットワークの弾薬を使える (テスト環境が正しく組めていることの確認)
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void armMountedBoxWithPowerSuppliesAmmo(GameTestHelper helper) {
        runScenario(helper, 10_000, () -> {
            ItemStack box = armBox(helper);
            int count = ammoBoxItem().getAmmoCount(box);
            helper.assertTrue(count == NETWORK_AMMO, "box should show the network's ammo (" + NETWORK_AMMO + "), got " + count);

            consumeOneLikeTheArm(box);

            long left = networkAmmo(helper);
            helper.assertTrue(left == NETWORK_AMMO - 1, "network should have " + (NETWORK_AMMO - 1) + " ammo left, got " + left);
        });
    }

    /// 電力の切れた弾薬箱は、アームに取り付けられていても弾薬を出さない
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void armMountedBoxWithoutPowerSuppliesNoAmmo(GameTestHelper helper) {
        runScenario(helper, 0, () -> {
            ItemStack box = armBox(helper);
            consumeOneLikeTheArm(box);

            long left = networkAmmo(helper);
            helper.assertTrue(left == NETWORK_AMMO, "no ammo should leave the network, but " + (NETWORK_AMMO - left) + " did");

            int count = ammoBoxItem().getAmmoCount(box);
            helper.assertTrue(count == 0, "box without power should show 0 ammo, got " + count);
            helper.assertTrue(DefaultAssets.EMPTY_AMMO_ID.equals(ammoBoxItem().getAmmoId(box)), "box without power should have its ammo id cleared");
        });
    }

    /// ネットワークとアームを組み、ネットワークが動き出したら弾薬箱をアームに取り付けて、数 tick 後に check を行う
    private static void runScenario(GameTestHelper helper, double boxPower, Runnable check) {
        for (int x = 0; x < 5; x++) {
            for (int z = 0; z < 5; z++) {
                helper.setBlock(x, 0, z, Blocks.STONE);
            }
        }

        // アクセスポイントは背面でだけ接続するので、背面にエネルギーセル、その隣に ME チェストを置く
        helper.setBlock(WAP_POS, AEBlocks.WIRELESS_ACCESS_POINT.block());
        WirelessAccessPointBlockEntity wap = wap(helper);
        Direction back = wap.getOrientation().getSide(RelativeSide.BACK);
        BlockPos cellPos = WAP_POS.relative(back);
        helper.setBlock(cellPos, AEBlocks.CREATIVE_ENERGY_CELL.block());
        BlockPos chestPos = cellPos.relative(back.getAxis().isVertical() ? Direction.EAST : Direction.UP);
        helper.setBlock(chestPos, AEBlocks.CHEST.block());
        ChestBlockEntity chest = (ChestBlockEntity) helper.getBlockEntity(chestPos);
        chest.setCell(cellWithAmmo());

        // セントリーアームに銃を持たせる (銃が無いと、アームは取り付けられた弾薬箱を外してしまう)
        helper.setBlock(ARM_POS, SentryRegistry.SENTRY_ARM_BLOCK.get());
        ItemStack gun = GunItemBuilder.create().setId(GUN_ID).build();
        if (gun.isEmpty()) {
            helper.fail("TaCZ gun " + GUN_ID + " is not loaded");
            return;
        }
        arm(helper).setHeldItem(gun);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(wap(helper).isActive(), "access point is not active yet"))
                .thenExecute(() -> {
                    ItemStack box = new ItemStack(ammoBoxItem());
                    if (boxPower > 0) {
                        ammoBoxItem().injectAEPower(box, boxPower, Actionable.MODULATE);
                    }
                    new LinkableHandler().link(box, GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(WAP_POS)));
                    // 実際の取り付けと同じ経路 (addAmmoBox の Mixin で座標と弾薬 ID が入る)
                    helper.assertTrue(arm(helper).addAmmoBox(box), "could not attach the ammo box to the arm");
                })
                // アームの tick で弾薬箱の情報が更新されるのを待つ
                .thenIdle(5)
                .thenExecute(check)
                .thenSucceed();
    }

    /// セントリーアームが弾薬箱から弾を 1 発取るときと同じ呼び出し (SentryArmBlockEntity#tryConsumeGenericAmmo)
    private static void consumeOneLikeTheArm(ItemStack box) {
        WirelessAmmoBoxItem item = ammoBoxItem();
        if (AMMO_ID.equals(item.getAmmoId(box)) && item.getAmmoCount(box) > 0) {
            item.setAmmoCount(box, item.getAmmoCount(box) - 1);
        }
    }

    private static ItemStack cellWithAmmo() {
        ItemStack cell = AEItems.ITEM_CELL_1K.stack();
        StorageCell inventory = StorageCells.getCellInventory(cell, null);
        if (inventory == null) throw new IllegalStateException("1k cell has no inventory");
        inventory.insert(ammoKey(), NETWORK_AMMO, Actionable.MODULATE, IActionSource.empty());
        inventory.persist();
        return cell;
    }

    private static long networkAmmo(GameTestHelper helper) {
        IGrid grid = wap(helper).getGrid();
        if (grid == null) throw new IllegalStateException("access point has no grid");
        return grid.getStorageService().getInventory().extract(ammoKey(), Long.MAX_VALUE, Actionable.SIMULATE, IActionSource.empty());
    }

    private static AEItemKey ammoKey() {
        return AEItemKey.of(AmmoItemBuilder.create().setId(AMMO_ID).setCount(1).build());
    }

    private static WirelessAmmoBoxItem ammoBoxItem() {
        return (WirelessAmmoBoxItem) ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath(AppliedAmmoBox.MODID, "ammo_box"));
    }

    private static ItemStack armBox(GameTestHelper helper) {
        // アームは tick ごとに弾薬箱を複製し直すので、毎回取り直す
        return arm(helper).attachedAmmoBoxes.get(0);
    }

    private static SentryArmBlockEntity arm(GameTestHelper helper) {
        return (SentryArmBlockEntity) helper.getBlockEntity(ARM_POS);
    }

    private static WirelessAccessPointBlockEntity wap(GameTestHelper helper) {
        return (WirelessAccessPointBlockEntity) helper.getBlockEntity(WAP_POS);
    }
}
