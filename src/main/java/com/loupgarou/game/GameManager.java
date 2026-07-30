package com.loupgarou.game;

import com.loupgarou.LoupGarouPlugin;
import com.loupgarou.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class GameManager {

    private final LoupGarouPlugin plugin;
    private final Map<String, LGGame> games = new LinkedHashMap<>();
    private final Map<String, Set<UUID>> lobbies = new HashMap<>();

    // sélections temporaires pos1/pos2 par joueur (avant /posconfirm)
    private final Map<UUID, Location> tempPos1 = new HashMap<>();
    private final Map<UUID, Location> tempPos2 = new HashMap<>();

    private Location hub;
    private final File gamesFolder;
    private final File hubFile;

    public GameManager(LoupGarouPlugin plugin) {
        this.plugin = plugin;
        this.gamesFolder = new File(plugin.getDataFolder(), "games");
        this.hubFile = new File(plugin.getDataFolder(), "hub.yml");
        if (!gamesFolder.exists()) gamesFolder.mkdirs();
        loadAll();
    }

    public Collection<LGGame> getGames() {
        return games.values();
    }

    public LGGame getGame(String name) {
        return games.get(name.toLowerCase());
    }

    public LGGame createGame(String name) {
        LGGame game = new LGGame(name);
        games.put(name.toLowerCase(), game);
        lobbies.put(name.toLowerCase(), new LinkedHashSet<>());
        save(game);
        return game;
    }

    public void deleteGame(String name) {
        LGGame game = games.remove(name.toLowerCase());
        lobbies.remove(name.toLowerCase());
        if (game != null) {
            File f = new File(gamesFolder, name.toLowerCase() + ".yml");
            if (f.exists()) f.delete();
        }
    }

    public void renameGame(String oldName, String newName) {
        LGGame game = games.remove(oldName.toLowerCase());
        if (game == null) return;
        File f = new File(gamesFolder, oldName.toLowerCase() + ".yml");
        if (f.exists()) f.delete();
        game.setName(newName);
        games.put(newName.toLowerCase(), game);
        Set<UUID> lobby = lobbies.remove(oldName.toLowerCase());
        lobbies.put(newName.toLowerCase(), lobby != null ? lobby : new LinkedHashSet<>());
        save(game);
    }

    public Set<UUID> getLobby(LGGame game) {
        return lobbies.computeIfAbsent(game.getName().toLowerCase(), k -> new LinkedHashSet<>());
    }

    public Location getHub() {
        return hub;
    }

    public void setHub(Location hub) {
        this.hub = hub;
        saveHub();
    }

    public void setTempPos1(UUID uuid, Location loc) {
        tempPos1.put(uuid, loc);
    }

    public void setTempPos2(UUID uuid, Location loc) {
        tempPos2.put(uuid, loc);
    }

    public Location getTempPos1(UUID uuid) {
        return tempPos1.get(uuid);
    }

    public Location getTempPos2(UUID uuid) {
        return tempPos2.get(uuid);
    }

    /** Un joueur rejoint un lobby depuis le GUI. Démarre la partie automatiquement si complète. */
    public boolean joinLobby(Player player, LGGame game) {
        if (game.getState() != GameState.AVAILABLE) return false;
        Set<UUID> lobby = getLobby(game);
        if (lobby.size() >= game.getMaxPlayers()) return false;

        lobby.add(player.getUniqueId());
        player.teleport(game.getLobby());
        player.setGameMode(GameMode.ADVENTURE);
        player.getInventory().clear();
        Items.giveLobbyLeaveItem(player);

        for (UUID uuid : lobby) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) {
                p.sendMessage(Component.text(player.getName() + " a rejoint (" + lobby.size() + "/" + game.getMaxPlayers() + ")", NamedTextColor.GREEN));
            }
        }

        if (lobby.size() >= game.getMaxPlayers()) {
            startGame(game);
        }
        return true;
    }

    public void leaveLobby(Player player, LGGame game) {
        Set<UUID> lobby = getLobby(game);
        lobby.remove(player.getUniqueId());
        if (hub != null) player.teleport(hub);
        player.getInventory().clear();
    }

    public void startGame(LGGame game) {
        Set<UUID> lobbyIds = getLobby(game);
        List<Player> players = new ArrayList<>();
        for (UUID uuid : lobbyIds) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) players.add(p);
        }
        lobbyIds.clear();

        GameRuntime runtime = new GameRuntime(plugin, game);
        game.setRuntime(runtime);
        game.recomputeAutoState();
        runtime.start(players);
    }

    /** Cherche la partie en cours dans laquelle se trouve ce joueur (participant ou spectateur). */
    public LGGame findRuntimeGameOf(UUID uuid) {
        for (LGGame g : games.values()) {
            if (g.isRunning()) {
                GameRuntime rt = g.getRuntime();
                if (rt.isParticipant(uuid) || rt.isSpectator(uuid)) return g;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------
    // Persistence YAML
    // ---------------------------------------------------------------

    public void save(LGGame game) {
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("name", game.getName());
        yml.set("guiSlot", game.getGuiSlot());
        yml.set("state", game.getState().name());
        writeLoc(yml, "pos1", game.getPos1());
        writeLoc(yml, "pos2", game.getPos2());
        writeLoc(yml, "lobby", game.getLobby());

        List<String> roleIds = new ArrayList<>();
        for (RoleType r : game.getRoles()) roleIds.add(r.getId());
        yml.set("roles", roleIds);

        List<Map<String, Object>> spawnList = new ArrayList<>();
        for (Location loc : game.getSpawns()) {
            spawnList.add(locToMap(loc));
        }
        yml.set("spawns", spawnList);

        try {
            yml.save(new File(gamesFolder, game.getName().toLowerCase() + ".yml"));
        } catch (IOException e) {
            plugin.getLogger().warning("Impossible de sauvegarder la map " + game.getName() + " : " + e.getMessage());
        }
    }

    public void saveAll() {
        for (LGGame g : games.values()) save(g);
        saveHub();
    }

    private void loadAll() {
        File[] files = gamesFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files != null) {
            for (File f : files) {
                YamlConfiguration yml = YamlConfiguration.loadConfiguration(f);
                String name = yml.getString("name", f.getName().replace(".yml", ""));
                LGGame game = new LGGame(name);
                game.setGuiSlot(yml.getInt("guiSlot", -1));
                try {
                    game.setState(GameState.valueOf(yml.getString("state", "INCOMPLETE")));
                } catch (IllegalArgumentException ignored) {}
                game.setPos1(readLoc(yml, "pos1"));
                game.setPos2(readLoc(yml, "pos2"));
                game.setLobby(readLoc(yml, "lobby"));

                for (String id : yml.getStringList("roles")) {
                    RoleType r = RoleType.fromId(id);
                    if (r != null) game.getRoles().add(r);
                }

                List<?> spawnList = yml.getList("spawns");
                if (spawnList != null) {
                    for (Object o : spawnList) {
                        if (o instanceof Map<?, ?> map) {
                            Location loc = mapToLoc(map);
                            if (loc != null) game.getSpawns().add(loc);
                        }
                    }
                }

                game.recomputeAutoState();
                games.put(name.toLowerCase(), game);
                lobbies.put(name.toLowerCase(), new LinkedHashSet<>());
            }
        }

        if (hubFile.exists()) {
            YamlConfiguration yml = YamlConfiguration.loadConfiguration(hubFile);
            hub = readLoc(yml, "hub");
        }
    }

    private void saveHub() {
        YamlConfiguration yml = new YamlConfiguration();
        writeLoc(yml, "hub", hub);
        try {
            yml.save(hubFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Impossible de sauvegarder le hub : " + e.getMessage());
        }
    }

    private void writeLoc(YamlConfiguration yml, String path, Location loc) {
        if (loc == null) return;
        yml.set(path + ".world", loc.getWorld().getName());
        yml.set(path + ".x", loc.getX());
        yml.set(path + ".y", loc.getY());
        yml.set(path + ".z", loc.getZ());
        yml.set(path + ".yaw", loc.getYaw());
        yml.set(path + ".pitch", loc.getPitch());
    }

    private Location readLoc(YamlConfiguration yml, String path) {
        if (!yml.contains(path + ".world")) return null;
        World world = Bukkit.getWorld(yml.getString(path + ".world"));
        if (world == null) return null;
        return new Location(world,
                yml.getDouble(path + ".x"),
                yml.getDouble(path + ".y"),
                yml.getDouble(path + ".z"),
                (float) yml.getDouble(path + ".yaw"),
                (float) yml.getDouble(path + ".pitch"));
    }

    private Map<String, Object> locToMap(Location loc) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("world", loc.getWorld().getName());
        map.put("x", loc.getX());
        map.put("y", loc.getY());
        map.put("z", loc.getZ());
        map.put("yaw", (double) loc.getYaw());
        map.put("pitch", (double) loc.getPitch());
        return map;
    }

    private Location mapToLoc(Map<?, ?> map) {
        World world = Bukkit.getWorld(String.valueOf(map.get("world")));
        if (world == null) return null;
        double x = ((Number) map.get("x")).doubleValue();
        double y = ((Number) map.get("y")).doubleValue();
        double z = ((Number) map.get("z")).doubleValue();
        float yaw = map.get("yaw") != null ? ((Number) map.get("yaw")).floatValue() : 0f;
        float pitch = map.get("pitch") != null ? ((Number) map.get("pitch")).floatValue() : 0f;
        return new Location(world, x, y, z, yaw, pitch);
    }
}
