# DrawGuess — Java Swing + sockets + multithreading

Un joueur dessine un mot secret, les autres le devinent dans le chat. Plus on trouve vite, plus on gagne de points.

## Lancer
```
javac -encoding UTF-8 *.java
java Serveur            # port 5000 (ou : java Serveur 6000)
java DrawGuess          # un par joueur
```
Le serveur affiche l'adresse à taper : `localhost` sur le même PC, sinon l'IP affichée
(ex. `192.168.1.20` ou `192.168.1.20:6000`). Sur Windows, autoriser Java dans le pare-feu.

## Règles
- Le premier connecté est l'hôte : il lance la partie (2 joueurs minimum).
- 3 manches ; dans chaque manche, chacun dessine une fois.
- Le dessinateur choisit 1 mot parmi 3, ou écrit son propre mot (15 s, sinon choix au hasard), puis dessine pendant 80 s.
- Mot personnalisé : un seul mot de 3 à 20 lettres, tirets permis (`arc-en-ciel`). L'hôte peut désactiver cette option dans le salon.
- Deviner : 50 à 300 points selon la rapidité. Le dessinateur gagne 50 points par joueur qui trouve.
- Majuscules, accents et tirets sont ignorés (`arc en ciel` = `arc-en-ciel`, `oeuf` = `œuf`).
- Une réponse à une lettre près affiche « très proche » (au joueur seulement).
- Indices : une lettre révélée à mi-temps, une autre aux trois quarts.
- Ceux qui ont trouvé discutent entre eux sans que les autres voient leurs messages.
- Un joueur qui arrive en plein tour reçoit tout le dessin déjà fait.

## Threads
**Serveur**
- `main` accepte les connexions ; un pool (`newCachedThreadPool`) donne à chaque joueur un **thread de lecture**.
- Chaque joueur a aussi un **thread d'écriture** qui vide sa `BlockingQueue` : un joueur lent ne bloque jamais les autres.
- Le **thread horloge** (`ScheduledExecutorService`, 1 tick/s) fait avancer le chrono et change de phase
  (choix → dessin → fin du tour → tour suivant → podium → salon).
- Toutes les méthodes publiques de `Jeu` sont `synchronized` : lecteurs et horloge ne modifient jamais la partie en même temps.

**Client**
- `dg-ecoute` lit le serveur et passe chaque ligne à Swing avec `SwingUtilities.invokeLater`.
- `dg-envoi` (`ExecutorService` à 1 thread) envoie les commandes : la souris ne bloque jamais sur le réseau.
- Le thread Swing (EDT) ne fait que l'affichage.

## Protocole (une ligne UTF-8 par message)
Client → serveur : 1re ligne = pseudo, puis

| Commande | Sens |
|---|---|
| `CHAT texte` | Message ou proposition |
| `DRAW x1 y1 x2 y2 RRGGBB taille` | Un trait (coordonnées sur une feuille de 1000 × 700) |
| `CLEAR` | Effacer le dessin |
| `START` | Lancer la partie (hôte) |
| `PICK n` | Choisir le mot n° n (0 à 2) |
| `CUSTOM mot` | Choisir son propre mot (dessinateur) |
| `OPTION PERSO 1` / `OPTION PERSO 0` | Activer / désactiver les mots personnalisés (hôte, dans le salon) |

Serveur → client :

| Ligne | Sens |
|---|---|
| `WELCOME pseudo` / `ERREUR texte` | Connexion acceptée / refusée |
| `PLAYERS nom,score,drapeaux;…` | Joueurs (H = hôte, D = dessine, G = a trouvé) |
| `STATE LOBBY` · `STATE CHOIX d m n` · `STATE DESSIN d m n` · `STATE FIN_TOUR mot` · `STATE FIN_PARTIE` | Phase (d = dessinateur, manche m sur n) |
| `CHOOSE a,b,c` | Les 3 mots proposés (au dessinateur) |
| `OPTION PERSO 1` / `0` | Mots personnalisés activés / désactivés |
| `CUSTOMERR texte` | Mot personnalisé refusé (au dessinateur) |
| `WORD mot` / `HINT _ A _ _` | Le mot (dessinateur, ou joueur qui a trouvé) / l'indice |
| `TIME s total` | Chrono |
| `DRAW …` / `CLEAR` | Dessin relayé |
| `CHAT nom⇥texte` / `CHATOK nom⇥texte` | Message (visible par tous / entre ceux qui ont trouvé) |
| `SYS` / `GOOD` / `CLOSE texte` | Info / quelqu'un a trouvé / « très proche » |
| `PODIUM nom,score;…` | Classement final |

## Fichiers
- `Serveur.java` — accepte les connexions, pool de threads
- `ClientHandler.java` — un joueur côté serveur (lecture + file d'envoi), vérifie les commandes
- `Jeu.java` — règles, phases, scores, thread horloge
- `Mots.java` — liste des mots à dessiner (à compléter !)
- `Client.java` — connexion réseau côté joueur
- `DrawGuess.java` — fenêtre : connexion, joueurs, dessin, chat, écrans de phase
- `PanneauDessin.java` — la feuille de dessin (image fixe mise à l'échelle)
- `Theme.java` — couleurs et composants dessinés à la main
