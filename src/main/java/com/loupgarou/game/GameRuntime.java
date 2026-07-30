package com.loupgarou.game;

import com.loupgarou.LoupGarouPlugin;
import com.loupgarou.util.Items;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.*;

/**
 * Représente une partie EN COURS (du lancement jusqu'à la fin).
 * Gère : distribution des rôles, ordre de réveil nocturne, votes de jour,
 * mort/élimination, condition de victoire, spectateurs.
 */
public class GameRuntime {

    private final LoupGarouPlugin plugin;
    private final LGGame game;

    private GamePhase phase = GamePhase.LOBBY;
    private int dayNumber = 0;

    private final Map<UUID, RoleType> roles = new HashMap<>();
    private final Set<UUID> alive = new LinkedHashSet<>();
    private final Set<UUID> deathSpectators = new HashSet<>(); // morts pendant la partie -> spectateurs
    private final Set<UUID> externalSpectators = new HashSet<>(); // rejoints en spectateur direct

    private final Map<UUID, Long> lastActivity = new HashMap<>();

    // Ordre de réveil traditionnel. Cupidon uniquement nuit 1.
    private final List<RoleType> nightOrder = Arrays.asList(
            RoleType.CUPIDON, RoleType.VOYANTE, RoleType.LOUP_GAROU, RoleType.SORCIERE, RoleType.SALVATEUR
    );
    private int nightStepIndex = -1;
    private final Map<UUID, UUID> nightVotes = new HashMap<>(); // votant -> cible (loups-garous)
    private UUID lastNightWolfTarget;
    private UUID lastSalvateurProtect;
    private UUID pendingSalvateurProtect;

    private boolean witchHealUsed = false;
    private boolean witchPoisonUsed = false;

    private final Map<UUID, UUID> lovers = new HashMap<>(); // relation symétrique cupidon

    private final Map<UUID, UUID> dayVotes = new HashMap<>(); // votant -> cible

    private UUID pendingHunterShooter; // chasseur qui doit tirer avant de mourir réellement

    private BukkitTask phaseTimer;

    public GameRuntime(LoupGarouPlugin plugin, LGGame game) {
        this.plugin = plugin;
        this.game = game;
    }

    public LGGame getGame() {
        return game;
    }

    public GamePhase getPhase() {
        return phase;
    }

    public int getDayNumber() {
        return dayNumber;
    }

    public Map<UUID, RoleType> getRoles() {
        return roles;
    }

    public Set<UUID> getAlive() {
        return alive;
    }

    public boolean isAlive(UUID uuid) {
        return alive.contains(uuid);
    }

    public boolean isSpectator(UUID uuid) {
        return deathSpectators.contains(uuid) || externalSpectators.contains(uuid);
    }

    public boolean isParticipant(UUID uuid) {
        return roles.containsKey(uuid);
    }

    public void addExternalSpectator(Player p) {
        externalSpectators.add(p.getUniqueId());
        p.teleport(game.getLobby() != null ? game.getLobby() : p.getLocation());
        p.setGameMode(GameMode.SPECTATOR);
        Items.giveSpectatorLeaveItem(p);
        broadcast(Component.text(p.getName() + " rejoint en spectateur.", NamedTextColor.GRAY));
    }

    public void touch(UUID uuid) {
        lastActivity.put(uuid, System.currentTimeMillis());
    }

    public Map<UUID, Long> getLastActivity() {
        return lastActivity;
    }

    // ---------------------------------------------------------------
    // Démarrage
    // ---------------------------------------------------------------

