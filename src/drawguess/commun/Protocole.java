package drawguess.commun;

/**
 * Ce que le client et le serveur doivent partager : le port, la taille de la feuille de dessin,
 * et les règles que les deux côtés vérifient (nombre de joueurs, mots personnalisés).
 *
 * Les messages échangés sont des lignes de texte UTF-8 ; leur liste complète est dans le README.
 */
public final class Protocole {
    private Protocole() {
    }

    /** Port TCP par défaut du serveur. */
    public static final int PORT = 5000;

    /** Taille logique de la feuille de dessin : les coordonnées des traits sont dans ce repère. */
    public static final int LARGEUR = 1000;
    public static final int HAUTEUR = 700;

    /** Nombre de joueurs nécessaire pour lancer une partie. */
    public static final int JOUEURS_MIN = 2;

    /** Mot personnalisé : lettres seulement (accents compris), 3 à 20 caractères, tirets entre les morceaux. */
    public static boolean motValide(String mot) {
        return mot.length() >= 3 && mot.length() <= 20 && mot.matches("\\p{L}+(-\\p{L}+)*");
    }
}
