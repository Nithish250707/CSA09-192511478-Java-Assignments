package reg.app;

import java.awt.Color;
import java.awt.Component;
import java.awt.EventQueue;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Robot;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.RootPaneContainer;

/**
 * Saves a PNG of a window. First tries a real screen capture (java.awt.Robot, read-only).
 * If the capture is blank (e.g. the Mac screen is locked), it renders the window's own
 * component tree off-screen with printAll() - the same paint code Swing uses on screen.
 */
public final class Shot {
    private Shot() { }
    public static void take(Window w, String file) {
        try {
            EventQueue.invokeAndWait(() -> { w.toFront(); w.repaint(); });
            Thread.sleep(700);
            Rectangle r = w.getBounds();
            BufferedImage img = new Robot().createScreenCapture(r);
            String how = "screen capture";
            if (isBlank(img)) { img = render(w); how = "rendered off-screen via printAll (screen locked)"; }
            File f = new File(file);
            if (f.getParentFile() != null) f.getParentFile().mkdirs();
            ImageIO.write(img, "png", f);
            System.out.println("[screenshot] " + file + " (" + img.getWidth() + "x" + img.getHeight() + ", " + how + ")");
        } catch (Exception e) {
            System.out.println("[screenshot FAILED] " + file + ": " + e);
        }
    }
    static boolean isBlank(BufferedImage img) {
        int first = img.getRGB(0, 0);
        for (int y = 0; y < img.getHeight(); y += 3) for (int x = 0; x < img.getWidth(); x += 3) if (img.getRGB(x, y) != first) return false;
        return true;
    }
    static BufferedImage render(Window w) throws Exception {
        BufferedImage[] out = new BufferedImage[1];
        EventQueue.invokeAndWait(() -> {
            Component c = w instanceof RootPaneContainer rp ? rp.getRootPane() : w;
            int titleH = 24;
            BufferedImage img = new BufferedImage(Math.max(1, c.getWidth()), Math.max(1, c.getHeight()) + titleH, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setColor(new Color(0xE8E8E8)); g.fillRect(0, 0, img.getWidth(), titleH);
            g.setColor(Color.DARK_GRAY);
            String title = w instanceof java.awt.Frame fr ? fr.getTitle() : w instanceof java.awt.Dialog d ? d.getTitle() : "";
            g.drawString(title, 8, 16);
            g.translate(0, titleH);
            g.setColor(c.getBackground() == null ? Color.WHITE : c.getBackground());
            g.fillRect(0, 0, c.getWidth(), c.getHeight());
            c.printAll(g);
            g.dispose();
            out[0] = img;
        });
        return out[0];
    }
    public static void pause(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    public static void onEdt(Runnable r) { try { EventQueue.invokeAndWait(r); } catch (Exception e) { throw new RuntimeException(e); } }
}
