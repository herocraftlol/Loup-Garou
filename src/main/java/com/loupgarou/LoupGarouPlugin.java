package com.loupgarou;

import com.loupgarou.commands.LGCommand;
import com.loupgarou.game.GameManager;
import com.loupgarou.game.GameRuntime;
import com.loupgarou.game.LGGame;
import com.loupgarou.listeners.ChatListener;
import com.loupgarou.listeners.GuiListener;
import com.loupgarou.listeners.PlayerListener;
import com.loupgarou.listeners.VoteListener;
import com.loupgarou.util.Items;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Map;
import java.util.UUID;

public class LoupGarouPlugin extends JavaPlugin {

    private GameManager gameManager;
    private static final long INACTIVITY_LIMIT_MS = 5 * 60 * 1000L;

    @Override
    public void onEnable() {
        Items.init(this);
        this.gameManager = new GameManager(this);

        getCommand("lg").setExecutor(new LGCommand(this));
        getCommand("lg").setTabCompleter(new LGCommand(this));

        getServer().getPluginManager().registerEvents(new GuiListener(this), this);
        getServer().getPluginManager().registerEvents(new VoteListener(this), this);
        getServer().getPluginManager().registerEvents(new ChatListener(this), this);
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);

        // Vérification d'inactivité toutes les 20 secondes
        getServer().getScheduler().runTaskTimer(this, this::checkInactivity, 20L * 20L, 20L * 20L);

        getLogger().info("LoupGarou activé.");
    }

    @Override
    public void onDisable() {
        if (gameManager != null) gameManager.saveAll();
        getLogger().info("LoupGarou désactivé.");
    }

    public GameManager getGameManager() {
        return gameManager;
    }

    private void checkInactivity() {
        long now = System.currentTimeMillis();
        for (LGGame game : gameManager.getGames()) {
            if (!game.isRunning()) continue;
            GameRuntime runtime = game.getRuntime();
            for (Map.Entry<UUID, Long> entry : Map.copyOf(runtime.getLastActivity()).entrySet()) {
                if (!runtime.isAlive(entry.getKey())) continue;
                if (now - entry.getValue() > INACTIVITY_LIMIT_MS) {
                    Player p = getServer().getPlayer(entry.getKey());
                    if (p != null) {
                        runtime.handlePlayerLeaveGame(entry.getKey());
                    }
                }
            }
        }
    }
}
