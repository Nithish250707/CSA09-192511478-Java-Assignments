import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class B3Experiments {
    static final String URL = "jdbc:h2:./data/transport;MODE=MySQL";
    static Connection con;

    static void reset() throws Exception {
        try (Statement s = con.createStatement()) {
            for (String q : Files.readString(Path.of("bus_pass.sql")).replaceAll("(?m)^--.*$", "").split(";")) if (!q.isBlank()) s.execute(q);
        }
    }
    static List<String[]> gen(int n, int from) {
        List<String[]> l = new ArrayList<>(n);
        for (int i = from; i < from + n; i++) l.add(new String[]{"P" + i, String.valueOf(192500000 + i % 1_000_000), "Student " + i, String.valueOf(1 + i % 40), String.valueOf(3500 + (i % 5) * 250)});
        return l;
    }
    static int count() throws SQLException { try (Statement s = con.createStatement(); ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM bus_pass")) { rs.next(); return rs.getInt(1); } }

    static long viaStatement(List<String[]> rows) throws SQLException {
        long t0 = System.nanoTime();
        try (Statement s = con.createStatement()) {
            for (String[] p : rows) s.executeUpdate("INSERT INTO bus_pass(pass_id, reg_no, name, route_no, amount) VALUES ('" + p[0] + "','" + p[1] + "','" + p[2] + "'," + p[3] + "," + p[4] + ")");
        }
        return System.nanoTime() - t0;
    }
    static long viaPrepared(List<String[]> rows) throws SQLException {
        long t0 = System.nanoTime();
        try (PreparedStatement ps = con.prepareStatement("INSERT INTO bus_pass(pass_id, reg_no, name, route_no, amount) VALUES (?, ?, ?, ?, ?)")) {
            for (String[] p : rows) { ps.setString(1, p[0]); ps.setString(2, p[1]); ps.setString(3, p[2]); ps.setInt(4, Integer.parseInt(p[3])); ps.setDouble(5, Double.parseDouble(p[4])); ps.executeUpdate(); }
        }
        return System.nanoTime() - t0;
    }
    static long viaBatch(List<String[]> rows) throws SQLException {
        long t0 = System.nanoTime();
        try (PreparedStatement ps = con.prepareStatement("INSERT INTO bus_pass(pass_id, reg_no, name, route_no, amount) VALUES (?, ?, ?, ?, ?)")) {
            int n = 0;
            for (String[] p : rows) { ps.setString(1, p[0]); ps.setString(2, p[1]); ps.setString(3, p[2]); ps.setInt(4, Integer.parseInt(p[3])); ps.setDouble(5, Double.parseDouble(p[4])); ps.addBatch(); if (++n % 1000 == 0) ps.executeBatch(); }
            ps.executeBatch();
        }
        return System.nanoTime() - t0;
    }
    static long viaMultiRow(List<String[]> rows, int perStmt) throws SQLException {
        long t0 = System.nanoTime();
        con.setAutoCommit(false);
        for (int i = 0; i < rows.size(); i += perStmt) {
            int m = Math.min(perStmt, rows.size() - i);
            StringBuilder sql = new StringBuilder("INSERT INTO bus_pass(pass_id, reg_no, name, route_no, amount) VALUES ");
            for (int k = 0; k < m; k++) sql.append(k == 0 ? "" : ",").append("(?,?,?,?,?)");
            try (PreparedStatement ps = con.prepareStatement(sql.toString())) {
                int j = 1;
                for (int k = 0; k < m; k++) { String[] p = rows.get(i + k); ps.setString(j++, p[0]); ps.setString(j++, p[1]); ps.setString(j++, p[2]); ps.setInt(j++, Integer.parseInt(p[3])); ps.setDouble(j++, Double.parseDouble(p[4])); }
                ps.executeUpdate();
            }
        }
        con.commit(); con.setAutoCommit(true);
        return System.nanoTime() - t0;
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(Path.of("data"));
        con = DriverManager.getConnection(URL, "sa", "");

        // ---------- B3.1 correctness on 10 records each ----------
        System.out.println("B3.1 - 10 records with each approach, verified with SELECT + ResultSetMetaData");
        String[] names = {"Statement", "PreparedStatement", "PreparedStatement batch", "PassLoader.loadAll"};
        for (int a = 0; a < 4; a++) {
            reset();
            List<String[]> rows = gen(10, 1);
            switch (a) { case 0 -> viaStatement(rows); case 1 -> viaPrepared(rows); case 2 -> viaBatch(rows); default -> PassLoader.loadAll(con, rows); }
            try (Statement s = con.createStatement(); ResultSet rs = s.executeQuery("SELECT * FROM bus_pass ORDER BY pass_id")) {
                ResultSetMetaData md = rs.getMetaData();
                int ok = 0, total = 0;
                while (rs.next()) { total++; String[] exp = rows.stream().filter(r -> { try { return r[0].equals(rs.getString(1)); } catch (SQLException e) { return false; } }).findFirst().orElseThrow();
                    if (exp[1].equals(rs.getString(2)) && exp[2].equals(rs.getString(3)) && Integer.parseInt(exp[3]) == rs.getInt(4) && Double.parseDouble(exp[4]) == rs.getDouble(5)) ok++; }
                System.out.printf("  %-24s rows=%d, rows matching input=%d%n", names[a], total, ok);
                if (a == 3) {
                    System.out.println("  ResultSetMetaData of bus_pass:");
                    for (int c = 1; c <= md.getColumnCount(); c++)
                        System.out.printf("    %-9s %-17s precision=%-3d scale=%d nullable=%s%n", md.getColumnName(c), md.getColumnTypeName(c), md.getPrecision(c), md.getScale(c), md.isNullable(c) == ResultSetMetaData.columnNoNulls ? "NO" : "YES");
                    try (ResultSet one = con.createStatement().executeQuery("SELECT * FROM bus_pass WHERE pass_id='P1'")) { one.next(); System.out.println("    sample row: " + one.getString(1) + ", " + one.getString(2) + ", " + one.getString(3) + ", " + one.getInt(4) + ", " + one.getBigDecimal(5)); }
                }
            }
        }

        // ---------- B3.2 timing ----------
        System.out.println();
        System.out.println("B3.2 - insert time in ms (H2 file database, auto-commit ON for a/b/c; d = loadAll: batch + one transaction)");
        System.out.printf("  %-9s %14s %20s %24s %22s %18s%n", "rows", "(a) Statement", "(b) PreparedStatement", "(c) PS + addBatch/1000", "(d) loadAll (tx+batch)", "multi-row INSERT x500");
        reset(); viaBatch(gen(5_000, 1)); reset();                               // warm-up
        for (int n : new int[]{1_000, 10_000, 100_000}) {
            reset(); double a = viaStatement(gen(n, 1)) / 1e6;
            reset(); double b = viaPrepared(gen(n, 1)) / 1e6;
            reset(); double c = viaBatch(gen(n, 1)) / 1e6;
            reset(); List<String[]> rows = gen(n, 1); long t0 = System.nanoTime(); int loaded = PassLoader.loadAll(con, rows); double d = (System.nanoTime() - t0) / 1e6;
            reset(); double m = viaMultiRow(gen(n, 1), 500) / 1e6;
            System.out.printf("  %-9d %14.1f %20.1f %24.1f %22.1f %18.1f   (loadAll returned %d, table has %d)%n", n, a, b, c, d, m, loaded, count());
        }

        // ---------- B3.3 auto-commit vs transaction, failure half-way ----------
        System.out.println();
        System.out.println("B3.3 - 10,000 passes, an invalid amount at row 5,001");
        List<String[]> bad = gen(10_000, 1);
        bad.get(5_000)[4] = "45O0";                                                   // letter O instead of zero
        reset();
        try { viaBatch(bad); } catch (RuntimeException | SQLException e) { System.out.println("  auto-commit batch : failed with " + e.getClass().getSimpleName() + " -> rows left in table = " + count()); }
        reset();
        try { PassLoader.loadAll(con, bad); } catch (RuntimeException | SQLException e) { System.out.println("  one transaction   : failed with " + e.getClass().getSimpleName() + " (" + e.getMessage() + ") -> rows left in table = " + count()); }
        reset();
        List<String[]> dup = gen(3_000, 1); dup.add(gen(1, 1).get(0));                 // duplicate primary key at the end -> SQLException from the DB
        try { PassLoader.loadAll(con, dup); } catch (SQLException e) { System.out.println("  one transaction, duplicate pass_id at row 3,001: " + e.getClass().getSimpleName() + " -> rows left = " + count()); }
        con.close();
    }
}
