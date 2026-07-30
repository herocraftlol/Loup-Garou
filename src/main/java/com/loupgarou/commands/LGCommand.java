package com.loupgarou.commands;

import com.loupgarou.LoupGarouPlugin;
import com.loupgarou.game.*;
import com.loupgarou.gui.GameGui;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;
import java.util.stream.Collectors;

public class LGCommand implements CommandExecutor, TabCompleter {

    private static final Set<String> GLOBAL_SUBCOMMANDS = Set.of(
            "create", "gui", "hub", "leave", "rename", "delete", "roleinfo"
    );
    private static final Set<String> MAP_SUBCOMMANDS = Set.of(
            "pos1", "pos2", "posconfirm", "role", "lobby", "spawn", "info", "maintenance", "spectate"
    );

    private final LoupGarouPlugin plugin;

    public LGCommand(LoupGarouPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(Component.text("Utilise /lg create, /lg gui, /lg roleinfo, ou /lg <map> pos1/pos2/posconfirm/role/lobby/spawn/info", NamedTextColor.YELLOW));
            return true;
        }

        String sub = args[0].toLowerCase();

        if (GLOBAL_SUBCOMMANDS.contains(sub)) {
            return handleGlobal(sender, sub, args);
        }

        // Sinon, args[0] est un nom de map
        LGGame game = plugin.getGameManager().getGame(args[0]);
        if (game == null) {
            sender.sendMessage(Component.text("Map inconnue : " + args[0], NamedTextColor.RED));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(Component.text("Utilise /lg " + game.getName() + " pos1/pos2/posconfirm/role/lobby/spawn/info/maintenance", NamedTextColor.YELLOW));
            return true;
        }
        return handleMapSub(sender, game, args[1].toLowerCase(), args);
    }

    // -----------------------------------------------------------
    // Sous-commandes globales
    // -----------------------------------------------------------

    private boolean handleGlobal(CommandSender sender, String sub, String[] args) {
        GameManager manager = plugin.getGameManager();

        switch (sub) {
            case "create" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage : /lg create <nom>", NamedTextColor.RED));
                    return true;
                }
                String name = args[1];
                if (manager.getGame(name) != null) {
                    sender.sendMessage(Component.text("Une map avec ce nom existe déjà.", NamedTextColor.RED));
                    return true;
                }
                manager.createGame(name);
                sender.sendMessage(Component.text("Map '" + name + "' créée. Configure-la avec pos1/pos2/posconfirm, role, lobby, spawn.", NamedTextColor.GREEN));
                return true;
            }
            case "gui" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Commande réservée aux joueurs.", NamedTextColor.RED));
                    return true;
                }
                if (args.length >= 2 && args[1].equalsIgnoreCase("slot")) {
                    return handleGuiSlot(sender, args);
                }
                player.openInventory(GameGui.build(manager));
                return true;
            }
            case "hub" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Commande réservée aux joueurs.", NamedTextColor.RED));
                    return true;
                }
                manager.setHub(player.getLocation());
                sender.sendMessage(Component.text("Hub défini à ta position.", NamedTextColor.GREEN));
                return true;
            }
            case "leave" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("Commande réservée aux joueurs.", NamedTextColor.RED));
                    return true;
                }
                LGGame game = manager.findRuntimeGameOf(player.getUniqueId());
                if (game == null) {
                    sender.sendMessage(Component.text("Tu n'es dans aucune partie.", NamedTextColor.RED));
                    return true;
                }
                // Admin leave : ne plus être inclus, sans téléportation.
                game.getRuntime().getRoles().remove(player.getUniqueId());
                game.getRuntime().getAlive().remove(player.getUniqueId());
                sender.sendMessage(Component.text("Tu as quitté la partie '" + game.getName() + "' (mode admin, sans téléportation).", NamedTextColor.GREEN));
                return true;
            }
            case "rename" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage : /lg rename <ancien nom> <nouveau nom>", NamedTextColor.RED));
                    return true;
                }
                LGGame game = manager.getGame(args[1]);
                if (game == null) {
                    sender.sendMessage(Component.text("Map inconnue : " + args[1], NamedTextColor.RED));
                    return true;
                }
                manager.renameGame(args[1], args[2]);
                sender.sendMessage(Component.text("Map renommée en '" + args[2] + "'.", NamedTextColor.GREEN));
                return true;
            }
            case "delete" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage : /lg delete <nom>", NamedTextColor.RED));
                    return true;
                }
                LGGame game = manager.getGame(args[1]);
                if (game == null) {
                    sender.sendMessage(Component.text("Map inconnue : " + args[1], NamedTextColor.RED));
                    return true;
                }
                manager.deleteGame(args[1]);
                sender.sendMessage(Component.text("Map '" + args[1] + "' supprimée.", NamedTextColor.GREEN));
                return true;
            }
            case "roleinfo" -> {
                if (args.length < 2) {
                    sender.sendMessage(Component.text("Usage : /lg roleinfo <role1> <role2> ...", NamedTextColor.RED));
                    return true;
                }
                for (int i = 1; i < args.length; i++) {
                    RoleType r = RoleType.fromId(args[i]);
                    if (r == null) {
                        sender.sendMessage(Component.text("Rôle inconnu : " + args[i], NamedTextColor.RED));
                        continue;
                    }
                    sender.sendMessage(Component.text(r.getId() + " : ", NamedTextColor.GOLD)
                            .append(Component.text(r.getDescription(), NamedTextColor.GRAY)));
                }
                return true;
            }
        }
        return true;
    }

    private boolean handleGuiSlot(CommandSender sender, String[] args) {
        GameManager manager = plugin.getGameManager();
        List<LGGame> games = new ArrayList<>(manager.getGames());
        int[] slots;
        try {
            slots = Arrays.stream(args, 2, args.length).mapToInt(Integer::parseInt).toArray();
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("Les slots doivent être des nombres entre 0 et 53.", NamedTextColor.RED));
            return true;
        }
        for (int i = 0; i < slots.length && i < games.size(); i++) {
            if (slots[i] < 0 || slots[i] > 53) continue;
            games.get(i).setGuiSlot(slots[i]);
            manager.save(games.get(i));
        }
        sender.sendMessage(Component.text("Positions du GUI mises à jour.", NamedTextColor.GREEN));
        return true;
    }

    // -----------------------------------------------------------
    // Sous-commandes propres à une map
    // -----------------------------------------------------------

    private boolean handleMapSub(CommandSender sender, LGGame game, String sub, String[] args) {
        GameManager manager = plugin.getGameManager();

        if (!(sender instanceof Player player) && !sub.equals("info")) {
            sender.sendMessage(Component.text("Commande réservée aux joueurs.", NamedTextColor.RED));
            return true;
        }

        switch (sub) {
            case "pos1" -> {
                Player player = (Player) sender;
                manager.setTempPos1(player.getUniqueId(), player.getLocation());
                sender.sendMessage(Component.text("Position 1 enregistrée pour '" + game.getName() + "'.", NamedTextColor.GREEN));
                return true;
            }
            case "pos2" -> {
                Player player = (Player) sender;
                manager.setTempPos2(player.getUniqueId(), player.getLocation());
                sender.sendMessage(Component.text("Position 2 enregistrée pour '" + game.getName() + "'.", NamedTextColor.GREEN));
                return true;
            }
            case "posconfirm" -> {
                Player player = (Player) sender;
                var p1 = manager.getTempPos1(player.getUniqueId());
                var p2 = manager.getTempPos2(player.getUniqueId());
                if (p1 == null || p2 == null) {
                    sender.sendMessage(Component.text("Définis d'abord pos1 et pos2.", NamedTextColor.RED));
                    return true;
                }
                game.setPos1(p1);
                game.setPos2(p2);
                game.recomputeAutoState();
                manager.save(game);
                sender.sendMessage(Component.text("Zone de jeu confirmée pour '" + game.getName() + "'.", NamedTextColor.GREEN));
                return true;
            }
            case "role" -> {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage : /lg " + game.getName() + " role <role1> <role2> ... (min. 6)", NamedTextColor.RED));
                    return true;
                }
                List<RoleType> roles = new ArrayList<>();
                for (int i = 2; i < args.length; i++) {
                    RoleType r = RoleType.fromId(args[i]);
                    if (r == null) {
                        sender.sendMessage(Component.text("Rôle inconnu : " + args[i], NamedTextColor.RED));
                        return true;
                    }
                    roles.add(r);
                }
                if (roles.size() < 6) {
                    sender.sendMessage(Component.text("Il faut sélectionner au moins 6 rôles.", NamedTextColor.RED));
                    return true;
                }
                if (roles.stream().noneMatch(RoleType::isWerewolf)) {
                    sender.sendMessage(Component.text("Il faut au moins un loup-garou dans la liste.", NamedTextColor.RED));
                    return true;
                }
                game.getRoles().clear();
                game.getRoles().addAll(roles);
                game.recomputeAutoState();
                manager.save(game);
                sender.sendMessage(Component.text("Rôles définis (" + roles.size() + " joueurs max) pour '" + game.getName() + "'.", NamedTextColor.GREEN));
                return true;
            }
            case "lobby" -> {
                Player player = (Player) sender;
                game.setLobby(player.getLocation());
                game.recomputeAutoState();
                manager.save(game);
                sender.sendMessage(Component.text("Lobby défini pour '" + game.getName() + "'.", NamedTextColor.GREEN));
                return true;
            }
            case "spawn" -> {
                Player player = (Player) sender;
                game.getSpawns().add(player.getLocation());
                game.recomputeAutoState();
                manager.save(game);
                sender.sendMessage(Component.text("Spawn n°" + game.getSpawns().size() + " ajouté pour '" + game.getName() + "'.", NamedTextColor.GREEN));
                return true;
            }
            case "maintenance" -> {
                if (game.getState() == GameState.MAINTENANCE) {
                    game.setState(GameState.AVAILABLE);
                    game.recomputeAutoState();
                    sender.sendMessage(Component.text("Maintenance désactivée pour '" + game.getName() + "'.", NamedTextColor.GREEN));
                } else {
                    game.setState(GameState.MAINTENANCE);
                    sender.sendMessage(Component.text("Maintenance activée pour '" + game.getName() + "'.", NamedTextColor.GREEN));
                }
                manager.save(game);
                return true;
            }
            case "spectate" -> {
                Player player = (Player) sender;
                if (!game.isRunning()) {
                    sender.sendMessage(Component.text("Cette partie n'est pas en cours.", NamedTextColor.RED));
                    return true;
                }
                game.getRuntime().addExternalSpectator(player);
                sender.sendMessage(Component.text("Tu regardes la partie '" + game.getName() + "' en spectateur.", NamedTextColor.GREEN));
                return true;
            }
            case "info" -> {
                sender.sendMessage(Component.text("=== " + game.getName() + " ===", NamedTextColor.GOLD));
                sender.sendMessage(Component.text("État : " + game.getState(), NamedTextColor.GRAY));
                sender.sendMessage(Component.text("Zone définie : " + (game.getPos1() != null && game.getPos2() != null), NamedTextColor.GRAY));
                sender.sendMessage(Component.text("Lobby défini : " + (game.getLobby() != null), NamedTextColor.GRAY));
                sender.sendMessage(Component.text("Rôles (" + game.getRoles().size() + ") : " +
                        game.getRoles().stream().map(RoleType::getId).collect(Collectors.joining(", ")), NamedTextColor.GRAY));
                sender.sendMessage(Component.text("Spawns : " + game.getSpawns().size(), NamedTextColor.GRAY));
                sender.sendMessage(Component.text("Joueurs en lobby : " + manager.getLobby(game).size() + "/" + game.getMaxPlayers(), NamedTextColor.GRAY));
                sender.sendMessage(Component.text("Partie en cours : " + game.isRunning(), NamedTextColor.GRAY));
                return true;
            }
            default -> {
                sender.sendMessage(Component.text("Sous-commande inconnue : " + sub, NamedTextColor.RED));
                return true;
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        GameManager manager = plugin.getGameManager();
        if (args.length == 1) {
            List<String> options = new ArrayList<>(GLOBAL_SUBCOMMANDS);
            options.addAll(manager.getGames().stream().map(LGGame::getName).toList());
            return filter(options, args[0]);
        }
        if (args.length == 2) {
            if (GLOBAL_SUBCOMMANDS.contains(args[0].toLowerCase())) {
                if (args[0].equalsIgnoreCase("rename") || args[0].equalsIgnoreCase("delete")) {
                    return filter(manager.getGames().stream().map(LGGame::getName).toList(), args[1]);
                }
                if (args[0].equalsIgnoreCase("roleinfo")) {
                    return filter(Arrays.stream(RoleType.values()).map(RoleType::getId).toList(), args[1]);
                }
                if (args[0].equalsIgnoreCase("gui")) {
                    return filter(List.of("slot"), args[1]);
                }
                return List.of();
            }
            return filter(new ArrayList<>(MAP_SUBCOMMANDS), args[1]);
        }
        if (args.length >= 3 && !GLOBAL_SUBCOMMANDS.contains(args[0].toLowerCase()) && args[1].equalsIgnoreCase("role")) {
            return filter(Arrays.stream(RoleType.values()).map(RoleType::getId).toList(), args[args.length - 1]);
        }
        return List.of();
    }

    private List<String> filter(List<String> options, String prefix) {
        return options.stream().filter(o -> o.toLowerCase().startsWith(prefix.toLowerCase())).collect(Collectors.toList());
    }
}
