package com.loupgarou.listeners;

import com.loupgarou.LoupGarouPlugin;
import com.loupgarou.game.GameManager;
import com.loupgarou.game.GameState;
import com.loupgarou.game.LGGame;
import com.loupgarou.gui.GameGuiHolder;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class GuiListener implements Listener {

    private final LoupGarouPlugin plugin;

    public GuiListener(LoupGarouPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GameGuiHolder)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        ItemMeta meta = clicked.getItemMeta();
        if (meta.displayName() == null) return;

        String gameName = plainText(meta.displayName());
        GameManager manager = plugin.getGameManager();
        LGGame game = manager.getGame(gameName);
        if (game == null) return;

        if (game.getState() != GameState.AVAILABLE) {
            player.sendMessage(Component.text("Cette partie n'est pas disponible actuellement.", NamedTextColor.RED));
            return;
        }

        player.closeInventory();
        boolean joined = manager.joinLobby(player, game);
        if (!joined) {
            player.sendMessage(Component.text("Impossible de rejoindre cette partie.", NamedTextColor.RED));
        }
    }

    private String plainText(Component component) {
        return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(component);
    }
}
