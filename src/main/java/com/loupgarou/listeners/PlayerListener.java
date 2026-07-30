package com.loupgarou.listeners;

import com.loupgarou.LoupGarouPlugin;
import com.loupgarou.game.GameManager;
import com.loupgarou.game.GamePhase;
import com.loupgarou.game.GameRuntime;
import com.loupgarou.game.LGGame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerListener implements Listener {

    private final LoupGarouPlugin plugin;

    public PlayerListener(LoupGarouPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        GameManager manager = plugin.getGameManager();

        // Retrait d'un lobby en attente
        for (LGGame game : manager.getGames()) {
            manager.getLobby(game).remove(player.getUniqueId());
        }

        // Mort instantanée si la partie est en cours
        LGGame runningGame = manager.findRuntimeGameOf(player.getUniqueId());
        if (runningGame != null) {
            GameRuntime runtime = runningGame.getRuntime();
            runtime.handlePlayerLeaveGame(player.getUniqueId());
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        GameManager manager = plugin.getGameManager();
        LGGame game = manager.findRuntimeGameOf(player.getUniqueId());

        if (game != null) {
            // Activité détectée -> reset du timer d'inactivité
            game.getRuntime().touch(player.getUniqueId());

            // Un spectateur (mort ou externe) ne peut pas quitter la zone de jeu.
            boolean isSpectator = game.getRuntime().isSpectator(player.getUniqueId());
            if (isSpectator && !game.isInZone(event.getTo())) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        GameManager manager = plugin.getGameManager();
        LGGame game = manager.findRuntimeGameOf(event.getPlayer().getUniqueId());
        if (game != null) {
            game.getRuntime().touch(event.getPlayer().getUniqueId());
        }
    }
}