    public void start(Collection<Player> lobbyPlayers) {
        List<Player> players = new ArrayList<>(lobbyPlayers);
        List<RoleType> pool = new ArrayList<>(game.getRoles());
        Collections.shuffle(pool);
        Collections.shuffle(players);

        List<Location> spawnPool = new ArrayList<>(game.getSpawns());
        Collections.shuffle(spawnPool);

        for (int i = 0; i < players.size() && i < pool.size(); i++) {
            Player p = players.get(i);
            RoleType r = pool.get(i);
            roles.put(p.getUniqueId(), r);
            alive.add(p.getUniqueId());
            touch(p.getUniqueId());

            Location spawn = i < spawnPool.size() ? spawnPool.get(i) : game.getLobby();
            p.teleport(spawn);
            p.setGameMode(GameMode.ADVENTURE);
            p.getInventory().clear();

            p.sendMessage(Component.text("Ton rôle est : ", NamedTextColor.GOLD)
                    .append(Component.text(r.getId(), NamedTextColor.RED)));
            p.sendMessage(Component.text(r.getDescription(), NamedTextColor.GRAY));
        }

        game.setState(GameState.OCCUPIED);
        broadcast(Component.text("La partie commence ! " + players.size() + " joueurs, " + countWolves() + " loup(s)-garou(s).", NamedTextColor.DARK_RED));
        startNight();
    }

    private long countWolves() {
        return roles.values().stream().filter(RoleType::isWerewolf).count();
    }

    // ---------------------------------------------------------------
    // Nuit
    // ---------------------------------------------------------------

    private void startNight() {
        phase = GamePhase.NIGHT;
        dayNumber++;
        nightStepIndex = -1;
        nightVotes.clear();
        pendingSalvateurProtect = null;

        broadcast(Component.text("La nuit tombe sur le village...", NamedTextColor.DARK_BLUE));
        clearAllSticks();
        nextNightStep();
    }

    private void nextNightStep() {
        nightStepIndex++;
        if (nightStepIndex >= nightOrder.size()) {
            resolveNight();
            return;
        }
        RoleType current = nightOrder.get(nightStepIndex);

        if (current == RoleType.CUPIDON && dayNumber != 1) {
            nextNightStep();
            return;
        }

        List<Player> wakers = alivePlayersWithRole(current);
        if (wakers.isEmpty()) {
            nextNightStep();
            return;
        }

        broadcast(Component.text("(Les autres joueurs dorment...)", NamedTextColor.DARK_GRAY));
        for (Player p : wakers) {
            p.sendMessage(Component.text("Réveille-toi, c'est ton tour (" + current.getId() + ").", NamedTextColor.YELLOW));
            switch (current) {
                case LOUP_GAROU, VOYANTE, SORCIERE, SALVATEUR, CUPIDON -> Items.giveVoteStick(p);
            }
            if (current == RoleType.SORCIERE) {
                Player target = lastNightWolfTarget != null ? Bukkit.getPlayer(lastNightWolfTarget) : null;
                if (target != null) {
                    p.sendMessage(Component.text("Les loups ont désigné : " + target.getName(), NamedTextColor.RED));
                    p.sendMessage(Component.text("Clique sur cette même personne pour la SOIGNER, ou sur une autre pour l'EMPOISONNER.", NamedTextColor.GRAY));
                } else {
                    p.sendMessage(Component.text("Personne n'a été désigné cette nuit.", NamedTextColor.GRAY));
                }
            }
        }

        // Timeout de 30s pour cette étape de nuit si personne n'agit
        phaseTimer = Bukkit.getScheduler().runTaskLater(plugin, this::forceAdvanceNightStep, 30 * 20L);
    }

    private void forceAdvanceNightStep() {
        clearAllSticks();
        applyCurrentNightStepResult();
        nextNightStep();
    }

