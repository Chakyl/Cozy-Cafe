package io.github.chakyl.cozycafe.modevents;

import io.github.chakyl.cozycafe.blockentities.CafeManagerBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.ICancellableEvent;

public class DishCleanedEvent extends Event implements ICancellableEvent {
    private final Player player;

    public DishCleanedEvent(Player player) {
        this.player = player;
    }

    public Player getPlayer() {
        return player;
    }
}