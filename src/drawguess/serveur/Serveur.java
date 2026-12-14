package drawguess.serveur;

import drawguess.commun.Protocole;

import java.io.IOException;
import java.net.*;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class Serveur {

    public static void main(String[] args) throws IOException {
        int port = Protocole.PORT;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }

        Jeu jeu = new Jeu();
        // un thread du pool pour chaque joueur connecté
        ExecutorService pool = Executors.newCachedThreadPool();

        ServerSocket serveur = new ServerSocket(port);
        System.out.println("Serveur DrawGuess lancé sur le port " + port);
        afficherAdresses(port);

        while (true) {
            Socket socket = serveur.accept();
            socket.setTcpNoDelay(true);
            pool.execute(new ClientHandler(socket, jeu));
        }
    }

    // affiche les adresses IP du PC pour que les autres puissent se connecter
    private static void afficherAdresses(int port) {
        System.out.println("Sur ce PC : localhost:" + port);
        try {
            for (NetworkInterface carte : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!carte.isUp() || carte.isLoopback()) {
                    continue;
                }
                for (InetAddress adresse : Collections.list(carte.getInetAddresses())) {
                    if (adresse instanceof Inet4Address) {
                        System.out.println("Depuis un autre PC : " + adresse.getHostAddress() + ":" + port);
                    }
                }
            }
        } catch (SocketException e) {
            System.out.println("Impossible de lire les adresses IP");
        }
    }
}
