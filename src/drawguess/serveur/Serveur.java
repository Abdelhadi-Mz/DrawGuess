package drawguess.serveur;

import drawguess.commun.Protocole;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.util.Collections;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Lance le serveur DrawGuess : java -cp out drawguess.serveur.Serveur [port] */
public class Serveur {

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Protocole.PORT;
        Jeu jeu = new Jeu();   // démarre aussi le thread horloge
        // Pool de threads : un thread de lecture par joueur connecté.
        ExecutorService pool = Executors.newCachedThreadPool();
        try (ServerSocket accueil = new ServerSocket(port)) {
            System.out.println("Serveur DrawGuess en écoute sur le port " + port);
            afficherAdresses(port);
            while (true) {
                Socket socket = accueil.accept();
                socket.setTcpNoDelay(true);   // les traits partent tout de suite
                pool.execute(new ClientHandler(socket, jeu));
            }
        } finally {
            pool.shutdownNow();
        }
    }

    private static void afficherAdresses(int port) {
        System.out.println("Adresse à taper dans les clients :");
        System.out.println("  sur ce PC          : localhost:" + port);
        try {
            for (NetworkInterface carte : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!carte.isUp() || carte.isLoopback() || carte.isVirtual()) continue;
                for (InetAddress adresse : Collections.list(carte.getInetAddresses())) {
                    if (adresse instanceof Inet4Address) {
                        System.out.println("  depuis un autre PC : " + adresse.getHostAddress() + ":" + port);
                    }
                }
            }
        } catch (SocketException e) {
            System.out.println("  (adresses réseau indisponibles : " + e.getMessage() + ")");
        }
    }
}
