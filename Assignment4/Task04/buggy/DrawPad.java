// The given faulty program (imports + main added so it can run).
import java.awt.*;
import java.awt.event.*;

public class DrawPad extends Frame {
int count = 0; Label status = new Label("Clicks: 0");
public DrawPad() {
add(status, BorderLayout.SOUTH);
addMouseListener(new MouseAdapter() {
public void mouseclicked(MouseEvent e) {
count++;
Graphics g = getGraphics(); g.fillOval(e.getX(), e.getY(), 6, 6);
}
});
setSize(400, 300); setVisible(true);
}
public static void main(String[] args) throws Exception {
    DrawPad p = new DrawPad();
    EventQueue.invokeAndWait(() -> {
        for (int i = 0; i < 3; i++)
            p.dispatchEvent(new MouseEvent(p, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 100 + 40 * i, 120, 1, false, MouseEvent.BUTTON1));
    });
    EventQueue.invokeAndWait(() -> System.out.println("After 3 dispatched MOUSE_CLICKED events: count = " + p.count + ", label = '" + p.status.getText() + "'"));
    p.dispose(); System.exit(0);
}
}
