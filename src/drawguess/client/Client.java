package drawguess.client;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import javax.swing.SwingUtilities;

import static java.nio.charset.StandardCharsets.UTF_8;

// Partie réseau du client.
// - un thread d'écoute qui lit les messages du serveur
// - un executor (1 thread) pour envoyer, comme ça l'interface ne bloque jamais
// L'interface Swing est mise à jour seulement avec SwingUtilities.invokeLater
public class Client {

    private DrawGuess fenetre;
    private ExecutorService envois = Executors.newSingleThreadExecutor();

    // volatile car utilisés par plusieurs threads
    private volatile Socket socket;
    private volatile PrintWriter sortie;
    private volatile boolean fermeParLeJoueur = false;

    public Client(DrawGuess fenetre) {
        this.fenetre = fenetre;
    }

    public void connecter(String adresse, int port, String pseudo) {
        Thread ecoute = new Thread(() -> ecouter(adresse, port, pseudo));
        ecoute.setDaemon(true);
        ecoute.start();
    }

    private void ecouter(String adresse, int port, String pseudo) {
        String erreur = null;
        boolean connecte = false;
        try {
            socket = new Socket();
            socket.connect(new InetSocketAddress(adresse, port), 4000);   // 4 s max
            socket.setTcpNoDelay(true);
            connecte = true;

            BufferedReader entree = new BufferedReader(new InputStreamReader(socket.getInputStream(), UTF_8));
            sortie = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), UTF_8), true);
            sortie.println(pseudo);

            String ligne;
            while ((ligne = entree.readLine()) != null) {
                String message = ligne;
                SwingUtilities.invokeLater(() -> fenetre.recevoir(this, message));
            }
        } catch (IOException e) {
            if (!fermeParLeJoueur) {
                if (connecte) {
                    erreur = "Connexion perdue avec le serveur.";
                } else {
                    erreur = "Impossible de joindre le serveur " + adresse + ":" + port + ".";
                }
            }
        } finally {
            fermer();
            envois.shutdown();
            String raison = erreur;
            SwingUtilities.invokeLater(() -> fenetre.deconnecte(this, raison));
        }
    }

    public void envoyer(String ligne) {
        try {
            envois.execute(() -> {
                if (sortie != null) {
                    sortie.println(ligne);
                }
            });
        } catch (RejectedExecutionException e) {
            // la connexion est déjà fermée
        }
    }

    public void deconnecter() {
        fermeParLeJoueur = true;
        fermer();
    }

    private void fermer() {
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException e) {
            // rien
        }
    }
}
