package drawguess.client;

import drawguess.commun.Protocole;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import javax.swing.JComponent;

/**
 * La feuille de dessin. Le dessin est gardé dans une image de taille fixe (Protocole.LARGEUR × Protocole.HAUTEUR)
 * et affiché à l'échelle de la fenêtre : les coordonnées envoyées sont donc les mêmes pour tous,
 * quelle que soit la taille de l'écran de chacun.
 */
class PanneauDessin extends JComponent {
    private static final int L = Protocole.LARGEUR;
    private static final int H = Protocole.HAUTEUR;

    private final BufferedImage image = new BufferedImage(L, H, BufferedImage.TYPE_INT_RGB);
    private Consumer<String> envoi = ligne -> { };
    private boolean actif;
    private Color couleur = Theme.NUIT;
    private int taille = 8;
    private Point dernier;

    PanneauDessin() {
        effacer();
        MouseAdapter souris = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (!actif) return;
                dernier = versImage(e.getPoint());
                traitLocal(dernier, dernier);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (!actif || dernier == null) return;
                Point p = versImage(e.getPoint());
                if (p.equals(dernier)) return;
                traitLocal(dernier, p);
                dernier = p;
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                dernier = null;
            }
        };
        addMouseListener(souris);
        addMouseMotionListener(souris);
    }

    void setEnvoi(Consumer<String> envoi) {
        this.envoi = envoi;
    }

    void setActif(boolean actif) {
        this.actif = actif;
        dernier = null;
        setCursor(Cursor.getPredefinedCursor(actif ? Cursor.CROSSHAIR_CURSOR : Cursor.DEFAULT_CURSOR));
    }

    void setOutil(Color couleur, int taille) {
        this.couleur = couleur;
        this.taille = taille;
    }

    private void traitLocal(Point a, Point b) {
        trait(a.x, a.y, b.x, b.y, couleur, taille);
        envoi.accept(String.format("DRAW %d %d %d %d %06X %d", a.x, a.y, b.x, b.y,
            couleur.getRGB() & 0xFFFFFF, taille));
    }

    /** Trait reçu du serveur : "DRAW x1 y1 x2 y2 RRGGBB taille". */
    void traitDistant(String ligne) {
        String[] p = ligne.split(" ");
        if (p.length != 7) return;
        try {
            trait(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4]),
                new Color(Integer.parseInt(p[5], 16)), Integer.parseInt(p[6]));
        } catch (NumberFormatException ignored) {
        }
    }

    private void trait(int x1, int y1, int x2, int y2, Color c, int t) {
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(c);
        if (x1 == x2 && y1 == y2) {
            g.fillOval(x1 - t / 2, y1 - t / 2, t, t);
        } else {
            g.setStroke(new BasicStroke(t, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(x1, y1, x2, y2);
        }
        g.dispose();
        // Ne redessiner à l'écran que la petite zone touchée.
        Rectangle z = zone();
        double e = z.width / (double) L;
        int m = (int) Math.ceil(t * e) + 3;
        repaint(z.x + (int) (Math.min(x1, x2) * e) - m, z.y + (int) (Math.min(y1, y2) * e) - m,
            (int) (Math.abs(x2 - x1) * e) + 2 * m, (int) (Math.abs(y2 - y1) * e) + 2 * m);
    }

    void effacer() {
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, L, H);
        g.dispose();
        repaint();
    }

    /** Rectangle où l'image est affichée (même proportions, centrée). */
    private Rectangle zone() {
        double echelle = Math.min(getWidth() / (double) L, getHeight() / (double) H);
        int w = (int) Math.round(L * echelle);
        int h = (int) Math.round(H * echelle);
        return new Rectangle((getWidth() - w) / 2, (getHeight() - h) / 2, Math.max(w, 1), Math.max(h, 1));
    }

    private Point versImage(Point p) {
        Rectangle z = zone();
        int x = (int) Math.round((p.x - z.x) * (double) L / z.width);
        int y = (int) Math.round((p.y - z.y) * (double) H / z.height);
        return new Point(Math.max(0, Math.min(L, x)), Math.max(0, Math.min(H, y)));
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(Color.WHITE);
        g2.fillRect(0, 0, getWidth(), getHeight());
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        Rectangle z = zone();
        g2.drawImage(image, z.x, z.y, z.width, z.height, null);
        g2.dispose();
    }
}
