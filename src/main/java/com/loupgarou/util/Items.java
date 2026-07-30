package com.loupgarou.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.NamespacedKey;

public class Items {

    private static Plugin plugin;
    public static NamespacedKey VOTE_STICK_KEY;
    public static NamespacedKey LEAVE_LOBBY_KEY;
    public static NamespacedKey LEAVE_SPECTATOR_KEY;

    public static void init(Plugin p) {
        plugin = p;
        VOTE_STICK_KEY = new NamespacedKey(plugin, "vote_stick");
        LEAVE_LOBBY_KEY = new NamespacedKey(plugin, "leave_lobby");
        LEAVE_SPECTATOR_KEY = new NamespacedKey(plugin, "leave_spectator");
    }

    public static ItemStack voteStick() {
        ItemStack stick = new ItemStack(Material.STICK);
        ItemMeta meta = stick.getItemMeta();
        meta.displayName(Component.text("Bâton de vote", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
        meta.getPersistentDataContainer().set(VOTE_STICK_KEY, PersistentDataType.BYTE, (byte) 1);
        stick.setItemMeta(meta);
        return stick;
    }

    public static ItemStack leaveLobbyItem() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Quitter la partie", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
        meta.getPersistentDataContainer().set(LEAVE_LOBBY_KEY, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack leaveSpectatorItem() {
        ItemStack item = new ItemStack(Material.BARRIER);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Quitter le mode spectateur", NamedTextColor.RED).decoration(TextDecoration.ITALIC, false));
        meta.getPersistentDataContainer().set(LEAVE_SPECTATOR_KEY, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public static void giveVoteStick(Player p) {
        p.getInventory().addItem(voteStick());
    }

    public static void removeVoteStick(Player p) {
        p.getInventory().remove(Material.STICK);
    }

    public static void giveLobbyLeaveItem(Player p) {
        p.getInventory().setItem(4, leaveLobbyItem());
    }

    public static void giveSpectatorLeaveItem(Player p) {
        p.getInventory().clear();
        p.getInventory().setItem(4, leaveSpectatorItem());
    }

    public static boolean isVoteStick(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(VOTE_STICK_KEY, PersistentDataType.BYTE);
    }

    public static boolean isLeaveLobbyItem(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(LEAVE_LOBBY_KEY, PersistentDataType.BYTE);
    }

    public static boolean isLeaveSpectatorItem(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(LEAVE_SPECTATOR_KEY, PersistentDataType.BYTE);
    }
}
