package drawguess.serveur;

import drawguess.commun.Protocole;

import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

// Contient tout l'état de la partie.
// Plusieurs threads l'utilisent en même temps (un par joueur + le thread horloge),
// donc toutes les méthodes publiques sont synchronized.
public class Jeu {

    enum Phase { LOBBY, CHOIX, DESSIN, FIN_TOUR, FIN_PARTIE }

    static final int MANCHES = 3;
    // durées en secondes
    static final int DUREE_CHOIX = 15;
    static final int DUREE_DESSIN = 80;
    static final int DUREE_FIN_TOUR = 6;
    static final int DUREE_FIN_PARTIE = 12;
    static final int TRAITS_MAX = 30000;

    private Map<String, Joueur> joueurs = new LinkedHashMap<>();
    private List<String> traits = new ArrayList<>();       // pour ceux qui arrivent pendant un dessin
    private List<String> aDessiner = new ArrayList<>();    // ceux qui n'ont pas encore dessiné dans la manche
    private Random random = new Random();

    private Phase phase = Phase.LOBBY;
    private int secondes;
    private int dureePhase;
    private int manche;
    private String hote;
    private String dessinateur;
    private String mot;
    private boolean[] lettresVisibles;
    private List<String> propositions = new ArrayList<>();
    private boolean motsPerso = true;

    public Jeu() {
        // thread horloge : appelle tick() toutes les secondes
        ScheduledExecutorService horloge = Executors.newSingleThreadScheduledExecutor();
        horloge.scheduleAtFixedRate(this::tick, 1, 1, TimeUnit.SECONDS);
    }

    // ---------- arrivée / départ ----------

    public synchronized boolean rejoindre(String pseudo, ClientHandler connexion) {
        if (joueurs.containsKey(pseudo)) {
            return false;
        }
        Joueur j = new Joueur(pseudo, connexion);
        joueurs.put(pseudo, j);
        if (hote == null) {
            hote = pseudo;
        }

        j.envoyer("WELCOME " + pseudo);
        j.envoyer("OPTION PERSO " + (motsPerso ? 1 : 0));
        envoyerEtat(j);
        diffuser("SYS " + pseudo + " a rejoint la partie.");
        envoyerJoueurs();
        return true;
    }

    public synchronized void quitter(String pseudo) {
        if (joueurs.remove(pseudo) == null) {
            return;
        }
        aDessiner.remove(pseudo);
        if (pseudo.equals(hote)) {
            // le joueur suivant devient l'hôte
            hote = null;
            if (!joueurs.isEmpty()) {
                hote = joueurs.keySet().iterator().next();
            }
        }
        diffuser("SYS " + pseudo + " a quitté la partie.");

        if (phase != Phase.LOBBY && joueurs.size() < Protocole.JOUEURS_MIN) {
            retourLobby("Pas assez de joueurs : retour à la salle d'attente.");
        } else if (pseudo.equals(dessinateur) && (phase == Phase.CHOIX || phase == Phase.DESSIN)) {
            finTour("Le dessinateur est parti.");
        } else if (phase == Phase.DESSIN && tousOntTrouve()) {
            finTour("Tout le monde a trouvé !");
        }
        envoyerJoueurs();
    }

    // ---------- actions des joueurs ----------

    public synchronized void demarrer(String pseudo) {
        if (!pseudo.equals(hote) || phase != Phase.LOBBY) {
            return;
        }
        if (joueurs.size() < Protocole.JOUEURS_MIN) {
            envoyerA(pseudo, "SYS Il faut au moins " + Protocole.JOUEURS_MIN + " joueurs pour commencer.");
            return;
        }
        for (Joueur j : joueurs.values()) {
            j.setScore(0);
        }
        manche = 1;
        aDessiner.clear();
        aDessiner.addAll(joueurs.keySet());
        diffuser("SYS La partie commence : " + MANCHES + " manches !");
        tourSuivant();
    }

    public synchronized void choisir(String pseudo, int numero) {
        if (phase != Phase.CHOIX || !pseudo.equals(dessinateur)) {
            return;
        }
        if (numero < 0 || numero >= propositions.size()) {
            return;
        }
        commencerDessin(propositions.get(numero));
    }

