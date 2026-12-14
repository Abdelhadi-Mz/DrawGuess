package drawguess.client;

import java.awt.*;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Couleurs, polices et composants dessinés à la main (style « DrawGuess »). */
final class Theme {
    private Theme() {
    }

    static final Color BLEU = new Color(0x4263EB);
    static final Color BLEU_FONCE = new Color(0x364FC7);
    static final Color BLEU_PALE = new Color(0xEDF2FF);
    static final Color BLEU_BORD = new Color(0xDBE4FF);
    static final Color NUIT = new Color(0x1B2559);
    static final Color BLANC = Color.WHITE;
    static final Color TEXTE_DOUX = new Color(0x5C6788);
    static final Color JAUNE = new Color(0xFAB005);
    static final Color JAUNE_PALE = new Color(0xFFF3BF);
    static final Color JAUNE_TEXTE = new Color(0x8F5B00);
    static final Color VERT = new Color(0x2B8A3E);
    static final Color VERT_PALE = new Color(0xD3F9D8);
    static final Color ROUGE = new Color(0xE03131);
    static final Color ROUGE_PALE = new Color(0xFFE3E3);

    private static final Color[] AVATARS = {
        new Color(0xF76707), new Color(0xD6336C), new Color(0x4263EB), new Color(0x0CA678),
        new Color(0x7048E8), new Color(0xE8590C), new Color(0x1098AD), new Color(0xAE3EC9)
    };

    static Font police(int style, int taille) {
        return new Font("Segoe UI", style, taille);
    }

    static Color couleurPour(String nom) {
        return AVATARS[Math.floorMod(nom.hashCode(), AVATARS.length)];
    }

    static Graphics2D lisse(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g2;
    }

    static JLabel label(String texte, int style, int taille, Color couleur) {
        JLabel l = new JLabel(texte);
        l.setFont(police(style, taille));
        l.setForeground(couleur);
        return l;
    }

    /** Panneau aux coins arrondis. */
    static class Carte extends JPanel {
        private final int rayon;
        private Color fond;

        Carte(LayoutManager disposition, int rayon, Color fond) {
            super(disposition);
            this.rayon = rayon;
            this.fond = fond;
            setOpaque(false);
        }

