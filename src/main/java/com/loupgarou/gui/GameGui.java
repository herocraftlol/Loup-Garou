package com.loupgarou.gui;

import com.loupgarou.game.GameManager;
import com.loupgarou.game.GameState;
import com.loupgarou.game.LGGame;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class GameGui {

    public static final String TITLE = "Loup Garou - Parties";
    private static final int SIZE = 54;

    public static Inventory build(GameManager manager) {
        Inventory inv = org.bukkit.Bukkit.createInventory(new GameGuiHolder(), SIZE, Component.text(TITLE));

        ItemStack empty = pane(Material.GRAY_STAINED_GLASS_PANE, "Emplacement vide", null);
        for (int i = 0; i < SIZE; i++) inv.setItem(i, empty);

        List<LGGame> autoPlace = new ArrayList<>();
        for (LGGame game : manager.getGames()) {
            if (game.getGuiSlot() >= 0 && game.getGuiSlot() < SIZE) {
                inv.setItem(game.getGuiSlot(), itemFor(game, manager));
            } else {
                autoPlace.add(game);
            }
        }

        int slot = 0;
        for (LGGame game : autoPlace) {
            while (slot < SIZE && inv.getItem(slot) != null && !isEmptyPane(inv.getItem(slot))) slot++;
            if (slot >= SIZE) break;
            inv.setItem(slot, itemFor(game, manager));
            slot++;
        }

        return inv;
    }

    private static boolean isEmptyPane(ItemStack item) {
        return item != null && item.getType() == Material.GRAY_STAINED_GLASS_PANE;
    }

    private static ItemStack itemFor(LGGame game, GameManager manager) {
        Material mat = switch (game.getState()) {
            case AVAILABLE -> Material.LIME_STAINED_GLASS_PANE;
            case MAINTENANCE -> Material.ORANGE_STAINED_GLASS_PANE;
            case OCCUPIED -> Material.RED_STAINED_GLASS_PANE;
            case INCOMPLETE -> Material.GRAY_STAINED_GLASS_PANE;
        };

        int inLobby = manager.getLobby(game).size();
        List<Component> lore = new ArrayList<>();
        lore.add(Component.text("État : " + game.getState().name(), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        if (game.getMaxPlayers() > 0) {
            lore.add(Component.text("Joueurs : " + inLobby + "/" + game.getMaxPlayers(), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false));
        }
        if (game.getState() == GameState.AVAILABLE) {
            lore.add(Component.text("Clique pour rejoindre !", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false));
        }

        return pane(mat, game.getName(), lore);
    }

    private static ItemStack pane(Material mat, String name, List<Component> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false));
        if (lore != null) meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }
}
