import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Task A5 - supporting experiment: Rs 500 hostel wallet -> canteen wallet, with a crash between the two updates. */
public class WalletTransaction {
    static final String URL = "jdbc:h2:./data/wallets;MODE=MySQL";

    static void reset(Connection c) throws SQLException {
        try (Statement s = c.createStatement()) {
            s.execute("DROP TABLE IF EXISTS wallet");
            s.execute("CREATE TABLE wallet(id VARCHAR(20) PRIMARY KEY, balance DECIMAL(10,2) NOT NULL CHECK (balance >= 0))");
            s.execute("INSERT INTO wallet VALUES ('HOSTEL-192511478', 2000.00), ('CANTEEN-192511478', 100.00)");
        }
    }
    static String balances(Connection c) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT id, balance FROM wallet ORDER BY id")) {
            StringBuilder sb = new StringBuilder(); BigDecimal total = BigDecimal.ZERO;
            while (rs.next()) { sb.append(rs.getString(1)).append('=').append(rs.getBigDecimal(2)).append("  "); total = total.add(rs.getBigDecimal(2)); }
            return sb + "TOTAL=" + total;
        }
    }
    static void debit(Connection c, String id, BigDecimal amt) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE wallet SET balance = balance - ? WHERE id = ? AND balance >= ?")) {
            ps.setBigDecimal(1, amt); ps.setString(2, id); ps.setBigDecimal(3, amt);
            if (ps.executeUpdate() != 1) throw new SQLException("insufficient balance or no wallet " + id);
        }
    }
    static void credit(Connection c, String id, BigDecimal amt) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE wallet SET balance = balance + ? WHERE id = ?")) {
            ps.setBigDecimal(1, amt); ps.setString(2, id);
            if (ps.executeUpdate() != 1) throw new SQLException("no wallet " + id);
        }
    }

    /** crashAfterDebit simulates the program failing between the two updates. */
    static void transfer(Connection c, boolean useTransaction, boolean crashAfterDebit) throws SQLException {
        BigDecimal amt = new BigDecimal("500.00");
        boolean old = c.getAutoCommit();
        c.setAutoCommit(!useTransaction);
        try {
            debit(c, "HOSTEL-192511478", amt);
            if (crashAfterDebit) throw new IllegalStateException("simulated crash between the two updates");
            credit(c, "CANTEEN-192511478", amt);
            if (useTransaction) c.commit();
        } catch (SQLException | RuntimeException e) {
            if (useTransaction) c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(old);
        }
    }

    public static void main(String[] args) throws Exception {
        try (Connection c = DriverManager.getConnection(URL, "sa", "")) {
            for (boolean tx : new boolean[]{false, true}) {
                reset(c);
                System.out.println((tx ? "ONE TRANSACTION (commit/rollback)" : "TWO AUTO-COMMIT STATEMENTS") + ":");
                System.out.println("  before        : " + balances(c));
                try { transfer(c, tx, true); } catch (RuntimeException e) { System.out.println("  failure       : " + e.getMessage()); }
                System.out.println("  after failure : " + balances(c) + (tx ? "" : "   <-- Rs 500 has vanished"));
                transfer(c, tx, false);
                System.out.println("  after a normal transfer: " + balances(c));
                System.out.println();
            }
            // time: 2 auto-commit updates vs 1 transaction of 2 updates (file database)
            reset(c);
            try (Statement s = c.createStatement()) { s.execute("UPDATE wallet SET balance = 10000000"); }
            int n = 5_000;
            for (int rep = 0; rep < 2; rep++) {
                long t0 = System.nanoTime();
                for (int i = 0; i < n; i++) transfer(c, false, false);
                long t1 = System.nanoTime();
                for (int i = 0; i < n; i++) transfer(c, true, false);
                long t2 = System.nanoTime();
                if (rep == 1) System.out.printf("Time per transfer (H2 file DB, %d transfers): two auto-commit updates %.1f us | one transaction %.1f us%n", n, (t1 - t0) / 1e3 / n, (t2 - t1) / 1e3 / n);
            }
        }
    }
}
