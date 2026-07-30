# 🎭 LoupGarou — Plugin Paper 1.21

Plugin Minecraft permettant de créer et gérer des parties de Loup Garou entièrement en jeu. Profitez d'une expérience complète avec un GUI de sélection intuitive, une configuration par commandes, et un moteur de jeu détaillé incluant rôles spéciaux, cycle jour/nuit, votes au bâton, système de spectateurs, et détection de victoire.

## ✨ Fonctionnalités

### 🎮 Système de jeu complet
- **Cycle jour/nuit** : Déroulement automatique des phases avec réveils ordonnés (Cupidon → Voyante → Loups → Sorcière → Salvateur)
- **8 rôles uniques** : Villageois, Loup-Garou, Voyante, Sorcière, Chasseur, Cupidon, Petite-Fille, Salvateur
- **Système de vote** : Vote au bâton avec débat de 5 minutes, unanimité nocturne
- **Détection de victoire** : Victoire village si plus de loups, victoire loups si nombre égal ou supérieur

## Compilation

```bash
mvn clean package
```

Le fichier `target/LoupGarou.jar` sera généré (shade plugin inclus dans le pom).

### 🛠 Configuration intuitive
- **GUI de sélection** : Interface graphique double coffre pour naviguer entre les parties
- **Commandes complètes** : Création, configuration, gestion des maps via commandes
- **Persistance YAML** : Sauvegarde automatique des maps et du hub
- **Points de spawn** : Définition flexible des zones de jeu et points d'apparition

### 👥 Gestion des joueurs
- **Lobby automatique** : Démarrage automatique quand le lobby est complet
- **Spectateurs** : Soutien aux spectateurs morts et externes
- **Anti-inactivité** : Déconnexion automatique après 5 minutes d'inactivité
- **Chat isolé** : Communication privée entre participants de la même partie

## Installation

1. Place le jar dans le dossier `plugins/` de ton serveur Paper 1.21.
2. Démarre le serveur. Un dossier `plugins/LoupGarou/games/` sera créé pour stocker chaque map en YAML.
3. Configure d'abord le hub : `/lg hub` (à l'endroit où tu es).

## Commandes

### Globales
- `/lg create <nom>` — crée une nouvelle map/partie.
- `/lg gui` — ouvre le GUI (taille double coffre) listant les parties.
- `/lg gui slot <s1> <s2> ...` — fixe manuellement la position de chaque map dans le GUI, dans l'ordre où elles existent.
- `/lg hub` — définit le point de téléportation par défaut (fin de partie / sortie du lobby).
- `/lg leave` — (admin) quitte la partie en cours sans être téléporté ni retiré visuellement.
- `/lg rename <ancien> <nouveau>` — renomme une map.
- `/lg delete <nom>` — supprime une map et sa configuration.
- `/lg roleinfo <role1> <role2> ...` — affiche un résumé de chaque rôle.

### Par map (`/lg <nom> ...`)
- `pos1` / `pos2` / `posconfirm` — définissent puis valident la zone de jeu (cuboïde).
- `role <role1> <role2> ...` — définit la liste des rôles (min. 6, au moins 1 loup-garou). Le nombre de rôles = nombre max de joueurs.
- `lobby` — définit le point où les joueurs apparaissent en attendant que la partie soit complète.
- `spawn` — ajoute un point de spawn aléatoire pour le début de partie (à exécuter une fois par joueur attendu).
- `maintenance` — bascule la map en/hors maintenance (verre orange dans le GUI).
- `info` — affiche l'état complet de la configuration de la map.

### Rôles disponibles (id à utiliser dans `role`/`roleinfo`)
`villageois`, `loup-garou`, `voyante`, `sorciere`, `chasseur`, `cupidon`, `petite-fille`, `salvateur`.

## Déroulement d'une partie

1. Un joueur clique sur le verre vert dans `/lg gui` → il rejoint le lobby de cette map (item barrière pour quitter).
2. Dès que le lobby est complet, la partie démarre automatiquement : rôles distribués aléatoirement, joueurs téléportés sur des spawns aléatoires.
3. **Nuit** : réveil dans l'ordre traditionnel (Cupidon nuit 1 uniquement → Voyante → Loups-garous → Sorcière → Salvateur), bâton de vote donné au(x) rôle(s) concerné(s), 30s de délai par étape.
4. **Jour** : tout le monde reçoit le bâton de vote, 5 minutes de débat/vote (conclut plus tôt si tout le monde a voté), le plus voté meurt (éclair + annonce du rôle). Le Chasseur tire une dernière fois avant de mourir.
5. Le chat n'est actif qu'entre les membres d'une même partie (participants + spectateurs) ; personne d'autre ne le voit et inversement.
6. Un joueur inactif 5 minutes ou déconnecté meurt instantanément en annonçant son rôle.
7. Condition de victoire vérifiée après chaque mort : plus de loups → village gagne ; loups ≥ villageois → loups gagnent. Titres victoire/défaite + feux d'artifice, puis 10s en spectateur avant téléportation au hub.
8. Les spectateurs (morts ou rejoints via un système externe) ne peuvent pas sortir de la zone de jeu et ont un item barrière pour quitter proprement.

## Limites connues / simplifications assumées

- La **Petite Fille** n'a pas d'interface d'espionnage dédiée (elle n'est pas réveillée séparément) — à enrichir si besoin (ex : lui donner une vue spectateur temporaire pendant la phase loup-garou).
- Le vote des loups-garous nocturne demande une **unanimité** pour conclure immédiatement, sinon le vote le plus fréquent est retenu au bout de 30s.
- La commande pour rejoindre en spectateur "externe" (hors morts de la partie) n'a pas de commande dédiée dans la spec fournie — la méthode `GameRuntime#addExternalSpectator(Player)` existe côté code mais n'est pas encore reliée à une commande ; ajoute par exemple `/lg <map> spectate` si tu veux l'exposer.
- Pas de permissions Bukkit (`permission:` dans plugin.yml) : toutes les commandes sont ouvertes à tous les joueurs pour l'instant — à restreindre selon tes besoins (ex: LuckPerms) avant mise en prod.
