import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Task B2 - unsafe string-built login vs PreparedStatement vs "escape quotes" vs regex whitelist. */
public class LoginCheck {
    static Connection con;

    static String unsafe(String id, String pwd) {
        String sql = "SELECT * FROM users WHERE id= '" + id + "' AND pwd= '" + pwd + "'";
        try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            return rs.next() ? "ACCEPTED as " + rs.getString("id") + " (" + rs.getString("role") + ")" : "rejected";
        } catch (SQLException e) { return "SQL error: " + e.getMessage().split("\n")[0]; }
    }
    static String safe(String id, String pwd) {
        try (PreparedStatement ps = con.prepareStatement("SELECT * FROM users WHERE id = ? AND pwd = ?")) {
            ps.setString(1, id); ps.setString(2, pwd);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? "ACCEPTED as " + rs.getString("id") + " (" + rs.getString("role") + ")" : "rejected"; }
        } catch (SQLException e) { return "SQL error: " + e.getMessage(); }
    }
    static String escaped(String id, String pwd) { return unsafe(id.replace("'", "''"), pwd.replace("'", "''")); }
    static String regex(String id, String pwd) {
        if (!id.matches("[A-Za-z0-9]{1,30}") || !pwd.matches("[A-Za-z0-9!@#$%^&*]{1,60}")) return "rejected by validation";
        return unsafe(id, pwd);
    }

    public static void main(String[] args) throws Exception {
        con = DriverManager.getConnection("jdbc:h2:mem:logintest;MODE=MySQL", "sa", "");
        try (Statement s = con.createStatement()) { for (String q : Files.readString(Path.of("test_users.sql")).replaceAll("(?m)^--.*$", "").split(";")) if (!q.isBlank()) s.execute(q); }

        String[][] inputs = {
            {"192511478", "nithish@123", "valid login"},
            {"192511478", "wrong", "wrong password"},
            {"admin", "' OR '1'='1", "tautology in password"},
            {"admin'--", "anything", "comment out the password check"},
            {"' OR 1=1 --", "x", "first row of the table"},
            {"admin", "x' UNION SELECT 'admin','x','ADMIN", "UNION injection"},
            {"o'brien", "irish#1", "LEGITIMATE user with a quote in the id"},
        };
        System.out.println("| Input id | Input pwd | Intent | Unsafe concatenation | PreparedStatement | Escape quotes | Regex whitelist |");
        System.out.println("|---|---|---|---|---|---|---|");
        for (String[] in : inputs)
            System.out.printf("| `%s` | `%s` | %s | %s | %s | %s | %s |%n", in[0], in[1], in[2], unsafe(in[0], in[1]), safe(in[0], in[1]), escaped(in[0], in[1]), regex(in[0], in[1]));
        System.out.println();
        System.out.println("SQL actually executed by the unsafe version for the tautology:");
        System.out.println("  SELECT * FROM users WHERE id= 'admin' AND pwd= '' OR '1'='1'");

        // cost per query
        int n = 20_000;
        for (int rep = 0; rep < 2; rep++) {
            long t0 = System.nanoTime(); for (int i = 0; i < n; i++) unsafe("192511478", "nithish@123");
            long t1 = System.nanoTime(); for (int i = 0; i < n; i++) safe("192511478", "nithish@123");
            long t2 = System.nanoTime();
            try (PreparedStatement ps = con.prepareStatement("SELECT * FROM users WHERE id = ? AND pwd = ?")) {
                for (int i = 0; i < n; i++) { ps.setString(1, "192511478"); ps.setString(2, "nithish@123"); try (ResultSet rs = ps.executeQuery()) { rs.next(); } }
            }
            long t3 = System.nanoTime(); for (int i = 0; i < n; i++) "192511478".matches("[A-Za-z0-9]{1,30}"); long t4 = System.nanoTime();
            if (rep == 1) System.out.printf("%nTime per login query (%d queries): string-built Statement %.1f us | PreparedStatement prepared each time %.1f us | PreparedStatement re-used %.1f us | regex validation alone %.2f us%n",
                    n, (t1 - t0) / 1e3 / n, (t2 - t1) / 1e3 / n, (t3 - t2) / 1e3 / n, (t4 - t3) / 1e3 / n);
        }
    }
}
