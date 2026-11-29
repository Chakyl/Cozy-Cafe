package io.github.chakyl.cozycafe.gui;

import io.github.chakyl.cozycafe.blockentities.CafeManagerBlockEntity;
import io.github.chakyl.cozycafe.data.CafeSessionStats;
import io.github.chakyl.cozycafe.registry.CozyRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

public class CafeManagerMenu extends AbstractContainerMenu {
    public final CafeManagerBlockEntity blockEntity;
    private final Level level;
    private List<ItemStack> clientCafeMenu;

    public CafeManagerMenu(int pContainerId, Inventory pPlayerInventory, FriendlyByteBuf buf) {
        this(pContainerId, pPlayerInventory, pPlayerInventory.player.level().getBlockEntity(buf.readBlockPos()));
        int size = buf.readInt();
        this.clientCafeMenu = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            this.clientCafeMenu.add(buf.readItem());
        }
    }

    public CafeManagerMenu(int pContainerId, Inventory pPlayerInventory, BlockEntity entity) {
        super(CozyRegistry.MenuRegistry.CAFE_MANAGER.get(), pContainerId);
        this.level = pPlayerInventory.player.level();
        blockEntity = ((CafeManagerBlockEntity) entity);
        this.broadcastChanges();
    }

    public void setName(String name) {
        this.blockEntity.setCafeName(name);
    }

    public boolean getIsCafeOpen() {
        return this.getLiveBlockEntity().isOpen();
    }

    public int getStars() {
        return this.getLiveBlockEntity().getStarsFromReputation();
    }

    public String getCafeName() {
        return this.getLiveBlockEntity().getCafeName();
    }

    private CafeManagerBlockEntity getLiveBlockEntity() {
        if (this.blockEntity.getLevel() != null && this.blockEntity.getLevel().isClientSide()) {
            if (this.blockEntity.getLevel().getBlockEntity(this.blockEntity.getBlockPos()) instanceof CafeManagerBlockEntity live) {
                return live;
            }
        }
        return this.blockEntity;
    }

    public CafeSessionStats getCurrentSessionStats() {
        return this.getLiveBlockEntity().getCurrentSessionStats();
    }

    public CafeSessionStats getLastSessionStats() {
        return this.getLiveBlockEntity().getLastSessionStats();
    }

    public CafeSessionStats getBestSessionStats() {
        return this.getLiveBlockEntity().getBestSessionStats();
    }

    public List<CafeSessionStats> getSessionHistory() {
        return this.getLiveBlockEntity().getSessionHistory();
    }

    public long getAllTimeRevenue() {
        return this.getLiveBlockEntity().getAllTimeRevenue();
    }

    public int getAllTimeDishesSold() {
        return this.getLiveBlockEntity().getAllTimeDishesSold();
    }

    @Override
    public boolean stillValid(Player pPlayer) {
        return stillValid(ContainerLevelAccess.create(level, blockEntity.getBlockPos()),
                pPlayer, CozyRegistry.BlockRegistry.CAFE_MANAGER.get());
    }

    public List<ItemStack> getCafeMenu() {
        return this.clientCafeMenu;
    }

    @Override
    public ItemStack quickMoveStack(Player pPlayer, int pIndex) {
        return null;
    }


}