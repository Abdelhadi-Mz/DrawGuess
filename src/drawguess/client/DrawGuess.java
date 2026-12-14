package drawguess.client;

import drawguess.commun.Protocole;

import java.awt.*;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;

/** Fenêtre du jeu DrawGuess : java -cp out drawguess.client.DrawGuess */
public final class DrawGuess {
    private static final Color[] COULEURS = {
        new Color(0x1B2559), new Color(0x868E96), new Color(0xE03131), new Color(0xF76707),
        new Color(0xFAB005), new Color(0x40C057), new Color(0x4263EB), new Color(0x7048E8), new Color(0x9C5D2E)
    };
    private static final String[] NOMS_COULEURS = {
        "Bleu nuit", "Gris", "Rouge", "Orange", "Jaune", "Vert", "Bleu", "Violet", "Marron"
    };
    private static final int[] TAILLES = {4, 10, 22};
    private static final int TAILLE_GOMME = 30;

    private final JFrame fenetre = new JFrame("DrawGuess");
    private final CardLayout cartes = new CardLayout();
    private final JPanel racine = new JPanel(cartes);

    // Écran de connexion
    private final Theme.ChampTexte champPseudo = new Theme.ChampTexte("Ex : Abdelhadi");
    private final Theme.ChampTexte champServeur = new Theme.ChampTexte("localhost");
    private final Theme.Bouton boutonConnexion = Theme.Bouton.principal("Jouer");
    private final JLabel erreurConnexion = Theme.label(" ", Font.BOLD, 13, Theme.ROUGE);

