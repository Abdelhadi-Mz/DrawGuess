package drawguess.serveur;

// Un joueur connecté au serveur
public class Joueur {

    private String pseudo;
    private ClientHandler connexion;
    private int score = 0;
    private boolean aTrouve = false;

    public Joueur(String pseudo, ClientHandler connexion) {
        this.pseudo = pseudo;
        this.connexion = connexion;
    }

    public void envoyer(String ligne) {
        connexion.envoyer(ligne);
    }

    public String getPseudo() {
        return pseudo;
    }

    public int getScore() {
        return score;
    }

    public void setScore(int score) {
        this.score = score;
    }

    public void ajouterPoints(int points) {
        score += points;
    }

    public boolean aTrouve() {
        return aTrouve;
    }

    public void setATrouve(boolean aTrouve) {
        this.aTrouve = aTrouve;
    }
}
