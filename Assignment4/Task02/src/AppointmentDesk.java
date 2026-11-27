import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.event.ItemEvent;
import java.awt.event.WindowEvent;
import java.awt.event.WindowListener;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.WindowConstants;

/** Hospital outpatient appointment desk; every event handler logs itself so the call order can be traced. */
public class AppointmentDesk extends JFrame {
    static void log(String s) { System.out.println("  [trace] " + s); }

    final JTextField patientId = new JTextField(10);
    final JList<String> departments;
    final JComboBox<String> doctor = new JComboBox<>();
    final JComboBox<String> slot = new JComboBox<>(new String[]{"09:00", "09:30", "10:00", "10:30", "11:00"});
    final JButton book = new JButton("Book"), clear = new JButton("Clear");
    final JLabel message = new JLabel(" ");
    private final Map<String, List<String>> doctorsByDept;      // loaded ONCE
    private boolean bookingInProgress = false;
    BooleanSupplier confirmClose = () -> true;                  // replaced by a JOptionPane in real use; injectable for the demo

    public AppointmentDesk(Map<String, List<String>> doctorsByDept) {
        super("Outpatient Appointment Desk");
        this.doctorsByDept = doctorsByDept;
        departments = new JList<>(doctorsByDept.keySet().stream().sorted().toArray(String[]::new));
        JPanel form = new JPanel(new GridLayout(4, 2, 6, 6));
        form.setBorder(BorderFactory.createTitledBorder("New appointment"));
        form.add(new JLabel("Patient ID")); form.add(patientId);
        form.add(new JLabel("Doctor")); form.add(doctor);
        form.add(new JLabel("Time slot")); form.add(slot);
        JPanel buttons = new JPanel(); buttons.add(book); buttons.add(clear);
        form.add(buttons);
        JPanel deptPanel = new JPanel(new BorderLayout());
        deptPanel.setBorder(BorderFactory.createTitledBorder("Department"));
        deptPanel.add(departments);
        add(deptPanel, BorderLayout.WEST); add(form, BorderLayout.CENTER); add(message, BorderLayout.SOUTH);

        departments.addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) { log("valueChanged(ListSelectionEvent) -> refreshDoctors"); refreshDoctors(); } });
        patientId.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { bookingInProgress = true; }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { bookingInProgress = !patientId.getText().isEmpty(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { }
        });
        doctor.addItemListener(e -> { if (e.getStateChange() == ItemEvent.SELECTED) log("itemStateChanged(ItemEvent) doctor=" + e.getItem()); });
        book.addActionListener(e -> { log("actionPerformed(ActionEvent) Book"); book(); });
        clear.addActionListener(e -> { log("actionPerformed(ActionEvent) Clear"); patientId.setText(""); message.setText(" "); bookingInProgress = false; });

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowListener() {
            public void windowOpened(WindowEvent e) { log("windowOpened"); }
            public void windowActivated(WindowEvent e) { log("windowActivated"); }
            public void windowDeactivated(WindowEvent e) { log("windowDeactivated"); }
            public void windowIconified(WindowEvent e) { log("windowIconified"); }
            public void windowDeiconified(WindowEvent e) { log("windowDeiconified"); }
            public void windowClosing(WindowEvent e) {
                log("windowClosing (bookingInProgress=" + bookingInProgress + ")");
                if (!bookingInProgress || confirmClose.getAsBoolean()) { log("  -> confirmed, dispose()"); dispose(); }
                else log("  -> user chose to stay; window kept open");
            }
            public void windowClosed(WindowEvent e) { log("windowClosed"); }
        });
        setSize(560, 240);
    }

    /** Handler (a): refresh the doctor list for the selected department. */
    void refreshDoctors() {
        String dept = departments.getSelectedValue();
        DefaultComboBoxModel<String> m = new DefaultComboBoxModel<>();
        if (dept != null) for (String d : doctorsByDept.getOrDefault(dept, List.of())) m.addElement(d);
        doctor.setModel(m);
        doctor.setEnabled(m.getSize() > 0);
        message.setText(dept == null ? " " : m.getSize() + " doctor(s) in " + dept);
    }

    /** Handler (b): validate and book. */
    void book() {
        String id = patientId.getText().trim();
        if (!id.matches("P\\d{6}")) { message.setText("Error: patient ID must look like P123456"); return; }
        if (departments.getSelectedValue() == null) { message.setText("Error: select a department"); return; }
        if (doctor.getSelectedItem() == null) { message.setText("Error: select a doctor"); return; }
        if (slot.getSelectedItem() == null) { message.setText("Error: select a time slot"); return; }
        message.setText("Confirmed: " + id + " with " + doctor.getSelectedItem() + " at " + slot.getSelectedItem());
        bookingInProgress = false;
    }
}
