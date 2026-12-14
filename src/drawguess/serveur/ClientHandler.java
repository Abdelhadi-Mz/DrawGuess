package drawguess.serveur;

import drawguess.commun.Protocole;

import java.io.*;
import java.net.Socket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

import static java.nio.charset.StandardCharsets.UTF_8;

// Gère un joueur côté serveur.
// Ce thread lit ce que le joueur envoie, et un 2e thread (écrivain) lui envoie les messages.
public class ClientHandler implements Runnable {

    private static final int TAILLE_FILE = 50000;
    private static final int MESSAGE_MAX = 120;

    private Socket socket;
    private Jeu jeu;
    private PrintWriter sortie;
    // les messages à envoyer à ce joueur attendent ici
    private BlockingQueue<String> file = new LinkedBlockingQueue<>(TAILLE_FILE);
    private Thread ecrivain;

    public ClientHandler(Socket socket, Jeu jeu) {
        this.socket = socket;
        this.jeu = jeu;
    }

    // appelée par les autres threads, ne doit jamais bloquer
    public void envoyer(String ligne) {
        boolean ok = file.offer(ligne);
        if (!ok) {
            // la file est pleine : le joueur ne lit plus rien, on le déconnecte
            System.out.println("Joueur bloque, deconnexion");
            fermer();
        }
    }

    private void fermer() {
        try {
            socket.close();
        } catch (IOException e) {
            // rien à faire
        }
    }

    // boucle du thread écrivain
    private void ecrire() {
        try {
            while (true) {
                String ligne = file.take();
                sortie.println(ligne);
                // on envoie vraiment sur le réseau seulement quand la file est vide :
                // si plusieurs traits arrivent en même temps, ils partent ensemble
                if (file.isEmpty()) {
                    sortie.flush();
                    if (sortie.checkError()) {
                        break; // socket fermée
                    }
                }
            }
        } catch (InterruptedException e) {
            // on arrête
        }
    }

    @Override
    public void run() {
        String pseudo = null;
        boolean inscrit = false;
        try {
            BufferedReader entree = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
            sortie = new PrintWriter(new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), UTF_8)));

            // la première ligne c'est le pseudo
            pseudo = entree.readLine();
            if (pseudo == null) {
                return;
            }
            pseudo = pseudo.trim();
            if (!pseudo.matches("[\\p{L}\\p{N}_.-]{1,16}")) {
                sortie.println("ERREUR Pseudo invalide : 1 à 16 caractères, lettres, chiffres, _ . - (sans espace).");
                sortie.flush();
                return;
            }

            ecrivain = new Thread(this::ecrire);
            ecrivain.start();

            inscrit = jeu.rejoindre(pseudo, this);
            if (!inscrit) {
                ecrivain.interrupt();
                sortie.println("ERREUR Le pseudo « " + pseudo + " » est déjà pris.");
                sortie.flush();
                return;
            }

            String ligne;
            while ((ligne = entree.readLine()) != null) {
                traiter(pseudo, ligne);
            }
        } catch (IOException e) {
            System.out.println("Connexion perdue : " + e.getMessage());
        } finally {
            if (inscrit) {
                jeu.quitter(pseudo);
            }
            if (ecrivain != null) {
                ecrivain.interrupt();
            }
            fermer();
        }
    }

    // commandes possibles : CHAT, DRAW, CLEAR, START, PICK, CUSTOM, OPTION
    private void traiter(String pseudo, String ligne) {
        String commande = ligne;
        String reste = "";
        int espace = ligne.indexOf(' ');
        if (espace > 0) {
            commande = ligne.substring(0, espace);
            reste = ligne.substring(espace + 1);
        }

        switch (commande) {
            case "CHAT":
                String texte = reste.trim().replace('\t', ' ');
                if (texte.isEmpty()) {
                    return;
                }
                if (texte.length() > MESSAGE_MAX) {
                    texte = texte.substring(0, MESSAGE_MAX);
                }
                jeu.message(pseudo, texte);
                break;
            case "DRAW":
                String trait = verifierTrait(reste);
                if (trait != null) {
                    jeu.dessiner(pseudo, trait);
                }
                break;
            case "CLEAR":
                jeu.effacer(pseudo);
                break;
            case "START":
                jeu.demarrer(pseudo);
                break;
            case "PICK":
                try {
                    jeu.choisir(pseudo, Integer.parseInt(reste.trim()));
                } catch (NumberFormatException e) {
                    // numéro invalide, on ignore
                }
                break;
            case "CUSTOM":
                jeu.choisirPerso(pseudo, reste);
                break;
            case "OPTION":
                if (reste.trim().equals("PERSO 1")) {
                    jeu.changerMotsPerso(pseudo, true);
                } else if (reste.trim().equals("PERSO 0")) {
                    jeu.changerMotsPerso(pseudo, false);
                }
                break;
            default:
                // commande inconnue
                break;
        }
    }

    // vérifie un trait "x1 y1 x2 y2 couleur taille" et le réécrit proprement
    // (comme ça un client ne peut pas envoyer n'importe quoi aux autres)
    private String verifierTrait(String reste) {
        String[] p = reste.trim().split(" ");
        if (p.length != 6 || !p[4].matches("[0-9A-Fa-f]{6}")) {
            return null;
        }
        try {
            int x1 = limiter(Integer.parseInt(p[0]), Protocole.LARGEUR);
            int y1 = limiter(Integer.parseInt(p[1]), Protocole.HAUTEUR);
            int x2 = limiter(Integer.parseInt(p[2]), Protocole.LARGEUR);
            int y2 = limiter(Integer.parseInt(p[3]), Protocole.HAUTEUR);
            int taille = limiter(Integer.parseInt(p[5]), 60);
            if (taille < 1) {
                taille = 1;
            }
            return "DRAW " + x1 + " " + y1 + " " + x2 + " " + y2 + " " + p[4].toUpperCase() + " " + taille;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int limiter(int valeur, int max) {
        if (valeur < 0) return 0;
        if (valeur > max) return max;
        return valeur;
    }
}
