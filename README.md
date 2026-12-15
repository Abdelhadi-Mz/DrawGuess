# DrawGuess

**Jeu de dessin et de devinettes multijoueur en réseau, écrit en Java (Swing, sockets TCP, multithreading).**

Un joueur dessine un mot secret, les autres le devinent en temps réel dans le chat. Plus on trouve vite, plus on marque de points.

![Java 11+](https://img.shields.io/badge/Java-11%2B-orange)
![Swing](https://img.shields.io/badge/Interface-Swing-blue)
![Sockets TCP](https://img.shields.io/badge/R%C3%A9seau-Sockets%20TCP-green)
![Multithreading](https://img.shields.io/badge/Concurrence-Multithreading-purple)

![Le dessinateur pendant un tour](docs/captures/dessinateur.png)

| | |
|---|---|
| **Module** | Programmation Java |
| **Formation** | Master ISI — Université Cadi Ayyad, Marrakech |
| **Encadrant** | Pr. Essaid El Bachari |
| **Année** | 2026-2027 |
| **Réalisé par** | El Mezouari Abdelhadi · Mounir Akgi |

---

## Sommaire

1. [Fonctionnalités](#1-fonctionnalités)
2. [Captures d'écran](#2-captures-décran)
3. [Lancer le projet](#3-lancer-le-projet)
4. [Structure du projet](#4-structure-du-projet)
5. [Architecture](#5-architecture)
6. [Multithreading et concurrence](#6-multithreading-et-concurrence)
7. [Protocole réseau](#7-protocole-réseau)
8. [Déroulement d'une partie](#8-déroulement-dune-partie)
9. [Tests réalisés](#9-tests-réalisés)
10. [Améliorations possibles](#10-améliorations-possibles)

---

## 1. Fonctionnalités

**Partie**
- Salon d'attente : le premier joueur connecté est l'hôte et lance la partie (2 joueurs minimum).
- 3 manches : dans chaque manche, chaque joueur dessine une fois.
- Le dessinateur choisit un mot parmi 3 propositions **ou écrit son propre mot** (option activable par l'hôte).
- 15 s pour choisir (sinon un mot est tiré au hasard), puis 80 s pour dessiner.
- Podium final, puis retour automatique au salon.

**Dessin**
- 9 couleurs, 3 tailles de pinceau, gomme, « Effacer tout ».
- Le dessin apparaît en direct chez tous les joueurs, quelle que soit la taille de leur fenêtre.
- Un joueur qui arrive en plein tour reçoit tout le dessin déjà fait.

**Devinettes**
- Majuscules, accents et tirets ignorés : `TELEPHONE` = `téléphone`, `oeuf` = `œuf`.
- Réponse à une lettre près : message « très proche » visible par ce joueur seulement (distance de Levenshtein).
- Indices : une lettre révélée à mi-temps, une autre aux trois quarts.
- Ceux qui ont trouvé discutent entre eux sans révéler la réponse aux autres.

**Score**
- Deviner : de 50 à 300 points selon la rapidité.
- Dessiner : 50 points par joueur qui trouve.
- En cas d'égalité, les joueurs partagent la même place.

**Robustesse**
- Un joueur qui se déconnecte ne bloque pas la partie (tour terminé si c'était le dessinateur, retour au salon s'il reste moins de 2 joueurs).
- Un joueur trop lent (connexion bloquée) est déconnecté au lieu de geler le serveur.
- Toutes les commandes reçues sont vérifiées par le serveur (pseudo, coordonnées, couleur, mot personnalisé).

---

## 2. Captures d'écran

| Connexion | Salon d'attente |
|---|---|
| ![Connexion](docs/captures/connexion.png) | ![Salon](docs/captures/salon.png) |

| Choix du mot (3 propositions ou mot personnalisé) | Le dessinateur |
|---|---|
| ![Choix du mot](docs/captures/choix-du-mot.png) | ![Dessinateur](docs/captures/dessinateur.png) |

| Un joueur qui devine (indice `_ _ _ _`) | Mot trouvé |
|---|---|
| ![Devineur](docs/captures/devineur.png) | ![Mot trouvé](docs/captures/mot-trouve.png) |

| Fin du tour | Podium |
|---|---|
| ![Fin du tour](docs/captures/fin-du-tour.png) | ![Podium](docs/captures/podium.png) |

---

## 3. Lancer le projet

**Prérequis :** un JDK 11 ou plus récent ([Temurin](https://adoptium.net)). Vérifier avec `java -version`.
Aucune bibliothèque externe.

### Windows (double-clic)

| Script | Rôle |
|---|---|
| `demo.bat` | Test sur un seul PC : lance le serveur et 2 fenêtres de joueur |
| `serveur.bat` | Lance le serveur (port 5000, ou `serveur.bat 6000`) |
| `jouer.bat` | Ouvre une fenêtre de joueur |
| `compiler.bat` | Compile `src\` vers `out\` (appelé par les autres scripts) |

### En ligne de commande (Windows, macOS, Linux)

```bash
# Compiler (macOS / Linux)
javac -encoding UTF-8 -d out $(find src -name "*.java")

# Compiler (Windows, cmd)
dir /s /b src\*.java > sources.txt
javac -encoding UTF-8 -d out @sources.txt

# Lancer le serveur, puis un client par joueur
java -cp out drawguess.serveur.Serveur
java -cp out drawguess.client.DrawGuess
```

### Jouer à plusieurs

- **Même PC :** adresse `localhost`.
- **Même réseau Wi-Fi :** le serveur affiche son adresse au démarrage (ex. `192.168.1.20:5000`) ; les autres joueurs la saisissent dans l'écran de connexion. Autoriser Java dans le pare-feu Windows.
- **Réseaux différents :** installer [Tailscale](https://tailscale.com) sur les PC et utiliser l'adresse `100.x.x.x` affichée par le serveur.

### Dans un IDE

Ouvrir le dossier dans Eclipse, IntelliJ IDEA ou VS Code, déclarer `src` comme dossier source, puis exécuter `drawguess.serveur.Serveur` et `drawguess.client.DrawGuess`.

---

## 4. Structure du projet

```
DrawGuess/
├── src/drawguess/
│   ├── commun/
│   │   └── Protocole.java       Constantes et règles partagées (port, taille du dessin, mot valide)
│   ├── serveur/
│   │   ├── Serveur.java         Point d'entrée : accepte les connexions, pool de threads
│   │   ├── ClientHandler.java   Un joueur : thread de lecture + thread d'écriture, vérification des commandes
│   │   ├── Jeu.java             État partagé de la partie, règles, scores, thread horloge
│   │   ├── Joueur.java          Un joueur : pseudo, score, a trouvé ou non
│   │   └── Mots.java            Liste des mots à dessiner
│   └── client/
│       ├── DrawGuess.java       Point d'entrée : fenêtre (connexion, joueurs, dessin, chat, écrans de phase)
│       ├── Client.java          Connexion réseau : thread d'écoute + thread d'envoi
│       ├── PanneauDessin.java   Feuille de dessin (image fixe mise à l'échelle)
│       └── Theme.java           Couleurs et composants Swing dessinés à la main
├── docs/captures/               Captures d'écran
├── compiler.bat · serveur.bat · jouer.bat · demo.bat
└── README.md
```

Le client et le serveur ne dépendent l'un de l'autre que par le package `commun` : chaque côté se compile seul avec `commun`.

| Package | Classes | Lignes |
|---|---|---|
| `commun` | 1 | ≈ 20 |
| `serveur` | 5 | ≈ 870 |
| `client` | 4 | ≈ 1 500 |

---

## 5. Architecture

Architecture **client / serveur** : le serveur détient l'état de la partie et fait autorité ; les clients envoient les actions du joueur et affichent ce que le serveur leur décrit.

```mermaid
flowchart LR
    subgraph C1["PC du joueur 1"]
        G1["DrawGuess<br/>(fenêtre Swing)"] <--> R1["Client<br/>(réseau)"]
    end
    subgraph C2["PC du joueur 2"]
        G2["DrawGuess<br/>(fenêtre Swing)"] <--> R2["Client<br/>(réseau)"]
    end
    subgraph S["Serveur"]
        A["Serveur<br/>(accept)"] --> H1["ClientHandler 1"]
        A --> H2["ClientHandler 2"]
        H1 <--> J["Jeu<br/>(état partagé)"]
        H2 <--> J
        T["Thread horloge"] --> J
    end
    R1 <-- "TCP, lignes UTF-8" --> H1
    R2 <-- "TCP, lignes UTF-8" --> H2
```

**Exemple : un trait et une bonne réponse**

```mermaid
sequenceDiagram
    participant D as Dessinateur
    participant S as Serveur (Jeu)
    participant A as Autre joueur
    D->>D: dessine le trait localement
    D->>S: DRAW 120 300 140 310 E03131 10
    S->>S: vérifie, garde dans l'historique
    S->>A: DRAW 120 300 140 310 E03131 10
    A->>S: CHAT maison
    S->>S: compare au mot (sans accents ni majuscules)
    S-->>D: GOOD A a trouvé le mot ! (+290)
    S-->>A: GOOD A a trouvé le mot ! (+290)
    S-->>A: WORD maison
```

---

## 6. Multithreading et concurrence

### Les threads

```mermaid
flowchart TB
    subgraph Serveur
        M["main<br/>accept()"] -->|"pool.execute()"| L["Lecture joueur i<br/>(pool de threads)"]
        L -->|"appels synchronized"| J["Jeu"]
        H["Horloge<br/>(1 tick / s)"] -->|"appels synchronized"| J
        J -->|"offer() non bloquant"| Q["BlockingQueue<br/>du joueur i"]
        Q -->|"take()"| E["Écriture joueur i"]
    end
    subgraph Client
        EC["dg-ecoute<br/>lit le serveur"] -->|"invokeLater()"| EDT["Thread Swing (EDT)<br/>affichage"]
        EDT -->|"execute()"| EN["dg-envoi<br/>envoie au serveur"]
    end
```

Avec **N joueurs**, le serveur utilise **2N + 2 threads** : `main`, l'horloge, et pour chaque joueur un thread de lecture et un thread d'écriture.

### Problèmes de concurrence et solutions

| Problème | Solution | Où |
|---|---|---|
| Les threads de lecture (un par joueur) et l'horloge modifient la même partie en même temps | Toutes les méthodes publiques de `Jeu` sont `synchronized` : un seul thread à la fois dans le moniteur | `Jeu` |
| Un joueur lent ou bloqué gèlerait le serveur pendant qu'il tient le verrou | Une `BlockingQueue` par joueur, vidée par son propre thread d'écriture ; `diffuser()` ne fait que `offer()`, qui ne bloque jamais. File pleine → joueur déconnecté | `ClientHandler` |
| Le chrono doit avancer même si personne n'agit | `ScheduledExecutorService.scheduleAtFixedRate` (1 tick par seconde), qui passe lui aussi par les méthodes `synchronized` | `Jeu` |
| Une exception dans la tâche répétée l'arrêterait pour toujours | `tick()` attrape les exceptions | `Jeu` |
| Swing n'est pas thread-safe | Le thread réseau ne touche jamais l'interface : il passe chaque ligne à l'EDT avec `SwingUtilities.invokeLater` | `Client` |
| L'interface ne doit jamais attendre le réseau | Les envois passent par un `ExecutorService` à un seul thread (l'ordre des traits est conservé) | `Client` |
| Un message d'erreur (pseudo refusé) doit arriver avant la fermeture | Il est envoyé directement avec `flush()`, sans passer par la file | `ClientHandler` |
| Envoyer un réseau par trait serait lent | Le thread d'écriture ne vide le tampon (`flush`) que lorsque la file est vide : les traits en rafale partent groupés | `ClientHandler` |

### Extraits

```java
// Jeu : un seul thread à la fois modifie la partie
public synchronized void message(String pseudo, String texte) { ... }

// Jeu : le thread horloge
horloge.scheduleAtFixedRate(this::tick, 1, 1, TimeUnit.SECONDS);

// ClientHandler : envoyer ne bloque jamais
public void envoyer(String ligne) {
    boolean ok = file.offer(ligne);
    if (!ok) {
        fermer();   // file pleine : le joueur ne lit plus rien
    }
}

// Client : le réseau passe la main au thread Swing
SwingUtilities.invokeLater(() -> fenetre.recevoir(this, message));
```

---

## 7. Protocole réseau

Connexion TCP (port 5000 par défaut). Chaque message est **une ligne de texte UTF-8** ; le premier mot indique son type. La première ligne envoyée par le client est le pseudo (1 à 16 caractères : lettres, chiffres, `_ . -`).

### Client → serveur

| Message | Sens |
|---|---|
| `CHAT texte` | Message ou proposition de réponse |
| `DRAW x1 y1 x2 y2 RRGGBB taille` | Un trait, en coordonnées sur une feuille de 1000 × 700 |
| `CLEAR` | Effacer le dessin |
| `START` | Lancer la partie (hôte) |
| `PICK n` | Choisir le mot n° n (0 à 2) |
| `CUSTOM mot` | Choisir son propre mot (dessinateur) |
| `OPTION PERSO 1` / `OPTION PERSO 0` | Activer / désactiver les mots personnalisés (hôte, dans le salon) |

### Serveur → client

| Message | Sens |
|---|---|
| `WELCOME pseudo` · `ERREUR texte` | Connexion acceptée / refusée |
| `PLAYERS nom,score,drapeaux;…` | Joueurs. Drapeaux : `H` hôte, `D` dessine, `G` a trouvé |
| `STATE LOBBY` | Salon d'attente |
| `STATE CHOIX dessinateur manche total` | Le dessinateur choisit son mot |
| `STATE DESSIN dessinateur manche total` | Tour de dessin en cours |
| `STATE FIN_TOUR mot` · `STATE FIN_PARTIE` | Fin du tour (mot révélé) / fin de la partie |
| `CHOOSE a,b,c` | Les 3 mots proposés (au dessinateur seulement) |
| `WORD mot` · `HINT _ A _ _` | Le mot (dessinateur, ou joueur qui a trouvé) / l'indice |
| `TIME secondes total` | Chrono, chaque seconde |
| `DRAW …` · `CLEAR` | Dessin relayé |
| `CHAT nom⇥texte` · `CHATOK nom⇥texte` | Message visible par tous / entre ceux qui ont trouvé |
| `SYS texte` · `GOOD texte` · `CLOSE texte` | Information / quelqu'un a trouvé / « très proche » |
| `OPTION PERSO 1` / `0` · `CUSTOMERR texte` | Mots personnalisés activés ou non / mot personnalisé refusé |
| `PODIUM nom,score;…` | Classement final |

`⇥` = tabulation (un pseudo ne peut pas en contenir).

---

## 8. Déroulement d'une partie

Les changements de phase sont décidés par le serveur : par une action d'un joueur, ou par le thread horloge quand le temps est écoulé.

```mermaid
stateDiagram-v2
    [*] --> LOBBY
    LOBBY --> CHOIX: l'hôte lance (≥ 2 joueurs)
    CHOIX --> DESSIN: mot choisi ou écrit<br/>(ou tiré au hasard après 15 s)
    DESSIN --> FIN_TOUR: tout le monde a trouvé,<br/>80 s écoulées ou dessinateur parti
    FIN_TOUR --> CHOIX: après 6 s, joueur suivant
    FIN_TOUR --> FIN_PARTIE: après la 3e manche
    FIN_PARTIE --> LOBBY: après 12 s
    CHOIX --> LOBBY: moins de 2 joueurs
    DESSIN --> LOBBY: moins de 2 joueurs
```

---

## 9. Tests réalisés

Des joueurs automatiques (scripts) se connectent au serveur et jouent des parties complètes, pendant qu'une vraie fenêtre est pilotée à la souris.

| Scénario | Résultat attendu | |
|---|---|---|
| Partie complète à 2 joueurs (3 manches, 6 tours) | Podium puis retour au salon | ✅ |
| Bonne réponse en majuscules, sans accents | Acceptée, points attribués | ✅ |
| Réponse à une lettre près | « très proche » pour ce joueur seulement | ✅ |
| Joueur qui arrive en plein tour | Reçoit tout le dessin déjà fait | ✅ |
| Pseudo déjà pris ou invalide | Refusé avec un message clair | ✅ |
| `START` envoyé par un joueur qui n'est pas l'hôte | Ignoré | ✅ |
| Mot personnalisé invalide (`deux mots`, `ab`) | Refusé, le dessinateur réessaie | ✅ |
| Mot personnalisé avec accents et tiret (`Éléphant-Rose`) | Accepté, deviné avec `elephant rose` | ✅ |
| Joueur dont la connexion est bloquée | Déconnecté, les autres continuent sans ralentir | ✅ |
| Égalité au score final | Même place sur le podium | ✅ |
| Fenêtre à la taille minimale | Barre d'outils entière, rien de coupé | ✅ |

---

## 10. Améliorations possibles

- Annuler le dernier trait (Ctrl+Z) et outil de remplissage.
- Plusieurs salons en parallèle sur un même serveur.
- Liste de mots par thème, chargée depuis un fichier.
- Historique des parties et classement général enregistrés (fichier ou base de données).
- Tests unitaires JUnit pour les règles (`normaliser`, `distance`, scores).