    // le dessinateur écrit son propre mot
    public synchronized void choisirPerso(String pseudo, String texte) {
        if (phase != Phase.CHOIX || !pseudo.equals(dessinateur)) {
            return;
        }
        if (!motsPerso) {
            envoyerA(pseudo, "CUSTOMERR Les mots personnalisés sont désactivés par l'hôte.");
            return;
        }
        String m = texte.trim().toLowerCase();
        if (!Protocole.motValide(m)) {
            envoyerA(pseudo, "CUSTOMERR Un seul mot de 3 à 20 lettres (tirets permis, ex. arc-en-ciel).");
            return;
        }
        diffuser("SYS " + pseudo + " a choisi son propre mot !");
        commencerDessin(m);
    }

    // seulement l'hôte, et seulement dans le salon
    public synchronized void changerMotsPerso(String pseudo, boolean actif) {
        if (!pseudo.equals(hote) || phase != Phase.LOBBY || actif == motsPerso) {
            return;
        }
        motsPerso = actif;
        diffuser("OPTION PERSO " + (actif ? 1 : 0));
        diffuser("SYS Mots personnalisés " + (actif ? "activés" : "désactivés") + " par l'hôte.");
    }

    public synchronized void dessiner(String pseudo, String trait) {
        if (phase != Phase.DESSIN || !pseudo.equals(dessinateur)) {
            return;
        }
        if (traits.size() < TRAITS_MAX) {
            traits.add(trait);
        }
        diffuserSauf(pseudo, trait);
    }

    public synchronized void effacer(String pseudo) {
        if (phase != Phase.DESSIN || !pseudo.equals(dessinateur)) {
            return;
        }
        traits.clear();
        diffuserSauf(pseudo, "CLEAR");
    }

    public synchronized void message(String pseudo, String texte) {
        Joueur j = joueurs.get(pseudo);
        if (j == null) {
            return;
        }

        // en dehors du dessin c'est juste un chat normal
        if (phase != Phase.DESSIN) {
            diffuser("CHAT " + pseudo + "\t" + texte);
            return;
        }

        // le dessinateur n'a pas le droit d'écrire le mot
        if (pseudo.equals(dessinateur)) {
            if (normaliser(texte).contains(normaliser(mot))) {
                envoyerA(pseudo, "SYS Pas le droit d'écrire le mot !");
            } else {
                diffuser("CHAT " + pseudo + "\t" + texte);
            }
            return;
        }

        // ceux qui ont déjà trouvé parlent seulement entre eux (sinon ils donnent la réponse)
        if (j.aTrouve()) {
            for (Joueur autre : joueurs.values()) {
                if (autre.aTrouve() || autre.getPseudo().equals(dessinateur)) {
                    autre.envoyer("CHATOK " + pseudo + "\t" + texte);
                }
            }
            return;
        }

        String essai = normaliser(texte);
        String reponse = normaliser(mot);
        if (essai.equals(reponse)) {
            j.setATrouve(true);
            // plus on trouve vite, plus on gagne (entre 50 et 300)
            int points = 50 + 10 * Math.round(25f * secondes / DUREE_DESSIN);
            j.ajouterPoints(points);
            Joueur d = joueurs.get(dessinateur);
            if (d != null) {
                d.ajouterPoints(50);
            }
            diffuser("GOOD " + pseudo + " a trouvé le mot ! (+" + points + ")");
            j.envoyer("WORD " + mot);
            envoyerJoueurs();
            if (tousOntTrouve()) {
                finTour("Tout le monde a trouvé !");
            }
        } else {
            diffuser("CHAT " + pseudo + "\t" + texte);
            // à une lettre près -> on prévient seulement ce joueur
            if (reponse.length() >= 4 && distance(essai, reponse) == 1) {
                j.envoyer("CLOSE « " + texte + " » est très proche !");
            }
        }
    }

    // ---------- horloge ----------

