package com.loupgarou.listeners;

import com.loupgarou.LoupGarouPlugin;
import com.loupgarou.game.GameManager;
import com.loupgarou.game.GameRuntime;
import com.loupgarou.game.LGGame;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.audience.Audience;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.UUID;

/**
 * Le chat n'est actif qu'à l'intérieur d'une partie en cours :
 * - les joueurs dans une partie (participants + spectateurs) ne parlent qu'entre eux.
 * - les joueurs hors partie ne reçoivent jamais les messages d'une partie, et inversement.
 */
public class ChatListener implements Listener {

    private final LoupGarouPlugin plugin;

    public ChatListener(LoupGarouPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        Player sender = event.getPlayer();
        GameManager manager = plugin.getGameManager();
        LGGame senderGame = manager.findRuntimeGameOf(sender.getUniqueId());

        event.viewers().removeIf(audience -> {
            if (!(audience instanceof Player viewer)) return false;
            LGGame viewerGame = manager.findRuntimeGameOf(viewer.getUniqueId());
            // Les deux doivent être dans la MÊME partie en cours pour communiquer.
            return senderGame != viewerGame;
        });
    }
}
