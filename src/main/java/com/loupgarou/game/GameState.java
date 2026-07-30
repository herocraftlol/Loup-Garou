package com.loupgarou.game;

/**
 * État global d'une map, utilisé pour la couleur du verre dans le GUI :
 * - AVAILABLE  -> verre teinté vert
 * - MAINTENANCE -> verre teinté orange
 * - OCCUPIED   -> verre teinté rouge
 * - INCOMPLETE -> verre teinté gris (config pas terminée : pos/lobby/roles manquants)
 */
public enum GameState {
    INCOMPLETE,
    AVAILABLE,
    MAINTENANCE,
    OCCUPIED
}
