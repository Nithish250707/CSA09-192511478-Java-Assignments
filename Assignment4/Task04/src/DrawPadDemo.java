import java.awt.Frame;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** Drives the completed DrawPad (its main() is untouched) and runs the off-screen-image comparison. */
public class DrawPadDemo {
    public static void main(String[] args) throws Exception {
        DrawPad[] p = new DrawPad[1];
        Shot.onEdt(() -> { p[0] = new DrawPad(); p[0].setLocation(150, 150); p[0].setVisible(true); });
        Shot.pause(500);
        int[][] clicks = {{60, 80}, {120, 140}, {200, 100}, {260, 180}, {330, 90}, {200, 220}};
        Shot.onEdt(() -> { for (int[] c : clicks) p[0].dispatchEvent(new MouseEvent(p[0], MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, c[0], c[1], 1, false, MouseEvent.BUTTON1)); });
        Shot.take(p[0], "screenshots/drawpad_before_minimise.png");
        Shot.onEdt(() -> p[0].setExtendedState(Frame.ICONIFIED)); Shot.pause(800);
        Shot.onEdt(() -> p[0].setExtendedState(Frame.NORMAL)); Shot.pause(800);
        Shot.take(p[0], "screenshots/drawpad_after_restore.png");
        Shot.onEdt(() -> { java.awt.Label l = (java.awt.Label) p[0].getComponent(0); System.out.println("label after 6 clicks and minimise/restore: '" + l.getText() + "'"); p[0].dispose(); });

        System.out.println();
        System.out.println("Repaint cost: redraw n stored points vs copy one 400x300 off-screen BufferedImage (mean of 200 repaints)");
        BufferedImage screen = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
        for (int n : new int[]{100, 1_000, 10_000, 100_000}) {
            List<Point> pts = new ArrayList<>();
            java.util.Random r = new java.util.Random(n);
            BufferedImage canvas = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
            Graphics2D cg = canvas.createGraphics();
            for (int i = 0; i < n; i++) { Point q = new Point(r.nextInt(400), r.nextInt(300)); pts.add(q); cg.fillOval(q.x - 3, q.y - 3, 6, 6); }  // drawn ONCE per click
            cg.dispose();
            double tPts = 0, tImg = 0;
            for (int rep = 0; rep < 220; rep++) {
                Graphics2D g = screen.createGraphics();
                long t0 = System.nanoTime();
                for (Point q : pts) g.fillOval(q.x - 3, q.y - 3, 6, 6);
                long t1 = System.nanoTime();
                g.drawImage(canvas, 0, 0, null);
                long t2 = System.nanoTime();
                g.dispose();
                if (rep >= 20) { tPts += t1 - t0; tImg += t2 - t1; }
            }
            System.out.printf("  n=%-7d points: %10.1f us/repaint | image copy: %7.1f us/repaint | memory: points ~%d KB vs image %d KB%n",
                    n, tPts / 200 / 1e3, tImg / 200 / 1e3, (long) n * 40 / 1024, 400 * 300 * 4 / 1024);
        }
        System.exit(0);
    }
}