    /** Appelé par le VoteListener quand un joueur clique sur un autre avec le bâton de vote, la nuit. */
    public void handleNightAction(Player actor, Player target) {
        if (phase != GamePhase.NIGHT || nightStepIndex < 0 || nightStepIndex >= nightOrder.size()) return;
        RoleType current = nightOrder.get(nightStepIndex);
        RoleType actorRole = roles.get(actor.getUniqueId());
        if (actorRole != current) return;
        if (!alive.contains(actor.getUniqueId())) return;

        switch (current) {
            case LOUP_GAROU -> {
                nightVotes.put(actor.getUniqueId(), target.getUniqueId());
                actor.sendMessage(Component.text("Vote enregistré : " + target.getName(), NamedTextColor.RED));
                List<Player> wolves = alivePlayersWithRole(RoleType.LOUP_GAROU);
                boolean allVoted = wolves.stream().allMatch(w -> nightVotes.containsKey(w.getUniqueId()));
                if (allVoted) {
                    if (phaseTimer != null) phaseTimer.cancel();
                    clearAllSticks();
                    applyCurrentNightStepResult();
                    nextNightStep();
                }
            }
            case VOYANTE -> {
                RoleType seen = roles.get(target.getUniqueId());
                actor.sendMessage(Component.text(target.getName() + " est : " + (seen != null ? seen.getId() : "inconnu"), NamedTextColor.LIGHT_PURPLE));
                if (phaseTimer != null) phaseTimer.cancel();
                clearAllSticks();
                nextNightStep();
            }
            case SORCIERE -> {
                if (target.getUniqueId().equals(lastNightWolfTarget) && !witchHealUsed) {
                    witchHealUsed = true;
                    lastNightWolfTarget = null; // soigné : plus de victime des loups cette nuit
                    actor.sendMessage(Component.text("Tu as soigné " + target.getName(), NamedTextColor.GREEN));
                } else if (!witchPoisonUsed) {
                    witchPoisonUsed = true;
                    nightVotes.put(UUID.fromString("00000000-0000-0000-0000-000000000000"), target.getUniqueId()); // marqueur poison
                    actor.sendMessage(Component.text("Tu as empoisonné " + target.getName(), NamedTextColor.DARK_GREEN));
                } else {
                    actor.sendMessage(Component.text("Tu n'as plus de potion disponible.", NamedTextColor.GRAY));
                }
                if (phaseTimer != null) phaseTimer.cancel();
                clearAllSticks();
                nextNightStep();
            }
            case SALVATEUR -> {
                if (target.getUniqueId().equals(lastSalvateurProtect)) {
                    actor.sendMessage(Component.text("Tu ne peux pas protéger la même personne deux nuits de suite.", NamedTextColor.GRAY));
                    return;
                }
                pendingSalvateurProtect = target.getUniqueId();
                actor.sendMessage(Component.text("Tu protèges " + target.getName() + " cette nuit.", NamedTextColor.AQUA));
                if (phaseTimer != null) phaseTimer.cancel();
                clearAllSticks();
                nextNightStep();
            }
            case CUPIDON -> {
                if (pendingCupidFirst == null) {
                    pendingCupidFirst = target.getUniqueId();
                    actor.sendMessage(Component.text("Premier amoureux : " + target.getName() + ". Choisis le second.", NamedTextColor.LIGHT_PURPLE));
                } else {
                    UUID a = pendingCupidFirst;
                    UUID b = target.getUniqueId();
                    lovers.put(a, b);
                    lovers.put(b, a);
                    pendingCupidFirst = null;
                    actor.sendMessage(Component.text("Le couple est formé !", NamedTextColor.LIGHT_PURPLE));
                    if (phaseTimer != null) phaseTimer.cancel();
                    clearAllSticks();
                    nextNightStep();
                }
            }
            default -> {}
        }
    }

    private UUID pendingCupidFirst;

