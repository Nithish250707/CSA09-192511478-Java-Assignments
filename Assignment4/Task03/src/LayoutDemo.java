import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public class LayoutDemo {
    static String b(Component c) { Rectangle r = SwingUtilities.convertRectangle(c.getParent(), c.getBounds(), SwingUtilities.getRootPane(c)); return r.width + "x" + r.height + " @(" + r.x + "," + r.y + ")"; }
    static int containers(Container c) { int n = 1; for (Component k : c.getComponents()) if (k instanceof Container ct && ct.getComponentCount() > 0) n += containers(ct); return n; }

    public static void main(String[] args) throws Exception {
        LibrarySearch[] w = new LibrarySearch[1];
        Shot.onEdt(() -> { w[0] = new LibrarySearch(); w[0].setLocation(100, 100); w[0].query.setText("Operating Systems"); w[0].setVisible(true); w[0].search.doClick(); });
        int[][] sizes = {{520, 360}, {760, 520}, {1000, 700}};
        System.out.println("Nested BorderLayout/FlowLayout/CardLayout - region sizes at three window sizes");
        System.out.printf("%-10s %-26s %-26s %-26s %-26s%n", "window", "search row", "results (centre)", "Search button", "Reserve button");
        for (int[] s : sizes) {
            Shot.onEdt(() -> { w[0].setSize(s[0], s[1]); w[0].validate(); });
            Shot.take(w[0], "screenshots/nested_" + s[0] + "x" + s[1] + ".png");
            Shot.onEdt(() -> System.out.printf("%-10s %-26s %-26s %-26s %-26s%n", s[0] + "x" + s[1], b(w[0].searchRow), b(w[0].centre), b(w[0].search), b(w[0].reserve)));
        }
        // Fix for the defect seen at 520 px: never let the window get narrower than the search row's preferred width
        Shot.onEdt(() -> { w[0].setMinimumSize(new java.awt.Dimension(w[0].searchRow.getPreferredSize().width + 20, 300)); w[0].setSize(520, 360); w[0].validate();
            System.out.println("after setMinimumSize: requested 520x360, actual " + w[0].getWidth() + "x" + w[0].getHeight() + ", Search button " + b(w[0].search)); });
        Shot.take(w[0], "screenshots/nested_min_size_fix.png");
        Shot.onEdt(() -> { w[0].setSize(1000, 700); w[0].query.setText(""); w[0].search.doClick(); });
        Shot.take(w[0], "screenshots/nested_empty_card.png");

        JFrame[] alt = new JFrame[2];
        Shot.onEdt(() -> { alt[0] = AlternativeLayouts.gridBag(); alt[1] = AlternativeLayouts.absolute();
            alt[0].setLocation(140, 140); alt[1].setLocation(180, 180); alt[0].setSize(1000, 700); alt[1].setSize(1000, 700); alt[0].setVisible(true); alt[1].setVisible(true); });
        Shot.take(alt[0], "screenshots/gridbag_1000x700.png");
        Shot.take(alt[1], "screenshots/nulllayout_1000x700.png");

        System.out.println();
        System.out.println("Layout computation: 20,000 x (invalidate + validate) of the whole frame at 1000x700");
        JFrame[] all = {w[0], alt[0], alt[1]};
        String[] names = {"nested Border/Flow/Card", "single GridBagLayout", "null layout (setBounds)"};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            Shot.onEdt(() -> {
                JFrame f = all[k]; f.setSize(1000, 700);
                for (int r = 0; r < 2_000; r++) { f.getContentPane().invalidate(); f.validate(); }
                long t0 = System.nanoTime();
                for (int r = 0; r < 20_000; r++) { f.getContentPane().invalidate(); f.validate(); }
                long t1 = System.nanoTime();
                System.out.printf("  %-26s %8.2f us per layout pass, containers with children = %d, components total = %d%n",
                        names[k], (t1 - t0) / 1e3 / 20_000, containers(f.getContentPane()), count(f.getContentPane()));
            });
        }
        Shot.onEdt(() -> { for (JFrame f : all) f.dispose(); });
        System.exit(0);
    }
    static int count(Container c) { int n = 0; for (Component k : c.getComponents()) { n++; if (k instanceof Container ct) n += count(ct); } return n; }
}