    // Écran de jeu
    private final JLabel labelManche = Theme.label("Salon", Font.BOLD, 13, Theme.BLEU_FONCE);
    private final JLabel labelMot = Theme.label("En attente…", Font.BOLD, 28, Theme.NUIT);
    private final JLabel labelSousMot = Theme.label(" ", Font.BOLD, 12, Theme.TEXTE_DOUX);
    private final Theme.Chrono chrono = new Theme.Chrono();
    private final JLabel labelChrono = Theme.label("–", Font.BOLD, 22, Theme.NUIT);
    private final JLabel labelSousChrono = Theme.label("Chrono", Font.BOLD, 12, Theme.TEXTE_DOUX);
    private final JPanel listeJoueurs = new JPanel();
    private final JLabel titreJoueurs = Theme.label("Joueurs", Font.BOLD, 16, Theme.NUIT);
    private final PanneauDessin dessin = new PanneauDessin();
    private final JPanel voile = new JPanel(new GridBagLayout()) {
        @Override
        protected void paintComponent(Graphics g) {
            g.setColor(new Color(27, 37, 89, 150));
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    };
    private final CardLayout cartesBarre = new CardLayout();
    private final JPanel barre = new JPanel(cartesBarre);
    private final JLabel labelInfoBarre = Theme.label(" ", Font.BOLD, 13, Theme.TEXTE_DOUX);
    private final ButtonGroup groupeCouleurs = new ButtonGroup();
    private final ButtonGroup groupeTailles = new ButtonGroup();
    private final List<Theme.Pastille> pastillesCouleur = new ArrayList<>();
    private final List<Theme.Pastille> pastillesTaille = new ArrayList<>();
    private final JTextPane chat = new JTextPane();
    private final Theme.ChampTexte saisie = new Theme.ChampTexte("Tape ta réponse…");
    // Gardés d'un affichage à l'autre du voile pour ne pas perdre ce que le dessinateur tape.
    private final Theme.ChampTexte champMotPerso = new Theme.ChampTexte("Ou écris ton propre mot…");
    private final JLabel erreurMotPerso = Theme.label(" ", Font.BOLD, 12, Theme.ROUGE);

    // État de la partie, tel que le serveur l'a décrit (lu et modifié uniquement sur le thread Swing)
    private Client client;
    private String monPseudo;
    private boolean enJeu;
    private String phase = "LOBBY";
    private String dessinateur;
    private String hote;
    private boolean jAiTrouve;
    private String derniereListe = "";
    private int nbJoueurs;
    private List<String> propositions = new ArrayList<>();
    private String motConnu;
    private String indice;
    private String motRevele;
    private String podium;
    private boolean motsPerso = true;
    private Color couleurChoisie = COULEURS[0];
    private int tailleChoisie = TAILLES[1];

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }
        SwingUtilities.invokeLater(DrawGuess::new);
    }

    public DrawGuess() {
        racine.add(ecranConnexion(), "connexion");
        racine.add(ecranJeu(), "jeu");
        fenetre.setContentPane(racine);
        fenetre.setIconImage(imageIcone());
        fenetre.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        fenetre.setMinimumSize(new Dimension(1120, 700));
        fenetre.setSize(1180, 760);
        fenetre.setLocationRelativeTo(null);
        fenetre.setVisible(true);
        champPseudo.requestFocusInWindow();
        champMotPerso.addActionListener(e -> envoyerMotPerso());
        champMotPerso.setPreferredSize(new Dimension(230, 40));
        erreurMotPerso.setHorizontalAlignment(SwingConstants.CENTER);
    }

    // ═════════════════════════════ Écran de connexion ═════════════════════════════

    private JPanel ecranConnexion() {
        JPanel fond = new JPanel(new GridBagLayout());
        fond.setBackground(Theme.BLEU);

        Theme.Carte carte = new Theme.Carte(null, 24, Theme.BLANC) {
            @Override
            public Dimension getPreferredSize() {
                return new Dimension(400, super.getPreferredSize().height);
            }
        };
        carte.setLayout(new BoxLayout(carte, BoxLayout.Y_AXIS));
        carte.setBorder(new EmptyBorder(32, 32, 28, 32));

        JLabel titre = Theme.label("DrawGuess", Font.BOLD, 32, Theme.BLEU);
        titre.setIcon(new Theme.Crayon(34, Theme.JAUNE));
        titre.setIconTextGap(12);
        JLabel sousTitre = Theme.label("Dessine, devine, gagne. Entre amis, en réseau.", Font.PLAIN, 14, Theme.TEXTE_DOUX);
        champServeur.setText("localhost");
        JLabel aide = Theme.label("localhost si le serveur tourne sur ce PC, sinon son IP.", Font.PLAIN, 12, Theme.TEXTE_DOUX);

        ajouter(carte, titre, 0);
        ajouter(carte, sousTitre, 8);
        ajouter(carte, Theme.label("Pseudo", Font.BOLD, 13, Theme.NUIT), 24);
        ajouter(carte, champPseudo, 6);
        ajouter(carte, Theme.label("Adresse du serveur", Font.BOLD, 13, Theme.NUIT), 14);
        ajouter(carte, champServeur, 6);
        ajouter(carte, aide, 6);
        ajouter(carte, erreurConnexion, 12);
        ajouter(carte, boutonConnexion, 8);

        boutonConnexion.addActionListener(e -> seConnecter());
        champPseudo.addActionListener(e -> seConnecter());
        champServeur.addActionListener(e -> seConnecter());
        fond.add(carte);
        return fond;
    }

    private static void ajouter(JPanel carte, JComponent c, int espaceAvant) {
        if (espaceAvant > 0) carte.add(Box.createVerticalStrut(espaceAvant));
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, c.getPreferredSize().height));
        carte.add(c);
    }

    private void seConnecter() {
        String pseudo = champPseudo.getText().trim();
        if (pseudo.isEmpty()) {
            erreurConnexion.setText("Choisis un pseudo.");
            return;
        }
        String adresse = champServeur.getText().trim();
        if (adresse.isEmpty()) adresse = "localhost";
        String hoteServeur = adresse;
        int port = Protocole.PORT;
        int deuxPoints = adresse.lastIndexOf(':');
        if (deuxPoints > 0) {
            hoteServeur = adresse.substring(0, deuxPoints);
            try {
                port = Integer.parseInt(adresse.substring(deuxPoints + 1));
            } catch (NumberFormatException e) {
                erreurConnexion.setText("Port invalide. Exemple : 192.168.1.20:5000");
                return;
            }
        }
        monPseudo = pseudo;
        erreurConnexion.setText(" ");
        boutonConnexion.setEnabled(false);
        boutonConnexion.setText("Connexion…");
        if (client != null) client.fermer();
        client = new Client(this);
        client.connecter(hoteServeur, port, pseudo);
    }

    // ═════════════════════════════ Écran de jeu ═════════════════════════════

    private JPanel ecranJeu() {
        JPanel ecran = new JPanel(new BorderLayout(0, 12));
        ecran.setBackground(Theme.BLEU);
        ecran.setBorder(new EmptyBorder(14, 14, 14, 14));
        ecran.add(barreDuHaut(), BorderLayout.NORTH);

        JPanel milieu = new JPanel(new BorderLayout(12, 0));
        milieu.setOpaque(false);
        milieu.add(carteJoueurs(), BorderLayout.WEST);
        milieu.add(carteDessin(), BorderLayout.CENTER);
        milieu.add(carteChat(), BorderLayout.EAST);
        ecran.add(milieu, BorderLayout.CENTER);
        return ecran;
    }

    private JPanel barreDuHaut() {
        JPanel haut = new JPanel(new BorderLayout(12, 0));
        haut.setOpaque(false);

        Theme.Carte gauche = new Theme.Carte(new FlowLayout(FlowLayout.LEFT, 10, 0), 16, Theme.BLANC);
        gauche.setBorder(new EmptyBorder(14, 10, 14, 16));
        JLabel logo = Theme.label("DrawGuess", Font.BOLD, 24, Theme.BLEU);
        logo.setIcon(new Theme.Crayon(26, Theme.JAUNE));
        Theme.Carte pilule = new Theme.Carte(new BorderLayout(), 999, Theme.BLEU_PALE);
        pilule.setBorder(new EmptyBorder(4, 12, 4, 12));
        pilule.add(labelManche);
        gauche.add(logo);
        gauche.add(pilule);
        haut.add(gauche, BorderLayout.WEST);

        Theme.Carte centre = new Theme.Carte(new GridLayout(2, 1), 16, Theme.BLANC);
        centre.setBorder(new EmptyBorder(6, 12, 8, 12));
        labelMot.setHorizontalAlignment(SwingConstants.CENTER);
        labelSousMot.setHorizontalAlignment(SwingConstants.CENTER);
        labelMot.setFont(espace(labelMot.getFont()));
        centre.add(labelMot);
        centre.add(labelSousMot);
        haut.add(centre, BorderLayout.CENTER);

        Theme.Carte droite = new Theme.Carte(new BorderLayout(10, 0), 16, Theme.BLANC);
        droite.setBorder(new EmptyBorder(8, 12, 8, 18));
        JPanel textes = new JPanel(new GridLayout(2, 1));
        textes.setOpaque(false);
        textes.add(labelChrono);
        textes.add(labelSousChrono);
        droite.add(chrono, BorderLayout.WEST);
        droite.add(textes, BorderLayout.CENTER);
        droite.setPreferredSize(new Dimension(190, 0));
        haut.add(droite, BorderLayout.EAST);

        haut.setPreferredSize(new Dimension(0, 66));
        return haut;
    }

    private static Font espace(Font f) {
        Map<TextAttribute, Object> attributs = new HashMap<>();
        attributs.put(TextAttribute.TRACKING, 0.12f);
        return f.deriveFont(attributs);
    }

    private JPanel carteJoueurs() {
        Theme.Carte carte = new Theme.Carte(new BorderLayout(0, 8), 16, Theme.BLANC);
        carte.setBorder(new EmptyBorder(14, 12, 14, 12));
        carte.setPreferredSize(new Dimension(205, 0));
        titreJoueurs.setBorder(new EmptyBorder(0, 4, 0, 0));
        carte.add(titreJoueurs, BorderLayout.NORTH);
        listeJoueurs.setLayout(new BoxLayout(listeJoueurs, BoxLayout.Y_AXIS));
        listeJoueurs.setOpaque(false);
        Theme.PanneauDefilant vue = new Theme.PanneauDefilant(new BorderLayout());
        vue.setOpaque(false);
        vue.add(listeJoueurs, BorderLayout.NORTH);
        JScrollPane defil = new JScrollPane(vue);
        defil.setBorder(null);
        defil.setOpaque(false);
        defil.getViewport().setOpaque(false);
        defil.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        carte.add(defil, BorderLayout.CENTER);
        return carte;
    }

    private JPanel carteDessin() {
        Theme.Carte carte = new Theme.Carte(new BorderLayout(), 16, Theme.BLANC);
        carte.setBorder(new EmptyBorder(8, 8, 0, 8));

        // Le voile (messages, choix du mot…) est posé par-dessus la feuille de dessin.
        JPanel scene = new JPanel(null) {
            @Override
            public boolean isOptimizedDrawingEnabled() {
                return false;   // deux composants superposés
            }

            @Override
            public void doLayout() {
                voile.setBounds(0, 0, getWidth(), getHeight());
                dessin.setBounds(0, 0, getWidth(), getHeight());
            }
        };
        scene.setOpaque(false);
        voile.setOpaque(false);
        scene.add(voile);
        scene.add(dessin);
        dessin.setEnvoi(ligne -> {
            if (client != null) client.envoyer(ligne);
        });
        carte.add(scene, BorderLayout.CENTER);

        // Barre d'outils (dessinateur) ou message d'information (les autres)
        JPanel outils = new JPanel(new BorderLayout());
        outils.setOpaque(false);
        JPanel gauche = new JPanel(new FlowLayout(FlowLayout.LEFT, 1, 0));
        gauche.setOpaque(false);
        for (int i = 0; i < COULEURS.length; i++) {
            Theme.Pastille p = new Theme.Pastille(COULEURS[i], 0, NOMS_COULEURS[i]);
            Color c = COULEURS[i];
            p.addActionListener(e -> {
                couleurChoisie = c;
                appliquerOutil();
            });
            groupeCouleurs.add(p);
            pastillesCouleur.add(p);
            gauche.add(p);
        }
        gauche.add(Box.createHorizontalStrut(8));
        String[] nomsTailles = {"Fin", "Moyen", "Épais"};
        int[] diametres = {6, 12, 20};
        for (int i = 0; i < TAILLES.length; i++) {
            Theme.Pastille p = new Theme.Pastille(null, diametres[i], "Pinceau " + nomsTailles[i].toLowerCase());
            int t = TAILLES[i];
            p.addActionListener(e -> {
                tailleChoisie = t;
                appliquerOutil();
            });
            groupeTailles.add(p);
            pastillesTaille.add(p);
            gauche.add(p);
        }
        outils.add(gauche, BorderLayout.CENTER);

        JPanel droite = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        droite.setOpaque(false);
        Theme.Bouton gomme = Theme.Bouton.clair("Gomme");
        gomme.addActionListener(e -> {
            groupeCouleurs.clearSelection();
            couleurChoisie = Color.WHITE;
            dessin.setOutil(Color.WHITE, TAILLE_GOMME);
        });
        Theme.Bouton toutEffacer = Theme.Bouton.danger("Effacer tout");
        gomme.setFont(Theme.police(Font.BOLD, 13));
        toutEffacer.setFont(Theme.police(Font.BOLD, 13));
        toutEffacer.addActionListener(e -> {
            dessin.effacer();
            client.envoyer("CLEAR");
        });
        droite.add(gomme);
        droite.add(toutEffacer);
        outils.add(droite, BorderLayout.EAST);

        JPanel info = new JPanel(new GridBagLayout());
        info.setOpaque(false);
        info.add(labelInfoBarre);

        barre.setOpaque(false);
        barre.setBorder(new EmptyBorder(8, 4, 8, 4));
        barre.setPreferredSize(new Dimension(0, 56));
        barre.add(outils, "outils");
        barre.add(info, "info");
        carte.add(barre, BorderLayout.SOUTH);
        reinitialiserOutils();
        return carte;
    }

    private JPanel carteChat() {
        Theme.Carte carte = new Theme.Carte(new BorderLayout(0, 8), 16, Theme.BLANC);
        carte.setBorder(new EmptyBorder(14, 12, 12, 12));
        carte.setPreferredSize(new Dimension(255, 0));
        JLabel titre = Theme.label("Réponses", Font.BOLD, 16, Theme.NUIT);
        titre.setBorder(new EmptyBorder(0, 2, 0, 0));
        carte.add(titre, BorderLayout.NORTH);

        chat.setEditable(false);
        chat.setFocusable(false);
        chat.setOpaque(false);
        chat.setFont(Theme.police(Font.PLAIN, 13));
        JScrollPane defil = new JScrollPane(chat);
        defil.setBorder(null);
        defil.setOpaque(false);
        defil.getViewport().setOpaque(false);
        defil.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        carte.add(defil, BorderLayout.CENTER);

        saisie.addActionListener(e -> {
            String texte = saisie.getText().trim();
            if (texte.isEmpty() || client == null || !enJeu) return;
            client.envoyer("CHAT " + texte);
            saisie.setText("");
        });
        carte.add(saisie, BorderLayout.SOUTH);
        return carte;
    }

    private void appliquerOutil() {
        dessin.setOutil(couleurChoisie, tailleChoisie);
    }

    private void reinitialiserOutils() {
        couleurChoisie = COULEURS[0];
        tailleChoisie = TAILLES[1];
        pastillesCouleur.get(0).setSelected(true);
        pastillesTaille.get(1).setSelected(true);
        appliquerOutil();
    }

    // ═════════════════════════════ Messages du serveur (thread Swing) ═════════════════════════════

    public void recevoir(Client source, String ligne) {
        if (source != client) return;
        int espace = ligne.indexOf(' ');
        String type = espace < 0 ? ligne : ligne.substring(0, espace);
        String reste = espace < 0 ? "" : ligne.substring(espace + 1);

        switch (type) {
            case "WELCOME":
                entrerDansLeJeu();
                break;
            case "ERREUR":
                if (enJeu) chatSysteme(reste, Theme.ROUGE);
                else erreurConnexion.setText(reste);
                break;
            case "PLAYERS":
                derniereListe = reste;
                majJoueurs();
                majVoile();
                break;
            case "STATE":
                majPhase(reste.split(" "));
                break;
            case "OPTION":
                motsPerso = reste.trim().equals("PERSO 1");
                majVoile();
                break;
            case "CUSTOMERR":
                erreurMotPerso.setText(reste);
                break;
            case "CHOOSE":
                propositions = Arrays.asList(reste.split(","));
                majVoile();
                break;
            case "WORD":
                motConnu = reste;
                if (!jeDessine()) jAiTrouve = true;
                majMot();
                break;
            case "HINT":
                indice = reste;
                majMot();
                break;
            case "TIME":
                majChrono(reste.split(" "));
                break;
            case "DRAW":
                dessin.traitDistant(ligne);
                break;
            case "CLEAR":
                dessin.effacer();
                break;
            case "CHAT":
            case "CHATOK": {
                int tab = reste.indexOf('\t');
                if (tab > 0) chatMessage(reste.substring(0, tab), reste.substring(tab + 1), type.equals("CHATOK"));
                break;
            }
            case "SYS":
                chatSysteme(reste, Theme.TEXTE_DOUX);
                break;
            case "GOOD":
                chatBadge(reste, Theme.VERT_PALE, Theme.VERT);
                break;
            case "CLOSE":
                chatBadge(reste, Theme.JAUNE_PALE, Theme.JAUNE_TEXTE);
                break;
            case "PODIUM":
                podium = reste;
                majVoile();
                break;
            default:
                break;   // commande inconnue : ignorée
        }
    }

    public void deconnecte(Client source, String raison) {
        if (source != client) return;
        if (enJeu) {
            enJeu = false;
            phase = "DECO";
            dessin.setActif(false);
            chatSysteme(raison != null ? raison : "Le serveur a fermé la connexion.", Theme.ROUGE);
            majVoile();
            majBarre();
            saisie.setEnabled(false);
        } else {
            if (raison != null) erreurConnexion.setText(raison);
            else if (erreurConnexion.getText().isBlank()) erreurConnexion.setText("Le serveur a refusé la connexion.");
            boutonConnexion.setEnabled(true);
            boutonConnexion.setText("Jouer");
        }
    }

    private void entrerDansLeJeu() {
        enJeu = true;
        phase = "LOBBY";
        fenetre.setTitle("DrawGuess — " + monPseudo);
        chat.setText("");
        dessin.effacer();
        saisie.setEnabled(true);
        boutonConnexion.setEnabled(true);
        boutonConnexion.setText("Jouer");
        cartes.show(racine, "jeu");
        saisie.requestFocusInWindow();
    }

    private void retourAccueil() {
        cartes.show(racine, "connexion");
        fenetre.setTitle("DrawGuess");
        champPseudo.requestFocusInWindow();
    }

    private boolean jeDessine() {
        return monPseudo != null && monPseudo.equals(dessinateur);
    }

    private void majPhase(String[] p) {
        phase = p[0];
        if (phase.equals("CHOIX") || phase.equals("DESSIN")) {
            dessinateur = p[1];
            labelManche.setText("Manche " + p[2] + " / " + p[3]);
            if (phase.equals("CHOIX")) {
                motConnu = null;
                indice = null;
                jAiTrouve = false;
                propositions = new ArrayList<>();
                champMotPerso.setText("");
                erreurMotPerso.setText(" ");
            } else if (jeDessine()) {
                reinitialiserOutils();
            }
        } else if (phase.equals("FIN_TOUR")) {
            motRevele = p.length > 1 && !p[1].equals("-") ? p[1] : null;
        } else if (phase.equals("FIN_PARTIE")) {
            dessinateur = null;
        } else if (phase.equals("LOBBY")) {
            dessinateur = null;
            podium = null;
            labelManche.setText("Salon");
            chrono.maj(0, 1);
            labelChrono.setText("–");
        }
        dessin.setActif(phase.equals("DESSIN") && jeDessine());
        majMot();
        majBarre();
        majJoueurs();
        majVoile();
    }

    private void majChrono(String[] p) {
        try {
            int s = Integer.parseInt(p[0]);
            int total = Integer.parseInt(p[1]);
            chrono.maj(s, total);
            labelChrono.setText(s / 60 + ":" + String.format("%02d", s % 60));
            labelChrono.setForeground(s <= 10 && phase.equals("DESSIN") ? Theme.ROUGE : Theme.NUIT);
        } catch (RuntimeException ignored) {
        }
    }

    private void majMot() {
        String mot;
        String sous;
        switch (phase) {
            case "CHOIX":
                mot = "• • •";
                sous = jeDessine() ? "Choisis ton mot" : dessinateur + " choisit un mot";
                labelSousChrono.setText("Choix du mot");
                break;
            case "DESSIN":
                if (motConnu != null) {
                    mot = motConnu.toUpperCase();
                    sous = jeDessine() ? "À toi de dessiner !" : "Bravo, tu as trouvé !";
                } else if (indice != null) {
                    mot = indice;
                    sous = indice.replace(" ", "").length() + " lettres";
                } else {
                    mot = "…";
                    sous = " ";
                }
                labelSousChrono.setText("Temps restant");
                break;
            case "FIN_TOUR":
                mot = motRevele != null ? motRevele.toUpperCase() : "—";
                sous = "Le mot était";
                labelSousChrono.setText("Tour suivant");
                break;
            case "FIN_PARTIE":
                mot = "PARTIE TERMINÉE";
                sous = "Retour au salon bientôt";
                labelSousChrono.setText("Salon dans");
                break;
            default:
                mot = "En attente…";
                sous = "La partie commence quand l'hôte la lance";
                labelSousChrono.setText("Chrono");
                break;
        }
        labelMot.setText(mot);
        labelSousMot.setText(sous);
    }

    private void majBarre() {
        boolean outils = phase.equals("DESSIN") && jeDessine();
        cartesBarre.show(barre, outils ? "outils" : "info");
        String info;
        switch (phase) {
            case "DESSIN":
                info = jAiTrouve ? "Bien joué ! Tu peux discuter avec ceux qui ont trouvé."
                    : "Devine le mot en l'écrivant dans les réponses →";
                break;
            case "CHOIX":
                info = dessinateur + " choisit un mot…";
                break;
            case "DECO":
                info = "Déconnecté";
                break;
            default:
                info = " ";
                break;
        }
        labelInfoBarre.setText(info);
    }

    // ───────────────────────────── Liste des joueurs ─────────────────────────────

    private void majJoueurs() {
        listeJoueurs.removeAll();
        hote = null;
        nbJoueurs = 0;
        if (!derniereListe.isEmpty()) {
            for (String entree : derniereListe.split(";")) {
                String[] p = entree.split(",");
                if (p.length < 3) continue;
                nbJoueurs++;
                if (p[2].contains("H")) hote = p[0];
                if (p[0].equals(monPseudo) && phase.equals("DESSIN")) jAiTrouve = jAiTrouve || p[2].contains("G");
                listeJoueurs.add(ligneJoueur(p[0], p[1], p[2]));
                listeJoueurs.add(Box.createVerticalStrut(6));
            }
        }
        titreJoueurs.setText("Joueurs · " + nbJoueurs);
        listeJoueurs.revalidate();
        listeJoueurs.repaint();
        majBarre();
    }

    private JComponent ligneJoueur(String nom, String score, String drapeaux) {
        boolean dessine = drapeaux.contains("D") && (phase.equals("CHOIX") || phase.equals("DESSIN"));
        boolean trouve = drapeaux.contains("G");
        Color fond = dessine ? Theme.JAUNE_PALE : trouve ? new Color(0xEBFBEE) : Theme.BLANC;
        Theme.Carte ligne = new Theme.Carte(new BorderLayout(10, 0), 12, fond);
        ligne.setBorder(new EmptyBorder(7, 8, 7, 10));
        ligne.setAlignmentX(Component.LEFT_ALIGNMENT);

        ligne.add(new JLabel(new Theme.Avatar(nom, 34)), BorderLayout.WEST);
        JPanel textes = new JPanel(new GridLayout(2, 1));
        textes.setOpaque(false);
        textes.add(Theme.label(nom, Font.BOLD, 14, Theme.NUIT));
        List<String> etats = new ArrayList<>();
        if (dessine) etats.add(phase.equals("CHOIX") ? "choisit…" : "dessine…");
        if (trouve) etats.add("a trouvé !");
        if (nom.equals(monPseudo) && etats.isEmpty()) etats.add("vous");
        if (drapeaux.contains("H") && phase.equals("LOBBY")) etats.add("hôte");
        Color couleurEtat = trouve ? Theme.VERT : dessine ? Theme.JAUNE_TEXTE : Theme.TEXTE_DOUX;
        textes.add(Theme.label(etats.isEmpty() ? " " : String.join(" · ", etats), Font.BOLD, 12, couleurEtat));
        ligne.add(textes, BorderLayout.CENTER);
        if (dessine) {
            ligne.add(new JLabel(new Theme.Crayon(18, new Color(0xE67700))), BorderLayout.EAST);
        } else {
            ligne.add(Theme.label(score, Font.BOLD, 14, Theme.NUIT), BorderLayout.EAST);
        }
        ligne.setMaximumSize(new Dimension(Integer.MAX_VALUE, ligne.getPreferredSize().height));
        return ligne;
    }

    // ───────────────────────────── Voile au-dessus du dessin ─────────────────────────────

    private void majVoile() {
        voile.removeAll();
        JComponent contenu = null;
        switch (phase) {
            case "LOBBY":
                contenu = voileSalon();
                break;
            case "CHOIX":
                contenu = voileChoix();
                break;
            case "FIN_TOUR":
                contenu = boite("Le mot était", motRevele != null ? motRevele.toUpperCase() : "Tour annulé", null);
                break;
            case "FIN_PARTIE":
                contenu = voilePodium();
                break;
            case "DECO": {
                Theme.Bouton retour = Theme.Bouton.principal("Retour à l'accueil");
                retour.addActionListener(e -> retourAccueil());
                contenu = boite("Déconnecté", "Connexion perdue", retour);
                break;
            }
            default:
                break;
        }
        voile.setVisible(contenu != null);
        if (contenu != null) voile.add(contenu);
        voile.revalidate();
        voile.repaint();
    }

    private JComponent voileSalon() {
        boolean jeSuisHote = monPseudo != null && monPseudo.equals(hote);
        String detail = nbJoueurs + (nbJoueurs > 1 ? " joueurs connectés" : " joueur connecté")
            + (nbJoueurs < Protocole.JOUEURS_MIN ? " · il en faut au moins " + Protocole.JOUEURS_MIN : "");
        String etatPerso = "Mots personnalisés : " + (motsPerso ? "activés" : "désactivés");
        JPanel bas = colonne();
        if (jeSuisHote) {
            Theme.Bouton lancer = Theme.Bouton.principal("Lancer la partie");
            lancer.setEnabled(nbJoueurs >= Protocole.JOUEURS_MIN);
            lancer.addActionListener(e -> client.envoyer("START"));
            Theme.Bouton option = Theme.Bouton.clair(etatPerso);
            option.setFont(Theme.police(Font.BOLD, 12));
            option.addActionListener(e -> client.envoyer("OPTION PERSO " + (motsPerso ? 0 : 1)));
            ajouterCentre(bas, lancer, 0);
            ajouterCentre(bas, option, 10);
        } else {
            ajouterCentre(bas, Theme.label("En attente que " + (hote == null ? "l'hôte" : hote)
                + " lance la partie…", Font.BOLD, 13, Theme.TEXTE_DOUX), 0);
            ajouterCentre(bas, Theme.label(etatPerso, Font.PLAIN, 12, Theme.TEXTE_DOUX), 6);
        }
        return boite("Salle d'attente", detail, bas);
    }

    private JComponent voileChoix() {
        if (!jeDessine()) {
            return boite(dessinateur + " choisit un mot…", "Prépare-toi à deviner !", null);
        }
        JPanel mots = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        mots.setOpaque(false);
        for (int i = 0; i < propositions.size(); i++) {
            int index = i;
            Theme.Bouton b = Theme.Bouton.clair(propositions.get(i));
            b.setFont(Theme.police(Font.BOLD, 16));
            b.addActionListener(e -> client.envoyer("PICK " + index));
            mots.add(b);
        }
        if (!motsPerso) return boite("À toi de dessiner !", "Choisis un mot", mots);

        JPanel bas = colonne();
        ajouterCentre(bas, mots, 0);
        ajouterCentre(bas, Theme.label("ou", Font.BOLD, 12, Theme.TEXTE_DOUX), 12);
        JPanel ligne = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        ligne.setOpaque(false);
        Theme.Bouton valider = Theme.Bouton.principal("Valider");
        valider.addActionListener(e -> envoyerMotPerso());
        ligne.add(champMotPerso);
        ligne.add(valider);
        ajouterCentre(bas, ligne, 8);
        ajouterCentre(bas, erreurMotPerso, 6);
        return boite("À toi de dessiner !", "Choisis un mot", bas);
    }

    private void envoyerMotPerso() {
        String mot = champMotPerso.getText().trim();
        if (!Protocole.motValide(mot.toLowerCase())) {
            erreurMotPerso.setText("Un seul mot de 3 à 20 lettres (tirets permis).");
            return;
        }
        erreurMotPerso.setText(" ");
        client.envoyer("CUSTOM " + mot);
    }

    private static JPanel colonne() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        return p;
    }

    private static void ajouterCentre(JPanel colonne, JComponent c, int espaceAvant) {
        if (espaceAvant > 0) colonne.add(Box.createVerticalStrut(espaceAvant));
        c.setAlignmentX(Component.CENTER_ALIGNMENT);
        colonne.add(c);
    }

    private JComponent voilePodium() {
        JPanel lignes = new JPanel();
        lignes.setLayout(new BoxLayout(lignes, BoxLayout.Y_AXIS));
        lignes.setOpaque(false);
        Color[] medailles = {new Color(0xFAB005), new Color(0xADB5BD), new Color(0xD9480F)};
        if (podium != null) {
            String[] entrees = podium.split(";");
            int rangPrecedent = 0;
            String scorePrecedent = null;
            for (int i = 0; i < Math.min(entrees.length, 5); i++) {
                String[] p = entrees[i].split(",");
                if (p.length < 2) continue;
                // Même score = même place (égalité).
                int place = p[1].equals(scorePrecedent) ? rangPrecedent : i + 1;
                rangPrecedent = place;
                scorePrecedent = p[1];
                JPanel l = new JPanel(new BorderLayout(10, 0));
                l.setOpaque(false);
                l.setBorder(new EmptyBorder(4, 0, 4, 0));
                JLabel rang = Theme.label(String.valueOf(place), Font.BOLD, 14, Theme.BLANC);
                rang.setHorizontalAlignment(SwingConstants.CENTER);
                Theme.Carte rond = new Theme.Carte(new BorderLayout(), 28, place <= 3 ? medailles[place - 1] : Theme.BLEU_BORD);
                rond.setPreferredSize(new Dimension(28, 28));
                rond.add(rang);
                l.add(rond, BorderLayout.WEST);
                l.add(Theme.label(p[0], Font.BOLD, 16, Theme.NUIT), BorderLayout.CENTER);
                l.add(Theme.label(p[1] + " pts", Font.BOLD, 16, Theme.BLEU), BorderLayout.EAST);
                l.setPreferredSize(new Dimension(280, 36));
                lignes.add(l);
            }
        }
        return boite("Partie terminée !", "Classement final", lignes);
    }

    /** Petite carte blanche centrée : titre, gros texte, puis un contenu optionnel. */
    private JComponent boite(String titre, String texte, JComponent bas) {
        Theme.Carte carte = new Theme.Carte(null, 22, Theme.BLANC);
        carte.setLayout(new BoxLayout(carte, BoxLayout.Y_AXIS));
        carte.setBorder(new EmptyBorder(22, 30, 24, 30));
        JLabel t = Theme.label(titre, Font.BOLD, 14, Theme.TEXTE_DOUX);
        JLabel g = Theme.label(texte, Font.BOLD, 24, Theme.NUIT);
        t.setAlignmentX(Component.CENTER_ALIGNMENT);
        g.setAlignmentX(Component.CENTER_ALIGNMENT);
        carte.add(t);
        carte.add(Box.createVerticalStrut(6));
        carte.add(g);
        if (bas != null) {
            carte.add(Box.createVerticalStrut(18));
            bas.setAlignmentX(Component.CENTER_ALIGNMENT);
            carte.add(bas);
        }
        return carte;
    }

    // ───────────────────────────── Réponses (chat) ─────────────────────────────

    private void chatMessage(String nom, String texte, boolean entreTrouveurs) {
        SimpleAttributeSet styleNom = style(Font.BOLD, Theme.couleurPour(nom), null);
        SimpleAttributeSet styleTexte = style(Font.BOLD, entreTrouveurs ? Theme.VERT : Theme.NUIT, null);
        ajouterParagraphe(new String[] {nom + "  ", texte}, new AttributeSet[] {styleNom, styleTexte});
    }

    private void chatSysteme(String texte, Color couleur) {
        SimpleAttributeSet s = style(Font.ITALIC, couleur, null);
        ajouterParagraphe(new String[] {texte}, new AttributeSet[] {s});
    }

    private void chatBadge(String texte, Color fond, Color couleur) {
        SimpleAttributeSet s = style(Font.BOLD, couleur, fond);
        ajouterParagraphe(new String[] {" " + texte + " "}, new AttributeSet[] {s});
    }

    private static SimpleAttributeSet style(int graisse, Color couleur, Color fond) {
        SimpleAttributeSet s = new SimpleAttributeSet();
        StyleConstants.setFontFamily(s, "Segoe UI");
        StyleConstants.setFontSize(s, 13);
        StyleConstants.setBold(s, (graisse & Font.BOLD) != 0);
        StyleConstants.setItalic(s, (graisse & Font.ITALIC) != 0);
        StyleConstants.setForeground(s, couleur);
        if (fond != null) StyleConstants.setBackground(s, fond);
        return s;
    }

    private void ajouterParagraphe(String[] morceaux, AttributeSet[] styles) {
        StyledDocument doc = chat.getStyledDocument();
        try {
            if (doc.getLength() > 0) doc.insertString(doc.getLength(), "\n", null);
            int debut = doc.getLength();
            for (int i = 0; i < morceaux.length; i++) doc.insertString(doc.getLength(), morceaux[i], styles[i]);
            SimpleAttributeSet espacement = new SimpleAttributeSet();
            StyleConstants.setSpaceBelow(espacement, 5f);
            doc.setParagraphAttributes(debut, doc.getLength() - debut, espacement, false);
        } catch (BadLocationException ignored) {
        }
        chat.setCaretPosition(doc.getLength());
    }

    private static Image imageIcone() {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Theme.lisse(img.getGraphics());
        g.setColor(Theme.BLEU);
        g.fillRoundRect(0, 0, 64, 64, 20, 20);
        new Theme.Crayon(40, Theme.JAUNE).paintIcon(null, g, 12, 12);
        g.dispose();
        return img;
    }
}
