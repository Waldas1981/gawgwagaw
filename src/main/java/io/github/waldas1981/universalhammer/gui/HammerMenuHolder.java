package io.github.waldas1981.universalhammer.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

import java.util.UUID;

/** Identifies menus owned by this plugin and prevents spoofed clicks. */
public final class HammerMenuHolder implements InventoryHolder {
    private final UUID owner;
    private Inventory inventory;

    public HammerMenuHolder(UUID owner) {
        this.owner = owner;
    }

    public UUID owner() {
        return owner;
    }

    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
