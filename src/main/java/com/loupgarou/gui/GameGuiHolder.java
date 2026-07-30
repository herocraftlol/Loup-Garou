package com.loupgarou.gui;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Holder vide utilisé uniquement pour reconnaître de manière fiable notre inventaire dans les listeners. */
public class GameGuiHolder implements InventoryHolder {
    @Override
    public Inventory getInventory() {
        return null;
    }
}
