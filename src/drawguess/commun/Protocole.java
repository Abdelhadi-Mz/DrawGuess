package drawguess.commun;

// Constantes utilisées par le client ET le serveur
public class Protocole {

    public static final int PORT = 5000;

    // taille de la feuille de dessin (les coordonnées des traits sont dans ce repère)
    public static final int LARGEUR = 1000;
    public static final int HAUTEUR = 700;

    public static final int JOUEURS_MIN = 2;

    // un mot perso : que des lettres, entre 3 et 20, avec des tirets possibles (ex: arc-en-ciel)
    public static boolean motValide(String mot) {
        if (mot.length() < 3 || mot.length() > 20) {
            return false;
        }
        return mot.matches("\\p{L}+(-\\p{L}+)*");
    }
}