    private void applyCurrentNightStepResult() {
        // Sécurité : si l'étape loup-garou expire sans vote unanime, on prend le plus voté.
        if (nightStepIndex >= 0 && nightStepIndex < nightOrder.size() && nightOrder.get(nightStepIndex) == RoleType.LOUP_GAROU) {
            Map<UUID, Long> counts = new HashMap<>();
            for (UUID target : nightVotes.values()) counts.merge(target, 1L, Long::sum);
            lastNightWolfTarget = counts.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey)
                    .orElse(null);
        }
    }

    private void resolveNight() {
        List<UUID> toKill = new ArrayList<>();

        if (lastNightWolfTarget != null && !lastNightWolfTarget.equals(pendingSalvateurProtect)) {
            toKill.add(lastNightWolfTarget);
        }
        UUID poisoned = nightVotes.get(UUID.fromString("00000000-0000-0000-0000-000000000000"));
        if (poisoned != null && !toKill.contains(poisoned)) {
            toKill.add(poisoned);
        }

        lastSalvateurProtect = pendingSalvateurProtect;
        lastNightWolfTarget = null;

        broadcast(Component.text("Le village se réveille...", NamedTextColor.GOLD));
        if (toKill.isEmpty()) {
            broadcast(Component.text("Personne n'est mort cette nuit.", NamedTextColor.GREEN));
        } else {
            for (UUID u : new ArrayList<>(toKill)) {
                killPlayer(u, "est mort(e) dans la nuit");
            }
        }

        if (checkWinCondition()) return;
        startDay();
    }

    // ---------------------------------------------------------------
    // Jour
    // ---------------------------------------------------------------

    private void startDay() {
        phase = GamePhase.DAY;
        dayVotes.clear();
        clearAllSticks();
        broadcast(Component.text("Le jour se lève, débattez pendant 5 minutes puis votez avec votre bâton !", NamedTextColor.YELLOW));
        for (Player p : aliveOnlinePlayers()) {
            Items.giveVoteStick(p);
        }
        phaseTimer = Bukkit.getScheduler().runTaskLater(plugin, this::concludeDayVote, Duration.ofMinutes(5).toSeconds() * 20L);
    }

    /** Appelé par le VoteListener quand un joueur clique sur un autre le jour. */
    public void handleDayVote(Player actor, Player target) {
        if (phase != GamePhase.DAY) return;
        if (!alive.contains(actor.getUniqueId()) || !alive.contains(target.getUniqueId())) return;

        dayVotes.put(actor.getUniqueId(), target.getUniqueId());
        broadcast(Component.text(actor.getName() + " vote contre " + target.getName(), NamedTextColor.GRAY));

        boolean allVoted = aliveOnlinePlayers().stream().allMatch(p -> dayVotes.containsKey(p.getUniqueId()));
        if (allVoted) {
            if (phaseTimer != null) phaseTimer.cancel();
            concludeDayVote();
        }
    }

    private void concludeDayVote() {
        clearAllSticks();
        Map<UUID, Long> counts = new HashMap<>();
        for (UUID target : dayVotes.values()) counts.merge(target, 1L, Long::sum);

        UUID eliminated = counts.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse(null);

        if (eliminated == null) {
            broadcast(Component.text("Aucun vote, personne n'est éliminé.", NamedTextColor.GRAY));
        } else {
            RoleType role = roles.get(eliminated);
            Player elimPlayer = Bukkit.getPlayer(eliminated);
            if (role == RoleType.CHASSEUR && elimPlayer != null) {
                pendingHunterShooter = eliminated;
                broadcast(Component.text(elimPlayer.getName() + " était le CHASSEUR ! Il peut tirer une dernière fois.", NamedTextColor.RED));
                Items.giveVoteStick(elimPlayer);
                // On attend son tir (handleHunterShot) avant de continuer.
                return;
            }
            killPlayer(eliminated, "a été éliminé(e) par le village");
        }

        if (checkWinCondition()) return;
        startNight();
    }

    /** Le chasseur tire sur sa cible avant de mourir. */
    public void handleHunterShot(Player hunter, Player target) {
        if (pendingHunterShooter == null || !hunter.getUniqueId().equals(pendingHunterShooter)) return;
        pendingHunterShooter = null;
        clearAllSticks();
        killPlayer(hunter.getUniqueId(), "était le chasseur et est mort");
        killPlayer(target.getUniqueId(), "a été abattu(e) par le chasseur");

        if (checkWinCondition()) return;
        startNight();
    }

    // ---------------------------------------------------------------
    // Mort / élimination
    // ---------------------------------------------------------------

    public void killPlayer(UUID uuid, String reason) {
        if (!alive.remove(uuid)) return;
        deathSpectators.add(uuid);
        RoleType role = roles.get(uuid);
        Player p = Bukkit.getPlayer(uuid);
        String name = p != null ? p.getName() : uuid.toString();

        broadcast(Component.text(name + " " + reason + " ! Il/elle était " + (role != null ? role.getId() : "?"), NamedTextColor.RED));

        if (p != null) {
            p.getWorld().strikeLightningEffect(p.getLocation());
            p.setGameMode(GameMode.SPECTATOR);
            Items.giveSpectatorLeaveItem(p);
        }

        // Amoureux : si l'un meurt, l'autre meurt de chagrin.
        UUID lover = lovers.get(uuid);
        if (lover != null && alive.contains(lover)) {
            killPlayer(lover, "meurt de chagrin pour son amoureux");
        }
    }

    // ---------------------------------------------------------------
    // Victoire
    // ---------------------------------------------------------------

    private boolean checkWinCondition() {
        long wolves = alive.stream().filter(u -> roles.get(u) == RoleType.LOUP_GAROU).count();
        long villagers = alive.size() - wolves;

        if (wolves == 0) {
            endGame(false);
            return true;
        }
        if (wolves >= villagers) {
            endGame(true);
            return true;
        }
        return false;
    }

    private void endGame(boolean wolvesWin) {
        phase = GamePhase.ENDED;
        clearAllSticks();
        broadcast(Component.text(wolvesWin ? "Les LOUPS-GAROUS ont gagné !" : "Le VILLAGE a gagné !", NamedTextColor.GOLD));

        for (UUID uuid : roles.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;
            RoleType r = roles.get(uuid);
            boolean won = (r == RoleType.LOUP_GAROU) == wolvesWin;
            p.showTitle(Title.title(
                    won ? Component.text("VICTOIRE", NamedTextColor.GREEN) : Component.text("DÉFAITE", NamedTextColor.RED),
                    Component.empty()
            ));
            p.setGameMode(GameMode.SPECTATOR);
            spawnFireworks(p.getLocation());
        }

        Bukkit.getScheduler().runTaskLater(plugin, this::teardown, 10 * 20L);
    }

    private void spawnFireworks(Location loc) {
        Firework fw = loc.getWorld().spawn(loc, Firework.class);
        FireworkMeta meta = fw.getFireworkMeta();
        meta.addEffect(FireworkEffect.builder().withColor(org.bukkit.Color.YELLOW, org.bukkit.Color.RED).withFlicker().withTrail().build());
        meta.setPower(1);
        fw.setFireworkMeta(meta);
    }

    private void teardown() {
        Location hub = plugin.getGameManager().getHub();
        for (UUID uuid : new HashSet<>(roles.keySet())) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;
            p.getInventory().clear();
            p.setGameMode(GameMode.ADVENTURE);
            if (hub != null) p.teleport(hub);
        }
        for (UUID uuid : new HashSet<>(externalSpectators)) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;
            p.getInventory().clear();
            p.setGameMode(GameMode.ADVENTURE);
            if (hub != null) p.teleport(hub);
        }
        game.setRuntime(null);
        game.recomputeAutoState();
    }

    // ---------------------------------------------------------------
    // Utilitaires
    // ---------------------------------------------------------------

    private List<Player> alivePlayersWithRole(RoleType type) {
        List<Player> list = new ArrayList<>();
        for (UUID uuid : alive) {
            if (roles.get(uuid) == type) {
                Player p = Bukkit.getPlayer(uuid);
                if (p != null) list.add(p);
            }
        }
        return list;
    }

    private List<Player> aliveOnlinePlayers() {
        List<Player> list = new ArrayList<>();
        for (UUID uuid : alive) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) list.add(p);
        }
        return list;
    }

    private void clearAllSticks() {
        for (UUID uuid : roles.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) Items.removeVoteStick(p);
        }
    }

    public void broadcast(Component message) {
        for (UUID uuid : roles.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) p.sendMessage(message);
        }
        for (UUID uuid : externalSpectators) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) p.sendMessage(message);
        }
        for (UUID uuid : deathSpectators) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null) p.sendMessage(message);
        }
    }

    /** Gestion d'une déconnexion ou d'une inactivité prolongée : mort instantanée. */
    public void handlePlayerLeaveGame(UUID uuid) {
        if (phase == GamePhase.LOBBY) return;
        if (alive.contains(uuid)) {
            killPlayer(uuid, "s'est déconnecté(e) / était inactif(ve)");
            if (!checkWinCondition()) {
                // Si c'était son tour de nuit ou de vote, on force la suite.
            }
        }
    }

    public UUID getPendingHunterShooter() {
        return pendingHunterShooter;
    }

    public boolean isNightVoteStep(RoleType type) {
        return phase == GamePhase.NIGHT && nightStepIndex >= 0 && nightStepIndex < nightOrder.size()
                && nightOrder.get(nightStepIndex) == type;
    }
}
