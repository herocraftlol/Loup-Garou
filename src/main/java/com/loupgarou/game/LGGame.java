package com.loupgarou.game;

import org.bukkit.Location;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.List;

/**
 * Représente la configuration statique + l'état runtime d'une partie/map de Loup Garou.
 * La logique de déroulement (nuit/jour/votes) est gérée par GameRuntime (créé au démarrage).
 */
public class LGGame {

    private String name;
    private Location pos1;
    private Location pos2;
    private Location lobby;
    private final List<Location> spawns = new ArrayList<>();
    private final List<RoleType> roles = new ArrayList<>();
    private GameState state = GameState.INCOMPLETE;
    private int guiSlot = -1; // -1 = position automatique

    private GameRuntime runtime; // non-null uniquement quand la partie tourne

    public LGGame(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Location getPos1() {
        return pos1;
    }

    public void setPos1(Location pos1) {
        this.pos1 = pos1;
    }

    public Location getPos2() {
        return pos2;
    }

    public void setPos2(Location pos2) {
        this.pos2 = pos2;
    }

    public Location getLobby() {
        return lobby;
    }

    public void setLobby(Location lobby) {
        this.lobby = lobby;
    }

    public List<Location> getSpawns() {
        return spawns;
    }

    public List<RoleType> getRoles() {
        return roles;
    }

    public int getMaxPlayers() {
        return roles.size();
    }

    public GameState getState() {
        return state;
    }

    public void setState(GameState state) {
        this.state = state;
    }

    public int getGuiSlot() {
        return guiSlot;
    }

    public void setGuiSlot(int guiSlot) {
        this.guiSlot = guiSlot;
    }

    public GameRuntime getRuntime() {
        return runtime;
    }

    public void setRuntime(GameRuntime runtime) {
        this.runtime = runtime;
    }

    public boolean isRunning() {
        return runtime != null;
    }

    /** Une map est "complète" si elle a une zone, un lobby, et au moins 6 rôles (donc au moins 6 joueurs). */
    public boolean isConfigComplete() {
        return pos1 != null && pos2 != null && lobby != null && roles.size() >= 6 && spawns.size() >= roles.size();
    }

    public void recomputeAutoState() {
        if (state == GameState.MAINTENANCE) return; // ne pas écraser un état manuel
        if (isRunning()) {
            state = GameState.OCCUPIED;
        } else if (!isConfigComplete()) {
            state = GameState.INCOMPLETE;
        } else {
            state = GameState.AVAILABLE;
        }
    }

    public boolean isInZone(Location loc) {
        if (pos1 == null || pos2 == null || loc == null) return false;
        if (loc.getWorld() == null || pos1.getWorld() == null) return false;
        if (!loc.getWorld().equals(pos1.getWorld())) return false;
        BoundingBox box = BoundingBox.of(pos1, pos2);
        return box.contains(loc.getX(), loc.getY(), loc.getZ());
    }
}
