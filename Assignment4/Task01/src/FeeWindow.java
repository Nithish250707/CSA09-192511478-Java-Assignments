import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;

/** UI only: collects input, shows results. Each button has its own listener. */
public class FeeWindow extends JFrame {
    final JTextField regNo = new JTextField(12);
    final JTextField amount = new JTextField(12);
    final JButton pay = new JButton("Pay"), clear = new JButton("Clear"), receipt = new JButton("Receipt");
    final JLabel status = new JLabel("Enter register number and amount.");
    private final FeeService service;
    private long lastReceipt = -1;

    public FeeWindow(FeeService service) {
        super("Student Fee Payment");
        this.service = service;
        JPanel form = new JPanel(new GridLayout(2, 2, 6, 6));
        form.add(new JLabel("Register No:")); form.add(regNo);
        form.add(new JLabel("Amount (Rs):")); form.add(amount);
        JPanel buttons = new JPanel(new FlowLayout());
        buttons.add(pay); buttons.add(clear); buttons.add(receipt);
        receipt.setEnabled(false);
        add(form, BorderLayout.NORTH); add(buttons, BorderLayout.CENTER); add(status, BorderLayout.SOUTH);

        pay.addActionListener(e -> onPay());
        amount.addActionListener(e -> onPay());          // Enter in the amount field also pays
        clear.addActionListener(e -> { regNo.setText(""); amount.setText(""); status.setText("Cleared."); });
        receipt.addActionListener(e -> onReceipt());
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) { System.out.println("[window] closed - no connection left open (each call uses try-with-resources)"); }
        });
        pack();
        setSize(Math.max(getWidth(), 520), getHeight());
    }

    private void onPay() {
        String err = service.validate(regNo.getText(), amount.getText());   // instant feedback, no DB
        if (err != null) { status.setText("Error: " + err); return; }
        pay.setEnabled(false);
        status.setText("Contacting bank... please wait");
        new SwingWorker<FeeService.Result, Void>() {                       // slow work OFF the EDT
            @Override protected FeeService.Result doInBackground() { return service.pay(regNo.getText(), amount.getText()); }
            @Override protected void done() {                               // back ON the EDT
                try {
                    FeeService.Result r = get();
                    status.setText((r.ok() ? "Success: " : "Error: ") + r.message() + (r.ok() ? " (receipt #" + r.receiptNo() + ")" : ""));
                    if (r.ok()) { lastReceipt = r.receiptNo(); receipt.setEnabled(true); }
                } catch (Exception ex) { status.setText("Error: " + ex.getMessage()); }
                finally { pay.setEnabled(true); }
            }
        }.execute();
    }

    private void onReceipt() {
        try { status.setText(service.receipt(lastReceipt)); }
        catch (Exception ex) { status.setText("Error: could not load receipt"); }
    }
}
