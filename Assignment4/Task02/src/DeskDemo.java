import java.awt.event.WindowEvent;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DeskDemo {
    public static void main(String[] args) throws Exception {
        Map<String, List<String>> doctors = new LinkedHashMap<>();
        doctors.put("Cardiology", List.of("Dr. Rao", "Dr. Iyer"));
        doctors.put("Orthopaedics", List.of("Dr. Khan", "Dr. Mehta", "Dr. Paul"));
        doctors.put("Paediatrics", List.of("Dr. Devi"));
        AppointmentDesk[] d = new AppointmentDesk[1];
        System.out.println("Event trace from opening to closing the window:");
        Shot.onEdt(() -> { AppointmentDesk.log("constructor finished; setVisible(true)"); d[0] = new AppointmentDesk(doctors); d[0].setLocation(140, 140); d[0].setVisible(true); });
        Shot.pause(800);
        Shot.onEdt(() -> d[0].departments.setSelectedValue("Orthopaedics", true));
        Shot.take(d[0], "screenshots/1_doctors_for_orthopaedics.png");
        Shot.onEdt(() -> { d[0].patientId.setText("12345"); d[0].book.doClick(); });
        Shot.take(d[0], "screenshots/2_invalid_patient_id.png");
        Shot.onEdt(() -> { d[0].departments.setSelectedValue("Cardiology", true); d[0].doctor.setSelectedIndex(1); d[0].slot.setSelectedItem("10:30"); d[0].patientId.setText("P204518"); d[0].book.doClick(); });
        Shot.take(d[0], "screenshots/3_booking_confirmed.png");
        Shot.onEdt(() -> d[0].patientId.setText("P777777"));       // a new booking started but not finished
        Shot.onEdt(() -> { d[0].confirmClose = () -> { AppointmentDesk.log("  confirm dialog: 'Booking in progress - close anyway?' -> No"); return false; };
                           d[0].dispatchEvent(new WindowEvent(d[0], WindowEvent.WINDOW_CLOSING)); });
        Shot.onEdt(() -> { d[0].confirmClose = () -> { AppointmentDesk.log("  confirm dialog: 'Booking in progress - close anyway?' -> Yes"); return true; };
                           d[0].dispatchEvent(new WindowEvent(d[0], WindowEvent.WINDOW_CLOSING)); });
        Shot.pause(500);

        // ---- Alternative concept: query DB on every department change vs Map loaded once ----
        System.out.println();
        System.out.println("Alternative: doctor list per department change - DB query each time vs Map loaded once (H2 in-memory)");
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:opd;DB_CLOSE_DELAY=-1"); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE doctor(id INT PRIMARY KEY, name VARCHAR(40), dept VARCHAR(30))");
            s.execute("CREATE INDEX ix_dept ON doctor(dept)");
            int d_ = 40, m = 2_000;
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO doctor VALUES (?, ?, ?)")) {
                for (int i = 0; i < m; i++) { ps.setInt(1, i); ps.setString(2, "Dr. " + i); ps.setString(3, "Dept" + (i % d_)); ps.addBatch(); }
                ps.executeBatch();
            }
            int changes = 10_000;
            for (int rep = 0; rep < 2; rep++) {
                long t0 = System.nanoTime(); long sink = 0;
                try (PreparedStatement q = c.prepareStatement("SELECT name FROM doctor WHERE dept = ?")) {
                    for (int i = 0; i < changes; i++) { q.setString(1, "Dept" + (i % d_)); try (ResultSet rs = q.executeQuery()) { while (rs.next()) sink += rs.getString(1).length(); } }
                }
                long t1 = System.nanoTime();
                Map<String, List<String>> cache = new LinkedHashMap<>();
                try (ResultSet rs = s.executeQuery("SELECT dept, name FROM doctor")) { while (rs.next()) cache.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getString(2)); }
                long t2 = System.nanoTime();
                for (int i = 0; i < changes; i++) for (String n : cache.get("Dept" + (i % d_))) sink += n.length();
                long t3 = System.nanoTime();
                if (rep == 1) System.out.printf("  d=%d departments, m=%d doctors, %d changes: DB per change %.1f us/change | Map: load once %.1f ms, then %.2f us/change%n",
                        d_, m, changes, (t1 - t0) / 1e3 / changes, (t2 - t1) / 1e6, (t3 - t2) / 1e3 / changes);
                if (sink == -1) System.out.println();
            }
        }
        System.exit(0);
    }
}
