package reg.app;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import reg.dao.RegistrationDao;
import reg.model.Event;
import reg.model.Registration;
import reg.service.RegistrationService;
import reg.ui.RegistrationFrame;

public class RegistrationDemo {
    static RegistrationFrame f;
    static void waitIdle() { do { Shot.pause(150); } while (f.busy); Shot.pause(150); }
    static void fill(String r, String n, String d, String m, int eventIndex) {
        Shot.onEdt(() -> { f.regNo.setText(r); f.name.setText(n); f.dept.setSelectedItem(d); f.email.setText(m); f.event.setSelectedIndex(eventIndex); f.register.doClick(); });
        waitIdle();
    }
    public static void main(String[] args) throws Exception {
        RegistrationDao dao = new RegistrationDao("jdbc:h2:mem:fest;MODE=MySQL;DB_CLOSE_DELAY=-1");
        dao.runScript(Path.of("schema.sql"));
        RegistrationService svc = new RegistrationService(dao);
        Shot.onEdt(() -> { f = new RegistrationFrame(svc); f.setLocation(100, 100); f.setVisible(true); });
        waitIdle();
        System.out.println("| # | Test | Input | Message shown | Rows in DB |");
        System.out.println("|---|---|---|---|---|");
        Object[][] tests = {
            {"normal", "192511478", "Nithish G", "CSE", "nithish@simats.edu", 3},
            {"normal", "192511479", "Priya R", "ECE", "priya.r@simats.edu", 1},
            {"normal", "192511478", "Nithish G", "CSE", "nithish@simats.edu", 1},
            {"invalid reg no", "19251147", "Arun", "CSE", "arun@simats.edu", 1},
            {"invalid name", "192511480", "R2D2", "CSE", "r2@simats.edu", 1},
            {"invalid email", "192511481", "Kavya", "MECH", "kavya-at-simats", 2},
            {"no event", "192511482", "Rahul", "CIVIL", "rahul@simats.edu", 0},
            {"no department", "192511483", "Meera", "", "meera@simats.edu", 4},
            {"DUPLICATE", "192511478", "Nithish G", "CSE", "nithish@simats.edu", 3},
            {"DUPLICATE (spaces)", " 192511479 ", "Priya R", "ECE", "priya.r@simats.edu", 1},
        };
        int i = 1;
        for (Object[] t : tests) {
            fill((String) t[1], (String) t[2], (String) t[3], (String) t[4], (Integer) t[5]);
            String[] msg = new String[1]; Shot.onEdt(() -> msg[0] = f.formMessage.getText());
            System.out.printf("| %d | %s | %s / %s / %s / event#%d | %s | %d |%n", i, t[0], t[1], t[2], t[4], (Integer) t[5], msg[0], svc.count(0));
            if (i == 1) Shot.take(f, "screenshots/1_normal_registration.png");
            if (i == 6) Shot.take(f, "screenshots/2_invalid_email.png");
            if (i == 9) Shot.take(f, "screenshots/3_duplicate_rejected.png");
            i++;
        }
        dao.bulkInsert(120);                                   // more rows so paging/filter are visible
        Shot.onEdt(f::showList); waitIdle();
        Shot.take(f, "screenshots/4_table_all_events_page1.png");
        Shot.onEdt(() -> f.filter.setSelectedIndex(3)); waitIdle();     // Coding Marathon
        String[] st = new String[1]; Shot.onEdt(() -> st[0] = f.tableStatus.getText() + " | rows on screen: " + f.model.getRowCount());
        System.out.println("\nFilter 'Coding Marathon': " + st[0]);
        Shot.take(f, "screenshots/5_filter_coding_marathon.png");
        Shot.onEdt(() -> f.export(Path.of("registrations_export.csv")));
        Shot.onEdt(() -> System.out.println("Export: " + f.tableStatus.getText()));
        Shot.onEdt(f::dispose);

        // ---------------- Alternative concept: load everything vs page with LIMIT/OFFSET ----------------
        System.out.println();
        System.out.println("Alternative: 100,000 registrations - load ALL into the table model vs ONE page of 50");
        RegistrationDao big = new RegistrationDao("jdbc:h2:mem:big;MODE=MySQL;DB_CLOSE_DELAY=-1");
        big.runScript(Path.of("schema.sql"));
        big.bulkInsert(100_000);
        com.sun.management.ThreadMXBean mx = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        for (int rep = 0; rep < 2; rep++) {
            long a0 = mx.getCurrentThreadAllocatedBytes(), t0 = System.nanoTime();
            List<Registration> all = big.page(0, Integer.MAX_VALUE, 0);
            javax.swing.table.DefaultTableModel m1 = new javax.swing.table.DefaultTableModel(new String[]{"#", "Reg", "Name", "Dept", "Mail", "Event"}, 0);
            for (Registration x : all) m1.addRow(new Object[]{x.id(), x.regNo(), x.name(), x.dept(), x.email(), x.eventTitle()});
            long t1 = System.nanoTime(), a1 = mx.getCurrentThreadAllocatedBytes();
            List<Registration> page = big.page(0, 50, 50_000);
            javax.swing.table.DefaultTableModel m2 = new javax.swing.table.DefaultTableModel(new String[]{"#", "Reg", "Name", "Dept", "Mail", "Event"}, 0);
            for (Registration x : page) m2.addRow(new Object[]{x.id(), x.regNo(), x.name(), x.dept(), x.email(), x.eventTitle()});
            long t2 = System.nanoTime(), a2 = mx.getCurrentThreadAllocatedBytes();
            List<Registration> first = big.page(0, 50, 0);
            long t3 = System.nanoTime();
            if (rep == 1) {
                System.out.printf("  load all  : %6d rows, %8.1f ms, %8.1f MB allocated%n", m1.getRowCount(), (t1 - t0) / 1e6, (a1 - a0) / 1e6);
                System.out.printf("  one page  : %6d rows, %8.1f ms (page at OFFSET 50,000), %8.3f MB allocated%n", m2.getRowCount(), (t2 - t1) / 1e6, (a2 - a1) / 1e6);
                System.out.printf("  first page: %6d rows, %8.1f ms (OFFSET 0)%n", first.size(), (t3 - t2) / 1e6);
            }
        }
        System.exit(0);
    }
}
