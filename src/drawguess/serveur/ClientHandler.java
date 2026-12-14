package drawguess.serveur;

import drawguess.commun.Protocole;

import java.io.*;
import java.net.Socket;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Un joueur côté serveur. Deux threads par joueur :
 *  - le thread de lecture (celui du pool) lit les commandes et les passe au Jeu ;
 *  - le thread d'écriture vide la file d'envoi vers le réseau.
 * Comme diffuser() ne fait que remplir des files, un joueur lent ne bloque jamais les autres.
 */
public class ClientHandler implements Runnable {
    private static final String PSEUDO_VALIDE = "[\\p{L}\\p{N}_.-]{1,16}";
    private static final int MESSAGE_MAX = 120;
    // Large : un joueur qui arrive en cours de tour reçoit tout l'historique du dessin d'un coup.
    private static final int FILE_MAX = 50000;
    private static final String FIN = new String("FIN");   // comparée par ==

    private final Socket socket;
    private final Jeu jeu;
    private final BlockingQueue<String> file = new LinkedBlockingQueue<>(FILE_MAX);

    public ClientHandler(Socket socket, Jeu jeu) {
        this.socket = socket;
        this.jeu = jeu;
    }

    /** Appelée par n'importe quel thread : ne bloque jamais. */
    public void envoyer(String ligne) {
        if (!file.offer(ligne)) {
            System.out.println("Joueur bloqué (file pleine) : déconnexion.");
            fermer();
        }
    }

    private void fermer() {
        try {
            socket.close();
        } catch (IOException ignored) {
        }
    }

    private void ecrire(PrintWriter sortie) {
        try {
            while (true) {
                String ligne = file.take();
                if (ligne == FIN) {
                    sortie.flush();
                    return;
                }
                sortie.println(ligne);
                if (file.isEmpty() && sortie.checkError()) return;   // checkError() vide aussi le tampon
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void run() {
        String pseudo = null;
        boolean inscrit = false;
        Thread ecrivain = null;
        try {
            BufferedReader entree = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
            // Sans autoflush : on vide le tampon quand la file est vide, ce qui groupe
            // en un seul envoi réseau les traits qui arrivent en rafale.
            PrintWriter sortie = new PrintWriter(new BufferedWriter(
                new OutputStreamWriter(socket.getOutputStream(), UTF_8)), false);
            ecrivain = new Thread(() -> ecrire(sortie), "ecriture-" + socket.getPort());
            ecrivain.start();

            pseudo = entree.readLine();
            if (pseudo == null) return;
            pseudo = pseudo.trim();
            if (!pseudo.matches(PSEUDO_VALIDE)) {
                envoyer("ERREUR Pseudo invalide : 1 à 16 caractères, lettres, chiffres, _ . - (sans espace).");
                return;
            }
            inscrit = jeu.rejoindre(pseudo, this);
            if (!inscrit) {
                envoyer("ERREUR Le pseudo « " + pseudo + " » est déjà pris.");
                return;
            }

            String ligne;
            while ((ligne = entree.readLine()) != null) {
                traiter(pseudo, ligne);
            }
        } catch (IOException e) {
            System.out.println("Connexion interrompue : " + e.getMessage());
        } finally {
            if (inscrit) jeu.quitter(pseudo);
            if (ecrivain != null) {
                file.offer(FIN);
                try {
                    ecrivain.join(1000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                ecrivain.interrupt();
            }
            fermer();
        }
    }

    /** Commandes : CHAT texte | DRAW x1 y1 x2 y2 RRGGBB taille | CLEAR | START | PICK n | CUSTOM mot | OPTION PERSO 0/1 */
    private void traiter(String pseudo, String ligne) {
        int espace = ligne.indexOf(' ');
        String commande = espace < 0 ? ligne : ligne.substring(0, espace);
        String reste = espace < 0 ? "" : ligne.substring(espace + 1);

        if (commande.equals("CHAT")) {
            String texte = reste.strip();
            if (texte.isEmpty()) return;
            if (texte.length() > MESSAGE_MAX) texte = texte.substring(0, MESSAGE_MAX);
            jeu.message(pseudo, texte.replace('\t', ' '));
        } else if (commande.equals("DRAW")) {
            String trait = verifierTrait(reste);
            if (trait != null) jeu.dessiner(pseudo, trait);
        } else if (commande.equals("CLEAR")) {
            jeu.effacer(pseudo);
        } else if (commande.equals("START")) {
            jeu.demarrer(pseudo);
        } else if (commande.equals("CUSTOM")) {
            jeu.choisirPerso(pseudo, reste);
        } else if (commande.equals("OPTION")) {
            String option = reste.trim();
            if (option.equals("PERSO 1") || option.equals("PERSO 0")) jeu.changerMotsPerso(pseudo, option.endsWith("1"));
        } else if (commande.equals("PICK")) {
            try {
                jeu.choisir(pseudo, Integer.parseInt(reste.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    /** Refait la ligne à partir des nombres lus : rien d'autre ne peut passer aux autres joueurs. */
    private static String verifierTrait(String reste) {
        String[] p = reste.trim().split(" ");
        if (p.length != 6 || !p[4].matches("[0-9A-Fa-f]{6}")) return null;
        try {
            int x1 = borner(Integer.parseInt(p[0]), Protocole.LARGEUR);
            int y1 = borner(Integer.parseInt(p[1]), Protocole.HAUTEUR);
            int x2 = borner(Integer.parseInt(p[2]), Protocole.LARGEUR);
            int y2 = borner(Integer.parseInt(p[3]), Protocole.HAUTEUR);
            int taille = Math.max(1, Math.min(60, Integer.parseInt(p[5])));
            return "DRAW " + x1 + " " + y1 + " " + x2 + " " + y2 + " " + p[4].toUpperCase() + " " + taille;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static int borner(int v, int max) {
        return Math.max(0, Math.min(max, v));
    }
}
