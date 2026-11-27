import java.awt.FlowLayout;
import java.awt.event.*;
import javax.swing.*;

/** (a) The frame itself implements ActionListener. */
public class ConverterA extends JFrame implements ActionListener {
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
    public ConverterA() {
        build("Converter (a) frame implements ActionListener");
        convert.addActionListener(this);
        amount.addActionListener(this);
    }
    @Override public void actionPerformed(ActionEvent e) {
        if (e.getSource() == convert || e.getSource() == amount) {
            String r = compute();
            result.setText(r);
            JOptionPane.showMessageDialog(this, r, "Conversion result", JOptionPane.INFORMATION_MESSAGE);
        }
    }
}
