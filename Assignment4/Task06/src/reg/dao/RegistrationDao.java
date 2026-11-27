package reg.dao;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import reg.model.Event;
import reg.model.Registration;

/** Data-access layer: the ONLY class that contains SQL. */
public class RegistrationDao {
    private final String url;
    public RegistrationDao(String url) { this.url = url; }
    private Connection open() throws SQLException { return DriverManager.getConnection(url, "sa", ""); }

    public void runScript(Path sql) throws Exception {
        String text = Files.readString(sql).replaceAll("(?m)--.*$", "");
        try (Connection c = open(); Statement s = c.createStatement()) {
            for (String stmt : text.split(";")) if (!stmt.isBlank()) s.execute(stmt);
        }
    }
    public List<Event> events() throws SQLException {
        List<Event> l = new ArrayList<>();
        try (Connection c = open(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT event_id, title FROM event ORDER BY event_id")) {
            while (rs.next()) l.add(new Event(rs.getInt(1), rs.getString(2)));
        }
        return l;
    }
    public boolean exists(String regNo, int eventId) throws SQLException {
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement("SELECT 1 FROM registration WHERE student_reg_no = ? AND event_id = ?")) {
            ps.setString(1, regNo); ps.setInt(2, eventId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }
    /** Throws SQLIntegrityConstraintViolation-style SQLException (state 23xxx) on a duplicate. */
    public void insert(String regNo, String name, String dept, String email, int eventId) throws SQLException {
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO registration(student_reg_no, student_name, department, email, event_id) VALUES (?,?,?,?,?)")) {
            ps.setString(1, regNo); ps.setString(2, name); ps.setString(3, dept); ps.setString(4, email); ps.setInt(5, eventId);
            ps.executeUpdate();
        }
    }
    /** eventId = 0 means all events. One page using LIMIT/OFFSET. */
    public List<Registration> page(int eventId, int limit, int offset) throws SQLException {
        String sql = "SELECT r.reg_id, r.student_reg_no, r.student_name, r.department, r.email, r.event_id, e.title "
                + "FROM registration r JOIN event e ON e.event_id = r.event_id "
                + (eventId > 0 ? "WHERE r.event_id = ? " : "") + "ORDER BY r.reg_id LIMIT ? OFFSET ?";
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement(sql)) {
            int i = 1;
            if (eventId > 0) ps.setInt(i++, eventId);
            ps.setInt(i++, limit); ps.setInt(i, offset);
            List<Registration> l = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) l.add(new Registration(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getInt(6), rs.getString(7)));
            }
            return l;
        }
    }
    public int count(int eventId) throws SQLException {
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM registration" + (eventId > 0 ? " WHERE event_id = ?" : ""))) {
            if (eventId > 0) ps.setInt(1, eventId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }
    /** Bulk loader used only by the paging experiment. */
    public void bulkInsert(int n) throws SQLException {
        try (Connection c = open(); PreparedStatement ps = c.prepareStatement(
                "INSERT INTO registration(student_reg_no, student_name, department, email, event_id) VALUES (?,?,?,?,?)")) {
            c.setAutoCommit(false);
            for (int i = 0; i < n; i++) {
                ps.setString(1, String.format("2%08d", i)); ps.setString(2, "Student " + i); ps.setString(3, "CSE");
                ps.setString(4, "s" + i + "@simats.edu"); ps.setInt(5, 1 + i % 4); ps.addBatch();
                if (i % 5000 == 4999) ps.executeBatch();
            }
            ps.executeBatch(); c.commit();
        }
    }
}
