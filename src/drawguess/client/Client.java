package drawguess.client;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import javax.swing.SwingUtilities;
import static java.nio.charset.StandardCharsets.UTF_8;

/**
 * Connexion réseau côté joueur. Trois threads :
 *  - "dg-ecoute" lit les lignes du serveur et les passe à Swing avec invokeLater ;
 *  - "dg-envoi" envoie les commandes (l'interface ne bloque jamais sur le réseau) ;
 *  - le thread Swing (EDT) ne fait que l'affichage.
 */
public class Client {
    private static final int DELAI_CONNEXION_MS = 4000;

    private final DrawGuess fenetre;
    private final ExecutorService envois = Executors.newSingleThreadExecutor(tache -> {
        Thread t = new Thread(tache, "dg-envoi");
        t.setDaemon(true);
        return t;
    });
    private volatile Socket socket;
    private volatile PrintWriter sortie;
    private volatile boolean fermeParUtilisateur;

    public Client(DrawGuess fenetre) {
        this.fenetre = fenetre;
    }

    public void connecter(String hote, int port, String pseudo) {
        Thread ecoute = new Thread(() -> ecouter(hote, port, pseudo), "dg-ecoute");
        ecoute.setDaemon(true);
        ecoute.start();
    }

    private void ecouter(String hote, int port, String pseudo) {
        String raison = null;
        boolean connecte = false;
        try (Socket s = new Socket()) {
            socket = s;
            if (fermeParUtilisateur) return;
            s.connect(new InetSocketAddress(hote, port), DELAI_CONNEXION_MS);
            s.setTcpNoDelay(true);
            connecte = true;
            BufferedReader entree = new BufferedReader(new InputStreamReader(s.getInputStream(), UTF_8));
            sortie = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), UTF_8), true);
            sortie.println(pseudo);

            String ligne;
            while ((ligne = entree.readLine()) != null) {
                String recu = ligne;
                SwingUtilities.invokeLater(() -> fenetre.recevoir(this, recu));
            }
        } catch (IOException e) {
            if (!fermeParUtilisateur) {
                raison = connecte
                    ? "Connexion perdue avec le serveur."
                    : "Impossible de joindre le serveur " + hote + ":" + port + ".";
            }
        } finally {
            envois.shutdown();
            String r = raison;
            SwingUtilities.invokeLater(() -> fenetre.deconnecte(this, r));
        }
    }

    public void envoyer(String ligne) {
        try {
            envois.execute(() -> {
                PrintWriter s = sortie;
                if (s != null) s.println(ligne);
            });
        } catch (RejectedExecutionException dejaFerme) {
            // Connexion terminée : la commande est ignorée.
        }
    }

    public void fermer() {
        fermeParUtilisateur = true;
        Socket s = socket;
        if (s != null) {
            try {
                s.close();
            } catch (IOException ignored) {
            }
        }
    }
}