        void setFond(Color fond) {
            this.fond = fond;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            g2.setColor(fond);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), rayon, rayon));
            g2.dispose();
        }
    }

    /** Bouton plat arrondi. */
    static class Bouton extends JButton {
        private final Color fond;
        private final Color survol;
        private final Color texte;

        Bouton(String libelle, Color fond, Color survol, Color texte) {
            super(libelle);
            this.fond = fond;
            this.survol = survol;
            this.texte = texte;
            setFont(police(Font.BOLD, 14));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setBorder(new EmptyBorder(9, 16, 9, 16));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        static Bouton principal(String libelle) {
            return new Bouton(libelle, BLEU, BLEU_FONCE, BLANC);
        }

        static Bouton clair(String libelle) {
            return new Bouton(libelle, BLEU_PALE, BLEU_BORD, BLEU_FONCE);
        }

        static Bouton danger(String libelle) {
            return new Bouton(libelle, ROUGE_PALE, new Color(0xFFC9C9), new Color(0xC92A2A));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            ButtonModel m = getModel();
            Color c = !isEnabled() ? new Color(0xCED4DA)
                : (m.isRollover() || m.isPressed() || isSelected()) ? survol : fond;
            g2.setColor(c);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(isEnabled() ? texte : BLANC);
            g2.drawString(getText(), (getWidth() - fm.stringWidth(getText())) / 2,
                (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }

    /** Pastille de couleur ou de taille de pinceau, sélectionnable. */
    static class Pastille extends JToggleButton {
        private final Color couleur;
        private final int diametre;   // 0 = carré de couleur, sinon rond de cette taille

        Pastille(Color couleur, int diametre, String nom) {
            this.couleur = couleur;
            this.diametre = diametre;
            setToolTipText(nom);
            getAccessibleContext().setAccessibleName(nom);
            setPreferredSize(new Dimension(28, 28));
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            int w = getWidth();
            int h = getHeight();
            if (isSelected()) {
                g2.setColor(BLEU);
                g2.setStroke(new BasicStroke(2.5f));
                g2.draw(new RoundRectangle2D.Float(1.5f, 1.5f, w - 3, h - 3, 10, 10));
            }
            if (diametre == 0) {
                g2.setColor(couleur);
                g2.fill(new RoundRectangle2D.Float(4, 4, w - 8, h - 8, 7, 7));
                if (couleur.equals(Color.WHITE)) {
                    g2.setColor(BLEU_BORD);
                    g2.setStroke(new BasicStroke(1.2f));
                    g2.draw(new RoundRectangle2D.Float(4.5f, 4.5f, w - 9, h - 9, 7, 7));
                }
            } else {
                g2.setColor(NUIT);
                g2.fillOval((w - diametre) / 2, (h - diametre) / 2, diametre, diametre);
            }
            g2.dispose();
        }
    }

    /** Champ de saisie arrondi avec texte d'aide. */
    static class ChampTexte extends JTextField {
        private final String indice;

        ChampTexte(String indice) {
            this.indice = indice;
            setOpaque(false);
            setFont(police(Font.BOLD, 14));
            setForeground(NUIT);
            setCaretColor(BLEU);
            setSelectionColor(BLEU_BORD);
            setSelectedTextColor(NUIT);
            setBorder(new EmptyBorder(9, 12, 9, 12));
            addFocusListener(new FocusAdapter() {
                @Override
                public void focusGained(FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(FocusEvent e) {
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            g2.setColor(isEnabled() ? BLANC : BLEU_PALE);
            g2.fill(new RoundRectangle2D.Float(0, 0, getWidth() - 1, getHeight() - 1, 12, 12));
            g2.setColor(isFocusOwner() ? BLEU : BLEU_BORD);
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new RoundRectangle2D.Float(1, 1, getWidth() - 3, getHeight() - 3, 12, 12));
            g2.dispose();
            super.paintComponent(g);
            if (getText().isEmpty() && indice != null) {
                Graphics2D g3 = lisse(g);
                g3.setFont(getFont().deriveFont(Font.PLAIN));
                g3.setColor(TEXTE_DOUX);
                FontMetrics fm = g3.getFontMetrics();
                g3.drawString(isEnabled() ? indice : "", getInsets().left,
                    (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g3.dispose();
            }
        }
    }

    /** Rond coloré avec l'initiale du pseudo. */
    static class Avatar implements Icon {
        private final String nom;
        private final int taille;

        Avatar(String nom, int taille) {
            this.nom = nom;
            this.taille = taille;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = lisse(g);
            g2.setColor(couleurPour(nom));
            g2.fillOval(x, y, taille, taille);
            String initiale = nom.isEmpty() ? "?" : new String(Character.toChars(nom.codePointAt(0))).toUpperCase();
            g2.setFont(police(Font.BOLD, Math.round(taille * 0.45f)));
            FontMetrics fm = g2.getFontMetrics();
            g2.setColor(BLANC);
            g2.drawString(initiale, x + (taille - fm.stringWidth(initiale)) / 2f,
                y + (taille - fm.getHeight()) / 2f + fm.getAscent());
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return taille;
        }

        @Override
        public int getIconHeight() {
            return taille;
        }
    }

    /** Petit crayon (logo, « dessine… »). */
    static class Crayon implements Icon {
        private final int s;
        private final Color couleur;

        Crayon(int taille, Color couleur) {
            this.s = taille;
            this.couleur = couleur;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = lisse(g);
            g2.translate(x, y);
            g2.scale(s / 24.0, s / 24.0);
            g2.setColor(couleur);
            g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D p = new Path2D.Float();
            p.moveTo(16.5, 3.5);
            p.lineTo(20.5, 7.5);
            p.lineTo(7, 21);
            p.lineTo(3, 21);
            p.lineTo(3, 17);
            p.closePath();
            g2.draw(p);
            g2.drawLine(13, 7, 17, 11);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return s;
        }

        @Override
        public int getIconHeight() {
            return s;
        }
    }

    /** Anneau de compte à rebours. */
    static class Chrono extends JComponent {
        private int secondes;
        private int total = 1;

        Chrono() {
            setPreferredSize(new Dimension(46, 46));
        }

        void maj(int secondes, int total) {
            this.secondes = secondes;
            this.total = Math.max(1, total);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = lisse(g);
            int d = Math.min(getWidth(), getHeight()) - 8;
            int x = (getWidth() - d) / 2;
            int y = (getHeight() - d) / 2;
            g2.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(BLEU_PALE);
            g2.drawOval(x, y, d, d);
            float part = (float) secondes / total;
            g2.setColor(secondes <= 10 ? ROUGE : BLEU);
            g2.draw(new Arc2D.Float(x, y, d, d, 90, 360 * part, Arc2D.OPEN));
            g2.dispose();
        }
    }

    /** Panneau qui suit la largeur de la zone de défilement. */
    static class PanneauDefilant extends JPanel implements Scrollable {
        PanneauDefilant(LayoutManager disposition) {
            super(disposition);
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
            return 20;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
            return o == SwingConstants.VERTICAL ? r.height - 20 : r.width;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() instanceof JViewport && getParent().getHeight() > getPreferredSize().height;
        }
    }
}
