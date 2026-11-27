import java.awt.FlowLayout;
import java.awt.event.*;
import javax.swing.*;

/** Alternative: ONE shared Action used by a button, a menu item and a keyboard shortcut (Ctrl/Cmd+K). */
public class ConverterE extends JFrame {
    final JTextField amount = new JTextField(10);
    final JComboBox<String> from = new JComboBox<>(new String[]{"INR", "USD", "EUR"});
    final JComboBox<String> to = new JComboBox<>(new String[]{"USD", "EUR", "INR"});
    final JButton convert = new JButton("Convert");
    final JLabel result = new JLabel(" ");
    static double inInr(String c) { return switch (c) { case "USD" -> 83.5; case "EUR" -> 90.9; default -> 1.0; }; }
    String compute() {
        try { double a = Double.parseDouble(amount.getText().trim());
              return String.format("%.2f %s", a * inInr((String) from.getSelectedItem()) / inInr((String) to.getSelectedItem()), to.getSelectedItem()); }
        catch (NumberFormatException ex) { return "Invalid amount"; }
    }
    void build(String title) {
        setTitle(title); setLayout(new FlowLayout());
        add(amount); add(from); add(new JLabel("to")); add(to); add(convert); add(result);
        addWindowListener(new WindowAdapter() { @Override public void windowClosing(WindowEvent e) { dispose(); } });
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(520, 90);
    }
    final Action convertAction = new AbstractAction("Convert") {
        @Override public void actionPerformed(ActionEvent e) {
            String r = compute(); result.setText(r);
            JOptionPane.showMessageDialog(ConverterE.this, r, "Conversion result", JOptionPane.INFORMATION_MESSAGE);
        }
    };
    final JMenuItem menuItem = new JMenuItem(convertAction);
    public ConverterE() {
        build("Converter (e) shared Action");
        convert.setAction(convertAction);
        amount.setAction(convertAction);                          // Enter key
        JMenuBar bar = new JMenuBar(); JMenu m = new JMenu("Tools"); m.add(menuItem); bar.add(m); setJMenuBar(bar);
        KeyStroke ks = KeyStroke.getKeyStroke(KeyEvent.VK_K, java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        menuItem.setAccelerator(ks);
    }
}
