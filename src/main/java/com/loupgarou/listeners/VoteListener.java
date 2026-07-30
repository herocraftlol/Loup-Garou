package com.loupgarou.listeners;

import com.loupgarou.LoupGarouPlugin;
import com.loupgarou.game.GameManager;
import com.loupgarou.game.GamePhase;
import com.loupgarou.game.GameRuntime;
import com.loupgarou.game.LGGame;
import com.loupgarou.game.RoleType;
import com.loupgarou.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;

public class VoteListener implements Listener {

    private final LoupGarouPlugin plugin;

    public VoteListener(LoupGarouPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onVote(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Player target)) return;
        Player actor = event.getPlayer();
        if (!Items.isVoteStick(actor.getInventory().getItemInMainHand())) return;

        GameManager manager = plugin.getGameManager();
        LGGame game = manager.findRuntimeGameOf(actor.getUniqueId());
        if (game == null || !game.isRunning()) return;
        GameRuntime runtime = game.getRuntime();

        event.setCancelled(true);

        if (runtime.getPendingHunterShooter() != null && actor.getUniqueId().equals(runtime.getPendingHunterShooter())) {
            runtime.handleHunterShot(actor, target);
            return;
        }

        if (runtime.getPhase() == GamePhase.DAY) {
            runtime.handleDayVote(actor, target);
        } else if (runtime.getPhase() == GamePhase.NIGHT) {
            runtime.handleNightAction(actor, target);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getItem() == null) return;
        Player player = event.getPlayer();

        if (Items.isLeaveLobbyItem(event.getItem())) {
            event.setCancelled(true);
            GameManager manager = plugin.getGameManager();
            for (LGGame game : manager.getGames()) {
                if (manager.getLobby(game).contains(player.getUniqueId())) {
                    manager.leaveLobby(player, game);
                    player.sendMessage(Component.text("Tu as quitté le lobby.", NamedTextColor.GRAY));
                    return;
                }
            }
        } else if (Items.isLeaveSpectatorItem(event.getItem())) {
            event.setCancelled(true);
            if (plugin.getGameManager().getHub() != null) {
                player.teleport(plugin.getGameManager().getHub());
            }
            player.getInventory().clear();
            player.setGameMode(org.bukkit.GameMode.ADVENTURE);
            player.sendMessage(Component.text("Tu as quitté le mode spectateur.", NamedTextColor.GRAY));
        }
    }
}