    private void tick() {
        // si une exception sort d'ici, le ScheduledExecutorService arrête la tâche
        // et le chrono ne marche plus, donc on attrape tout
        try {
            seconde();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private synchronized void seconde() {
        if (phase == Phase.LOBBY) {
            return;
        }
        secondes--;
        diffuser("TIME " + Math.max(secondes, 0) + " " + dureePhase);

        if (phase == Phase.DESSIN) {
            // indices : une lettre à la moitié du temps, une autre au quart
            if (secondes == DUREE_DESSIN / 2) {
                revelerLettre();
            }
            if (secondes == DUREE_DESSIN / 4 && mot.length() >= 5) {
                revelerLettre();
            }
            if (secondes <= 0) {
                finTour("Temps écoulé !");
            }
        } else if (secondes <= 0) {
            if (phase == Phase.CHOIX) {
                // il n'a pas choisi -> mot au hasard
                commencerDessin(propositions.get(random.nextInt(propositions.size())));
            } else if (phase == Phase.FIN_TOUR) {
                tourSuivant();
            } else if (phase == Phase.FIN_PARTIE) {
                retourLobby(null);
            }
        }
    }

    // ---------- les phases ----------

    private void tourSuivant() {
        if (joueurs.size() < Protocole.JOUEURS_MIN) {
            retourLobby("Pas assez de joueurs : retour à la salle d'attente.");
            return;
        }

        // on cherche le prochain dessinateur (qui est encore connecté)
        dessinateur = null;
        while (dessinateur == null) {
            if (aDessiner.isEmpty()) {
                manche++;
                if (manche > MANCHES) {
                    finPartie();
                    return;
                }
                aDessiner.addAll(joueurs.keySet());
            }
            String suivant = aDessiner.remove(0);
            if (joueurs.containsKey(suivant)) {
                dessinateur = suivant;
            }
        }

        mot = null;
        traits.clear();
        for (Joueur j : joueurs.values()) {
            j.setATrouve(false);
        }
        propositions = Mots.tirer(3);
        changerPhase(Phase.CHOIX, DUREE_CHOIX);
        diffuser("CLEAR");
        diffuser("STATE CHOIX " + dessinateur + " " + manche + " " + MANCHES);
        envoyerA(dessinateur, "CHOOSE " + String.join(",", propositions));
        envoyerJoueurs();
    }

    private void commencerDessin(String motChoisi) {
        mot = motChoisi;
        // les tirets sont visibles dès le début, pas les lettres
        lettresVisibles = new boolean[mot.length()];
        for (int i = 0; i < mot.length(); i++) {
            lettresVisibles[i] = !Character.isLetter(mot.charAt(i));
        }
        changerPhase(Phase.DESSIN, DUREE_DESSIN);
        diffuser("STATE DESSIN " + dessinateur + " " + manche + " " + MANCHES);
        envoyerA(dessinateur, "WORD " + mot);
        diffuserSauf(dessinateur, "HINT " + indice());
        diffuser("SYS " + dessinateur + " dessine !");
    }

    private void finTour(String raison) {
        changerPhase(Phase.FIN_TOUR, DUREE_FIN_TOUR);
        if (mot == null) {
            diffuser("STATE FIN_TOUR -");
            diffuser("SYS " + raison);
        } else {
            diffuser("STATE FIN_TOUR " + mot);
            diffuser("SYS " + raison + " Le mot était « " + mot + " ».");
        }
        for (Joueur j : joueurs.values()) {
            j.setATrouve(false);
        }
        envoyerJoueurs();
    }

    private void finPartie() {
        dessinateur = null;
        changerPhase(Phase.FIN_PARTIE, DUREE_FIN_PARTIE);

        // classement du meilleur au moins bon
        List<Joueur> classement = new ArrayList<>(joueurs.values());
        classement.sort((a, b) -> b.getScore() - a.getScore());

        String podium = "PODIUM ";
        for (int i = 0; i < classement.size(); i++) {
            if (i > 0) {
                podium += ";";
            }
            podium += classement.get(i).getPseudo() + "," + classement.get(i).getScore();
        }
        diffuser("STATE FIN_PARTIE");
        diffuser(podium);

        Joueur premier = classement.get(0);
        if (classement.size() > 1 && classement.get(1).getScore() == premier.getScore()) {
            diffuser("SYS Partie terminée ! Égalité en tête !");
        } else {
            diffuser("SYS Partie terminée ! Bravo " + premier.getPseudo() + " !");
        }
        envoyerJoueurs();
    }

    private void retourLobby(String raison) {
        phase = Phase.LOBBY;
        dessinateur = null;
        mot = null;
        traits.clear();
        aDessiner.clear();
        for (Joueur j : joueurs.values()) {
            j.setATrouve(false);
        }
        diffuser("CLEAR");
        diffuser("STATE LOBBY");
        if (raison != null) {
            diffuser("SYS " + raison);
        }
        envoyerJoueurs();
    }

    private void changerPhase(Phase nouvelle, int duree) {
        phase = nouvelle;
        secondes = duree;
        dureePhase = duree;
        diffuser("TIME " + secondes + " " + dureePhase);
    }

    // pour un joueur qui arrive en cours de partie
    private void envoyerEtat(Joueur j) {
        if (phase == Phase.LOBBY) {
            j.envoyer("STATE LOBBY");
            return;
        }
        if (phase == Phase.CHOIX) {
            j.envoyer("STATE CHOIX " + dessinateur + " " + manche + " " + MANCHES);
        } else if (phase == Phase.DESSIN) {
            j.envoyer("STATE DESSIN " + dessinateur + " " + manche + " " + MANCHES);
            j.envoyer("HINT " + indice());
            // on lui renvoie tout le dessin déjà fait
            for (String t : traits) {
                j.envoyer(t);
            }
        } else if (phase == Phase.FIN_TOUR) {
            j.envoyer("STATE FIN_TOUR " + (mot == null ? "-" : mot));
        } else {
            j.envoyer("STATE FIN_PARTIE");
        }
        j.envoyer("TIME " + secondes + " " + dureePhase);
    }

    // ---------- fonctions utiles ----------

    private boolean tousOntTrouve() {
        for (Joueur j : joueurs.values()) {
            if (!j.getPseudo().equals(dessinateur) && !j.aTrouve()) {
                return false;
            }
        }
        return true;
    }

    private void revelerLettre() {
        List<Integer> cachees = new ArrayList<>();
        for (int i = 0; i < lettresVisibles.length; i++) {
            if (!lettresVisibles[i]) {
                cachees.add(i);
            }
        }
        // on ne donne jamais la dernière lettre
        if (cachees.size() <= 1) {
            return;
        }
        int choix = cachees.get(random.nextInt(cachees.size()));
        lettresVisibles[choix] = true;
        for (Joueur j : joueurs.values()) {
            if (!j.getPseudo().equals(dessinateur) && !j.aTrouve()) {
                j.envoyer("HINT " + indice());
            }
        }
    }

    // ex : "maison" avec le A visible -> "_ A _ _ _ _"
    private String indice() {
        String res = "";
        for (int i = 0; i < mot.length(); i++) {
            if (i > 0) {
                res += " ";
            }
            if (lettresVisibles[i]) {
                res += Character.toUpperCase(mot.charAt(i));
            } else {
                res += "_";
            }
        }
        return res;
    }

    // enlève majuscules, accents, tirets et espaces pour comparer les réponses
    // ex : "Arc en ciel" et "arc-en-ciel" donnent la même chose
    static String normaliser(String s) {
        s = s.toLowerCase().replace("œ", "oe").replace("æ", "ae");
        s = Normalizer.normalize(s, Normalizer.Form.NFD);
        s = s.replaceAll("\\p{M}", "");        // enlève les accents
        return s.replaceAll("[^a-z0-9]", "");  // garde seulement lettres et chiffres
    }

    // distance de Levenshtein : nombre de lettres à changer pour passer de a à b
    static int distance(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            d[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            d[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cout = (a.charAt(i - 1) == b.charAt(j - 1)) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cout);
            }
        }
        return d[a.length()][b.length()];
    }

    // format : PLAYERS pseudo,score,drapeaux;...   (H = hôte, D = dessine, G = a trouvé)
    private void envoyerJoueurs() {
        String ligne = "PLAYERS ";
        boolean premier = true;
        for (Joueur j : joueurs.values()) {
            if (!premier) {
                ligne += ";";
            }
            premier = false;
            String drapeaux = "";
            if (j.getPseudo().equals(hote)) {
                drapeaux += "H";
            }
            if (j.getPseudo().equals(dessinateur) && phase != Phase.FIN_PARTIE) {
                drapeaux += "D";
            }
            if (j.aTrouve()) {
                drapeaux += "G";
            }
            if (drapeaux.isEmpty()) {
                drapeaux = "-";
            }
            ligne += j.getPseudo() + "," + j.getScore() + "," + drapeaux;
        }
        diffuser(ligne);
    }

    private void diffuser(String ligne) {
        for (Joueur j : joueurs.values()) {
            j.envoyer(ligne);
        }
    }

    private void diffuserSauf(String pseudo, String ligne) {
        for (Joueur j : joueurs.values()) {
            if (!j.getPseudo().equals(pseudo)) {
                j.envoyer(ligne);
            }
        }
    }

    private void envoyerA(String pseudo, String ligne) {
        Joueur j = joueurs.get(pseudo);
        if (j != null) {
            j.envoyer(ligne);
        }
    }
}
