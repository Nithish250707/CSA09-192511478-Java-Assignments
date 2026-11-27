import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/** Same screen with (1) a single GridBagLayout and (2) absolute positioning. */
public class AlternativeLayouts {
    static JFrame gridBag() {
        JFrame f = new JFrame("Library Search (GridBagLayout)");
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 3, 3, 3);
        c.gridx = 0; c.gridy = 0; c.gridwidth = 6; c.fill = GridBagConstraints.HORIZONTAL; p.add(new JLabel("Campus Library – Catalogue Search"), c);
        c.gridwidth = 1; c.gridy = 1; c.fill = GridBagConstraints.NONE; c.anchor = GridBagConstraints.WEST;
        c.gridx = 0; p.add(new JLabel("Find:"), c);
        c.gridx = 1; p.add(new JTextField(22), c);
        c.gridx = 2; p.add(new JComboBox<>(new String[]{"All", "Books"}), c);
        c.gridx = 3; p.add(new JButton("Search"), c);
        c.gridx = 0; c.gridy = 2; c.gridwidth = 6; c.weightx = 1; c.weighty = 1; c.fill = GridBagConstraints.BOTH;
        p.add(new JScrollPane(new JTextArea("results...")), c);                  // only cell with weight -> grows
        c.gridy = 3; c.weighty = 0; c.fill = GridBagConstraints.NONE; c.anchor = GridBagConstraints.CENTER; c.gridwidth = 6;
        JPanel btn = new JPanel(); btn.add(new JButton("Prev")); btn.add(new JButton("Next")); btn.add(new JButton("Reserve"));
        p.add(btn, c);
        c.gridy = 4; c.anchor = GridBagConstraints.WEST; p.add(new JLabel("Ready."), c);
        f.setContentPane(p);
        return f;
    }

    static JFrame absolute() {
        JFrame f = new JFrame("Library Search (null layout)");
        JPanel p = new JPanel(null);
        JLabel t = new JLabel("Campus Library – Catalogue Search"); t.setBounds(10, 5, 400, 25); p.add(t);
        JLabel fl = new JLabel("Find:"); fl.setBounds(10, 35, 40, 25); p.add(fl);
        JTextField q = new JTextField(); q.setBounds(50, 35, 200, 25); p.add(q);
        JComboBox<String> cat = new JComboBox<>(new String[]{"All", "Books"}); cat.setBounds(255, 35, 100, 25); p.add(cat);
        JButton s = new JButton("Search"); s.setBounds(360, 35, 90, 25); p.add(s);
        JScrollPane sp = new JScrollPane(new JTextArea("results...")); sp.setBounds(10, 65, 440, 180); p.add(sp);
        JButton pr = new JButton("Prev"); pr.setBounds(110, 250, 80, 25); p.add(pr);
        JButton nx = new JButton("Next"); nx.setBounds(195, 250, 80, 25); p.add(nx);
        JButton rs = new JButton("Reserve"); rs.setBounds(280, 250, 90, 25); p.add(rs);
        JLabel st = new JLabel("Ready."); st.setBounds(10, 280, 300, 20); p.add(st);
        f.setContentPane(p);
        return f;
    }
}
