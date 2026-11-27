package reg.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import reg.model.Event;
import reg.model.Registration;
import reg.service.RegistrationService;

/** UI layer: two screens (Register form, Registrations table) switched by the menu. */
public class RegistrationFrame extends JFrame {
    public static final int PAGE = 50;
    private final RegistrationService service;
    public final JTextField regNo = new JTextField(12), name = new JTextField(18), email = new JTextField(18);
    public final JComboBox<String> dept = new JComboBox<>(new String[]{"", "CSE", "ECE", "MECH", "CIVIL", "AIDS"});
    public final JComboBox<Event> event = new JComboBox<>();
    public final JButton register = new JButton("Register");
    public final JLabel formMessage = new JLabel(" ");
    public final JComboBox<Object> filter = new JComboBox<>();
    public final DefaultTableModel model = new DefaultTableModel(new String[]{"#", "Reg No", "Name", "Dept", "E-mail", "Event"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    public final JTable table = new JTable(model);
    public final JButton prev = new JButton("< Prev"), next = new JButton("Next >");
    public final JLabel tableStatus = new JLabel(" ");
    public final JMenuItem miRegister = new JMenuItem("Register Student"), miList = new JMenuItem("View Registrations"),
            miExport = new JMenuItem("Export CSV..."), miExit = new JMenuItem("Exit");
    private final CardLayout cards = new CardLayout();
    private final JPanel screens = new JPanel(cards);
    private int pageNo = 0;
    public volatile boolean busy = false;

    public RegistrationFrame(RegistrationService service) {
        super("Cultural Committee – Event Registrations");
        this.service = service;
        // ---- menu bar
        JMenuBar bar = new JMenuBar();
        JMenu file = new JMenu("File"); file.add(miExport); file.addSeparator(); file.add(miExit);
        JMenu view = new JMenu("View"); view.add(miRegister); view.add(miList);
        bar.add(file); bar.add(view); setJMenuBar(bar);
        miRegister.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_1, java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        miList.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_2, java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()));
        // ---- screen 1: form
        JPanel form = new JPanel(new GridLayout(5, 2, 6, 6));
        form.setBorder(BorderFactory.createTitledBorder("Register a student"));
        form.add(new JLabel("Register No")); form.add(regNo);
        form.add(new JLabel("Name")); form.add(name);
        form.add(new JLabel("Department")); form.add(dept);
        form.add(new JLabel("E-mail")); form.add(email);
        form.add(new JLabel("Event")); form.add(event);
        JPanel formScreen = new JPanel(new BorderLayout());
        formScreen.add(form, BorderLayout.NORTH);
        JPanel act = new JPanel(new FlowLayout(FlowLayout.LEFT)); act.add(register); act.add(formMessage);
        formScreen.add(act, BorderLayout.CENTER);
        // ---- screen 2: table
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT)); top.add(new JLabel("Filter by event:")); top.add(filter);
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT)); nav.add(prev); nav.add(next); nav.add(tableStatus);
        JPanel listScreen = new JPanel(new BorderLayout());
        listScreen.add(top, BorderLayout.NORTH); listScreen.add(new JScrollPane(table), BorderLayout.CENTER); listScreen.add(nav, BorderLayout.SOUTH);
        screens.add(formScreen, "form"); screens.add(listScreen, "list");
        add(screens);
        // ---- handlers
        register.addActionListener(e -> onRegister());
        email.addActionListener(e -> onRegister());
        filter.addActionListener(e -> { pageNo = 0; loadPage(); });
        prev.addActionListener(e -> { if (pageNo > 0) { pageNo--; loadPage(); } });
        next.addActionListener(e -> { pageNo++; loadPage(); });
        miRegister.addActionListener(e -> cards.show(screens, "form"));
        miList.addActionListener(e -> { cards.show(screens, "list"); loadPage(); });
        miExport.addActionListener(e -> export(Path.of("registrations_export.csv")));
        miExit.addActionListener(e -> dispose());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(720, 420);
        loadEvents();
    }

    private void loadEvents() {
        busy = true;
        new SwingWorker<List<Event>, Void>() {
            @Override protected List<Event> doInBackground() throws Exception { return service.events(); }
            @Override protected void done() {
                try { List<Event> ev = get(); event.addItem(null); filter.addItem("All events");
                      for (Event x : ev) { event.addItem(x); filter.addItem(x); } }
                catch (Exception ex) { formMessage.setText("Cannot load events: " + ex.getMessage()); }
                finally { busy = false; }
            }
        }.execute();
    }

    private void onRegister() {
        register.setEnabled(false); busy = true;
        formMessage.setText("Saving...");
        String r = regNo.getText(), n = name.getText(), d = (String) dept.getSelectedItem(), m = email.getText();
        Event ev = (Event) event.getSelectedItem();
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                try { service.register(r, n, d, m, ev); return "OK:Registered " + r.trim() + " for " + ev.title(); }
                catch (RegistrationService.ValidationException ex) { return "ERR:Invalid input – " + ex.getMessage(); }
                catch (RegistrationService.DuplicateRegistrationException ex) { return "ERR:Duplicate – " + ex.getMessage(); }
                catch (Exception ex) { return "ERR:Database error – please retry"; }
            }
            @Override protected void done() {
                try { String s = get(); formMessage.setText(s.substring(s.indexOf(':') + 1)); formMessage.setForeground(s.startsWith("OK") ? new java.awt.Color(0, 120, 0) : java.awt.Color.RED); }
                catch (Exception ex) { formMessage.setText("Error"); }
                finally { register.setEnabled(true); busy = false; }
            }
        }.execute();
    }

    public void loadPage() {
        busy = true;
        Object sel = filter.getSelectedItem();
        int eventId = sel instanceof Event e ? e.id() : 0;
        int p = pageNo;
        tableStatus.setText("Loading...");
        new SwingWorker<Object[], Void>() {
            @Override protected Object[] doInBackground() throws Exception { return new Object[]{service.page(eventId, PAGE, p), service.count(eventId)}; }
            @Override @SuppressWarnings("unchecked") protected void done() {
                try {
                    List<Registration> rows = (List<Registration>) get()[0]; int total = (Integer) get()[1];
                    model.setRowCount(0);
                    for (Registration x : rows) model.addRow(new Object[]{x.id(), x.regNo(), x.name(), x.dept(), x.email(), x.eventTitle()});
                    int pages = Math.max(1, (total + PAGE - 1) / PAGE);
                    tableStatus.setText("Page " + (p + 1) + " of " + pages + " – " + total + " registration(s)");
                    prev.setEnabled(p > 0); next.setEnabled(p + 1 < pages);
                } catch (Exception ex) { tableStatus.setText("Cannot load: " + ex.getMessage()); }
                finally { busy = false; }
            }
        }.execute();
    }

    public void export(Path out) {
        try (PrintWriter w = new PrintWriter(out.toFile())) {
            w.println("reg_no,name,department,email,event");
            Object sel = filter.getSelectedItem();
            int eventId = sel instanceof Event e ? e.id() : 0;
            int total = service.count(eventId);
            for (int p = 0; p * PAGE < total; p++)
                for (Registration x : service.page(eventId, PAGE, p)) w.println(String.join(",", x.regNo(), x.name(), x.dept(), x.email(), x.eventTitle()));
            tableStatus.setText("Exported " + total + " rows to " + out.getFileName());
        } catch (Exception ex) { tableStatus.setText("Export failed: " + ex.getMessage()); }
    }
    public void showList() { miList.doClick(); }
    public void showForm() { miRegister.doClick(); }
}
