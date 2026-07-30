package com.loupgarou.game;

public enum GamePhase {
    LOBBY,      // en attente de joueurs
    NIGHT,      // phase nocturne (réveil des rôles dans l'ordre)
    DAY,        // phase de vote de jour
    ENDED       // partie terminée (victoire annoncée)
}
