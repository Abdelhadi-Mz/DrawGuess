import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * L'état de la partie, partagé par tous les threads du serveur.
 *
 * Qui appelle ce code ?
 *  - les threads de lecture des clients (un par joueur) : messages, traits, choix du mot ;
 *  - le thread "horloge" : une fois par seconde, il fait avancer le chrono et change de phase.
 * Toutes les méthodes publiques sont synchronized : un seul thread à la fois modifie la partie.
 * Les envois ne bloquent jamais (chaque joueur a sa propre file d'envoi, voir ClientHandler).
 */
public class Jeu {
    enum Phase { LOBBY, CHOIX, DESSIN, FIN_TOUR, FIN_PARTIE }

    static final int MANCHES = 3;            // chaque joueur dessine une fois par manche
    static final int JOUEURS_MIN = 2;
    static final int DUREE_CHOIX = 15;       // secondes
    static final int DUREE_DESSIN = 80;
    static final int DUREE_FIN_TOUR = 6;
    static final int DUREE_FIN_PARTIE = 12;
    static final int TRAITS_MAX = 30000;
    static final int LARGEUR = 1000;         // taille logique du dessin, la même sur tous les écrans
    static final int HAUTEUR = 700;     // historique gardé pour ceux qui arrivent en cours de tour

    private static final class Joueur {
        final String pseudo;
        final ClientHandler canal;
        int score;
        boolean trouve;

        Joueur(String pseudo, ClientHandler canal) {
            this.pseudo = pseudo;
            this.canal = canal;
        }
    }

    private final Map<String, Joueur> joueurs = new LinkedHashMap<>();
    private final List<String> traits = new ArrayList<>();
    private final Deque<String> aDessiner = new ArrayDeque<>();
    private final Random hasard = new Random();

    private Phase phase = Phase.LOBBY;
    private int secondes;
    private int dureePhase;
    private int manche;
    private String hote;
    private String dessinateur;
    private String mot;
    private boolean[] revele;
    private List<String> propositions = new ArrayList<>();
    private boolean motsPerso = true;   // le dessinateur peut écrire son propre mot (réglé par l'hôte)

    public Jeu() {
        ScheduledExecutorService horloge = Executors.newSingleThreadScheduledExecutor(tache -> {
            Thread t = new Thread(tache, "horloge-jeu");
            t.setDaemon(true);
            return t;
        });
        horloge.scheduleAtFixedRate(this::tick, 1, 1, TimeUnit.SECONDS);
    }

    // ───────────────────────────── Arrivées et départs ─────────────────────────────

    public synchronized boolean rejoindre(String pseudo, ClientHandler canal) {
        if (joueurs.containsKey(pseudo)) return false;
        Joueur j = new Joueur(pseudo, canal);
        joueurs.put(pseudo, j);
        if (hote == null) hote = pseudo;

        canal.envoyer("WELCOME " + pseudo);
        canal.envoyer("OPTION PERSO " + (motsPerso ? 1 : 0));
        envoyerEtat(j);
        diffuser("SYS " + pseudo + " a rejoint la partie.");
        envoyerJoueurs();
        return true;
    }

    public synchronized void quitter(String pseudo) {
        if (joueurs.remove(pseudo) == null) return;
        aDessiner.remove(pseudo);
        if (pseudo.equals(hote)) {
            hote = joueurs.isEmpty() ? null : joueurs.keySet().iterator().next();
        }
        diffuser("SYS " + pseudo + " a quitté la partie.");

        if (phase != Phase.LOBBY && joueurs.size() < JOUEURS_MIN) {
            retourLobby("Pas assez de joueurs : retour à la salle d'attente.");
        } else if (pseudo.equals(dessinateur) && (phase == Phase.CHOIX || phase == Phase.DESSIN)) {
            finTour("Le dessinateur est parti.");
        } else if (phase == Phase.DESSIN && tousOntTrouve()) {
            finTour("Tout le monde a trouvé !");
        }
        envoyerJoueurs();
    }

    // ───────────────────────────── Actions des joueurs ─────────────────────────────

    public synchronized void demarrer(String pseudo) {
        if (!pseudo.equals(hote) || phase != Phase.LOBBY) return;
        if (joueurs.size() < JOUEURS_MIN) {
            envoyerA(pseudo, "SYS Il faut au moins " + JOUEURS_MIN + " joueurs pour commencer.");
            return;
        }
        for (Joueur j : joueurs.values()) j.score = 0;
        manche = 1;
        aDessiner.clear();
        aDessiner.addAll(joueurs.keySet());
        diffuser("SYS La partie commence : " + MANCHES + " manches !");
        tourSuivant();
    }

    public synchronized void choisir(String pseudo, int index) {
        if (phase != Phase.CHOIX || !pseudo.equals(dessinateur)) return;
        if (index < 0 || index >= propositions.size()) return;
        commencerDessin(propositions.get(index));
    }

    /** Le dessinateur écrit son propre mot au lieu de choisir parmi les 3 propositions. */
    public synchronized void choisirPerso(String pseudo, String saisi) {
        if (phase != Phase.CHOIX || !pseudo.equals(dessinateur)) return;
        if (!motsPerso) {
            envoyerA(pseudo, "CUSTOMERR Les mots personnalisés sont désactivés par l'hôte.");
            return;
        }
        String m = saisi.strip().toLowerCase(Locale.ROOT);
        if (!motValide(m)) {
            envoyerA(pseudo, "CUSTOMERR Un seul mot de 3 à 20 lettres (tirets permis, ex. arc-en-ciel).");
            return;
        }
        diffuser("SYS " + pseudo + " a choisi son propre mot !");
        commencerDessin(m);
    }

    /** L'hôte active ou désactive les mots personnalisés, dans le salon uniquement. */
    public synchronized void changerMotsPerso(String pseudo, boolean actif) {
        if (!pseudo.equals(hote) || phase != Phase.LOBBY || actif == motsPerso) return;
        motsPerso = actif;
        diffuser("OPTION PERSO " + (actif ? 1 : 0));
        diffuser("SYS Mots personnalisés " + (actif ? "activés" : "désactivés") + " par l'hôte.");
    }

    /** Lettres seulement (accents compris), 3 à 20 caractères, tirets entre les morceaux. */
    static boolean motValide(String m) {
        return m.length() >= 3 && m.length() <= 20 && m.matches("\\p{L}+(-\\p{L}+)*");
    }

    /** Un trait du dessinateur : on le garde (pour les retardataires) et on l'envoie aux autres. */
    public synchronized void dessiner(String pseudo, String trait) {
        if (phase != Phase.DESSIN || !pseudo.equals(dessinateur)) return;
        if (traits.size() < TRAITS_MAX) traits.add(trait);
        diffuserSauf(pseudo, trait);
    }

    public synchronized void effacer(String pseudo) {
        if (phase != Phase.DESSIN || !pseudo.equals(dessinateur)) return;
        traits.clear();
        diffuserSauf(pseudo, "CLEAR");
    }

    public synchronized void message(String pseudo, String texte) {
        Joueur j = joueurs.get(pseudo);
        if (j == null) return;

        if (phase != Phase.DESSIN) {
            diffuser("CHAT " + pseudo + "\t" + texte);
            return;
        }
        if (pseudo.equals(dessinateur)) {
            if (normaliser(texte).contains(normaliser(mot))) {
                envoyerA(pseudo, "SYS Pas le droit d'écrire le mot !");
            } else {
                diffuser("CHAT " + pseudo + "\t" + texte);
            }
            return;
        }
        if (j.trouve) {
            // Ceux qui ont trouvé discutent entre eux sans donner la réponse aux autres.
            for (Joueur autre : joueurs.values()) {
                if (autre.trouve || autre.pseudo.equals(dessinateur)) {
                    autre.canal.envoyer("CHATOK " + pseudo + "\t" + texte);
                }
            }
            return;
        }

        String essai = normaliser(texte);
        String cible = normaliser(mot);
        if (essai.equals(cible)) {
            j.trouve = true;
            int points = 50 + 10 * Math.round(25f * secondes / DUREE_DESSIN);   // 50 à 300 selon la rapidité
            j.score += points;
            Joueur d = joueurs.get(dessinateur);
            if (d != null) d.score += 50;
            diffuser("GOOD " + pseudo + " a trouvé le mot ! (+" + points + ")");
            j.canal.envoyer("WORD " + mot);
            envoyerJoueurs();
            if (tousOntTrouve()) finTour("Tout le monde a trouvé !");
        } else {
            diffuser("CHAT " + pseudo + "\t" + texte);
            if (cible.length() >= 4 && distance(essai, cible) == 1) {
                j.canal.envoyer("CLOSE « " + texte + " » est très proche !");
            }
        }
    }

    // ───────────────────────────── Thread horloge ─────────────────────────────

    private void tick() {
        // Une exception non attrapée arrêterait la tâche répétée pour toujours.
        try {
            avancer();
        } catch (RuntimeException e) {
            e.printStackTrace();
        }
    }

    private synchronized void avancer() {
        if (phase == Phase.LOBBY) return;
        secondes--;
        diffuser("TIME " + Math.max(secondes, 0) + " " + dureePhase);

        if (phase == Phase.DESSIN) {
            // Indices : une lettre à mi-temps, une autre aux trois quarts.
            if (secondes == DUREE_DESSIN / 2 || (secondes == DUREE_DESSIN / 4 && mot.length() >= 5)) {
                revelerUneLettre();
            }
            if (secondes <= 0) finTour("Temps écoulé !");
        } else if (secondes <= 0) {
            if (phase == Phase.CHOIX) {
                commencerDessin(propositions.get(hasard.nextInt(propositions.size())));
            } else if (phase == Phase.FIN_TOUR) {
                tourSuivant();
            } else if (phase == Phase.FIN_PARTIE) {
                retourLobby(null);
            }
        }
    }

    // ───────────────────────────── Enchaînement des phases ─────────────────────────────

    private void tourSuivant() {
        if (joueurs.size() < JOUEURS_MIN) {
            retourLobby("Pas assez de joueurs : retour à la salle d'attente.");
            return;
        }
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
            String suivant = aDessiner.poll();
            if (joueurs.containsKey(suivant)) dessinateur = suivant;
        }

        mot = null;
        traits.clear();
        for (Joueur j : joueurs.values()) j.trouve = false;
        propositions = Mots.tirer(3);
        changerPhase(Phase.CHOIX, DUREE_CHOIX);
        diffuser("CLEAR");
        diffuser("STATE CHOIX " + dessinateur + " " + manche + " " + MANCHES);
        envoyerA(dessinateur, "CHOOSE " + String.join(",", propositions));
        envoyerJoueurs();
    }

    private void commencerDessin(String choisi) {
        mot = choisi;
        revele = new boolean[mot.length()];
        for (int i = 0; i < mot.length(); i++) revele[i] = !Character.isLetter(mot.charAt(i));
        changerPhase(Phase.DESSIN, DUREE_DESSIN);
        diffuser("STATE DESSIN " + dessinateur + " " + manche + " " + MANCHES);
        envoyerA(dessinateur, "WORD " + mot);
        diffuserSauf(dessinateur, "HINT " + indice());
        diffuser("SYS " + dessinateur + " dessine !");
    }

    private void finTour(String raison) {
        changerPhase(Phase.FIN_TOUR, DUREE_FIN_TOUR);
        diffuser("STATE FIN_TOUR " + (mot == null ? "-" : mot));
        diffuser("SYS " + raison + (mot == null ? "" : " Le mot était « " + mot + " »."));
        for (Joueur j : joueurs.values()) j.trouve = false;
        envoyerJoueurs();
    }

    private void finPartie() {
        dessinateur = null;
        changerPhase(Phase.FIN_PARTIE, DUREE_FIN_PARTIE);
        List<Joueur> classement = new ArrayList<>(joueurs.values());
        classement.sort((a, b) -> b.score - a.score);
        StringBuilder podium = new StringBuilder("PODIUM ");
        for (int i = 0; i < classement.size(); i++) {
            if (i > 0) podium.append(';');
            podium.append(classement.get(i).pseudo).append(',').append(classement.get(i).score);
        }
        diffuser("STATE FIN_PARTIE");
        diffuser(podium.toString());
        boolean egalite = classement.size() > 1 && classement.get(1).score == classement.get(0).score;
        diffuser("SYS Partie terminée ! " + (egalite ? "Égalité en tête !" : "Bravo " + classement.get(0).pseudo + " !"));
        envoyerJoueurs();
    }

    private void retourLobby(String raison) {
        phase = Phase.LOBBY;
        dessinateur = null;
        mot = null;
        traits.clear();
        aDessiner.clear();
        for (Joueur j : joueurs.values()) j.trouve = false;
        diffuser("CLEAR");
        diffuser("STATE LOBBY");
        if (raison != null) diffuser("SYS " + raison);
        envoyerJoueurs();
    }

    private void changerPhase(Phase nouvelle, int duree) {
        phase = nouvelle;
        secondes = duree;
        dureePhase = duree;
        diffuser("TIME " + secondes + " " + dureePhase);
    }

    /** Ce qu'un joueur qui arrive doit savoir pour afficher la partie en cours. */
    private void envoyerEtat(Joueur j) {
        ClientHandler c = j.canal;
        switch (phase) {
            case LOBBY:
                c.envoyer("STATE LOBBY");
                break;
            case CHOIX:
                c.envoyer("STATE CHOIX " + dessinateur + " " + manche + " " + MANCHES);
                break;
            case DESSIN:
                c.envoyer("STATE DESSIN " + dessinateur + " " + manche + " " + MANCHES);
                c.envoyer("HINT " + indice());
                for (String t : traits) c.envoyer(t);
                break;
            case FIN_TOUR:
                c.envoyer("STATE FIN_TOUR " + (mot == null ? "-" : mot));
                break;
            case FIN_PARTIE:
                c.envoyer("STATE FIN_PARTIE");
                break;
        }
        if (phase != Phase.LOBBY) c.envoyer("TIME " + secondes + " " + dureePhase);
    }

    // ───────────────────────────── Outils ─────────────────────────────

    private boolean tousOntTrouve() {
        for (Joueur j : joueurs.values()) {
            if (!j.pseudo.equals(dessinateur) && !j.trouve) return false;
        }
        return true;
    }

    private void revelerUneLettre() {
        List<Integer> cachees = new ArrayList<>();
        for (int i = 0; i < revele.length; i++) if (!revele[i]) cachees.add(i);
        if (cachees.size() <= 1) return;   // on ne donne jamais la dernière lettre
        revele[cachees.get(hasard.nextInt(cachees.size()))] = true;
        for (Joueur j : joueurs.values()) {
            if (!j.pseudo.equals(dessinateur) && !j.trouve) j.canal.envoyer("HINT " + indice());
        }
    }

    /** "maison" avec le 'a' révélé donne "_ A _ _ _ _". */
    private String indice() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mot.length(); i++) {
            if (i > 0) sb.append(' ');
            sb.append(revele[i] ? Character.toUpperCase(mot.charAt(i)) : '_');
        }
        return sb.toString();
    }

    /** Ignore majuscules, accents et tirets : "Arc en ciel" = "arc-en-ciel", "oeuf" = "œuf". */
    static String normaliser(String s) {
        String t = s.toLowerCase(Locale.ROOT).replace("œ", "oe").replace("æ", "ae");
        t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return t.replaceAll("[^a-z0-9]", "");
    }

    /** Nombre de lettres à changer pour passer de a à b (distance de Levenshtein). */
    static int distance(String a, String b) {
        int[] avant = new int[b.length() + 1];
        int[] courant = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) avant[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            courant[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cout = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                courant[j] = Math.min(Math.min(courant[j - 1] + 1, avant[j] + 1), avant[j - 1] + cout);
            }
            int[] t = avant;
            avant = courant;
            courant = t;
        }
        return avant[b.length()];
    }

    /** Ligne "PLAYERS pseudo,score,drapeaux;..."  drapeaux : H = hôte, D = dessine, G = a trouvé. */
    private void envoyerJoueurs() {
        StringBuilder sb = new StringBuilder("PLAYERS ");
        boolean premier = true;
        for (Joueur j : joueurs.values()) {
            if (!premier) sb.append(';');
            premier = false;
            String drapeaux = (j.pseudo.equals(hote) ? "H" : "")
                + (j.pseudo.equals(dessinateur) && phase != Phase.FIN_PARTIE ? "D" : "")
                + (j.trouve ? "G" : "");
            sb.append(j.pseudo).append(',').append(j.score).append(',').append(drapeaux.isEmpty() ? "-" : drapeaux);
        }
        diffuser(sb.toString());
    }

    private void diffuser(String ligne) {
        for (Joueur j : joueurs.values()) j.canal.envoyer(ligne);
    }

    private void diffuserSauf(String pseudo, String ligne) {
        for (Joueur j : joueurs.values()) {
            if (!j.pseudo.equals(pseudo)) j.canal.envoyer(ligne);
        }
    }

    private void envoyerA(String pseudo, String ligne) {
        Joueur j = joueurs.get(pseudo);
        if (j != null) j.canal.envoyer(ligne);
    }
}
