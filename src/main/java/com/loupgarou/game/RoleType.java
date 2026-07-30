package com.loupgarou.game;

/**
 * Tous les rôles disponibles dans une partie de Loup Garou.
 * Chaque rôle a un id (utilisé dans les commandes /lg <map> role <id...>)
 * et une courte description utilisée par /lg roleinfo.
 */
public enum RoleType {

    VILLAGEOIS("villageois", "Un simple habitant du village. Le jour, il vote pour éliminer un suspect. Il gagne si tous les loups-garous sont éliminés."),
    LOUP_GAROU("loup-garou", "Chaque nuit, les loups-garous se réveillent ensemble et votent pour dévorer un villageois. Ils gagnent quand ils sont à égalité ou en supériorité numérique face aux villageois."),
    VOYANTE("voyante", "Chaque nuit, la voyante se réveille seule et peut sonder le rôle d'un joueur de son choix."),
    SORCIERE("sorciere", "Elle possède deux potions : une de soin (sauve la victime des loups) et une de poison (tue un joueur). Chacune ne peut être utilisée qu'une seule fois par partie."),
    CHASSEUR("chasseur", "Lorsqu'il est éliminé (vote du village ou nuit), le chasseur peut immédiatement tirer et éliminer un autre joueur de son choix avant de mourir."),
    CUPIDON("cupidon", "La première nuit uniquement, cupidon désigne deux joueurs qui tombent amoureux. Si l'un des deux meurt, l'autre meurt de chagrin."),
    PETITE_FILLE("petite-fille", "Elle peut espionner les loups-garous pendant leur phase de vote nocturne, sans être vue."),
    SALVATEUR("salvateur", "Chaque nuit, il protège un joueur (jamais le même deux nuits de suite) qui ne pourra pas être tué cette nuit-là.");

    private final String id;
    private final String description;

    RoleType(String id, String description) {
        this.id = id;
        this.description = description;
    }

    public String getId() {
        return id;
    }

    public String getDescription() {
        return description;
    }

    public boolean isWerewolf() {
        return this == LOUP_GAROU;
    }

    public static RoleType fromId(String id) {
        for (RoleType r : values()) {
            if (r.id.equalsIgnoreCase(id)) return r;
        }
        return null;
    }
}
