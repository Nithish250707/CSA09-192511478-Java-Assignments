// Step 2: method name fixed (mouseClicked) and label updated, but still drawing with getGraphics() and not storing points.
import java.awt.*;
import java.awt.event.*;

public class DrawPad extends Frame {
    int count = 0; Label status = new Label("Clicks: 0"); int paintCalls = 0;
    public DrawPad() {
        super("Draw Pad (getGraphics version)");
        add(status, BorderLayout.SOUTH);
        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                count++; status.setText("Clicks: " + count);
                Graphics g = getGraphics(); g.fillOval(e.getX() - 3, e.getY() - 3, 6, 6); g.dispose();   // drawn once, not remembered
            }
        });
        addWindowListener(new WindowAdapter() {
            @Override public void windowIconified(WindowEvent e) { System.out.println("  windowIconified"); }
            @Override public void windowDeiconified(WindowEvent e) { System.out.println("  windowDeiconified -> the OS asks the window to repaint itself"); }
            @Override public void windowClosing(WindowEvent e) { dispose(); }
        });
        setSize(400, 300);
    }
    @Override public void paint(Graphics g) { paintCalls++; super.paint(g); }    // default paint: knows nothing about the dots
    public static void main(String[] args) throws Exception {
        DrawPad p = new DrawPad();
        EventQueue.invokeAndWait(() -> { p.setLocation(150, 150); p.setVisible(true); });
        Thread.sleep(500);
        EventQueue.invokeAndWait(() -> {
            for (int i = 0; i < 5; i++)
                p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 80 + 50 * i, 120, 1, false, MouseEvent.BUTTON1));
            System.out.println("After 5 clicks: count = " + p.count + ", label = '" + p.status.getText() + "', points stored = 0 (none kept)");
        });
        int before = p.paintCalls;
        EventQueue.invokeAndWait(() -> p.setExtendedState(Frame.ICONIFIED)); Thread.sleep(800);
        EventQueue.invokeAndWait(() -> p.setExtendedState(Frame.NORMAL)); Thread.sleep(800);
        Shot.take(p, "../screenshots/getgraphics_after_restore.png");
        System.out.println("paint() calls after minimise/restore + screenshot: " + (p.paintCalls - before) + " - each one repaints only the background, so the dots are gone");
        p.dispose(); System.exit(0);
    }
}
