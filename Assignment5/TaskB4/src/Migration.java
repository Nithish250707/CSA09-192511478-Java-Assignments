import java.io.BufferedReader;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Task B4 - migrate the pass file into the database (validated, batched, one transaction) + metadata + scale tests. */
public class Migration {
    static final String URL = "jdbc:h2:./data/transport_all;MODE=MySQL";
    record Row(int id, String reg, String name, int route, String stop, LocalDate valid, BigDecimal amount) { }

    /** Validates one CSV line (A1 format). Returns the row, or adds a failure message and returns null. */
    static Row validate(String line, int lineNo, Set<Integer> seen, List<String> failures) {
        if (line.isBlank()) { failures.add("line " + lineNo + ": empty line"); return null; }
        List<String> f = BusPassFileStore.parse(line);
        if (f == null) { failures.add("line " + lineNo + ": unbalanced quote"); return null; }
        if (f.size() != 7) { failures.add("line " + lineNo + ": expected 7 fields, found " + f.size()); return null; }
        try {
            int id = Integer.parseInt(f.get(0).trim());
            String reg = f.get(1).trim();
            if (!reg.matches("\\d{9}")) { failures.add("line " + lineNo + ": register number '" + reg + "' is not 9 digits"); return null; }
            int route = Integer.parseInt(f.get(3).trim());
            if (route < 1 || route > 99) { failures.add("line " + lineNo + ": route " + route + " out of range 1..99"); return null; }
            LocalDate valid = LocalDate.parse(f.get(5).trim());
            BigDecimal amt = new BigDecimal(f.get(6).trim());
            if (amt.signum() < 0) { failures.add("line " + lineNo + ": negative amount"); return null; }
            if (!seen.add(id)) { failures.add("line " + lineNo + ": duplicate pass ID " + id); return null; }
            return new Row(id, reg, f.get(2), route, f.get(4), valid, amt);
        } catch (RuntimeException e) {
            failures.add("line " + lineNo + ": " + e.getClass().getSimpleName() + " (" + e.getMessage() + ")");
            return null;
        }
    }

    /** Reads + validates the whole file, then loads valid rows in batches of 1,000 inside ONE transaction. */
    static int migrate(Connection con, Path file, List<String> failures) throws Exception {
        List<Row> valid = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        try (BufferedReader r = Files.newBufferedReader(file)) {
            String line; int n = 0;
            while ((line = r.readLine()) != null) {
                n++;
                if (n == 1 && line.startsWith("pass_id")) continue;
                Row row = validate(line, n, seen, failures);
                if (row != null) valid.add(row);
            }
        }
        boolean old = con.getAutoCommit();
        con.setAutoCommit(false);
        try (PreparedStatement ps = con.prepareStatement("INSERT INTO bus_pass_all(pass_id, reg_no, name, route_no, stop, valid_until, amount) VALUES (?,?,?,?,?,?,?)")) {
            int k = 0;
            for (Row x : valid) {
                ps.setInt(1, x.id()); ps.setString(2, x.reg()); ps.setString(3, x.name()); ps.setInt(4, x.route());
                ps.setString(5, x.stop()); ps.setDate(6, Date.valueOf(x.valid())); ps.setBigDecimal(7, x.amount());
                ps.addBatch();
                if (++k % 1000 == 0) ps.executeBatch();
            }
            ps.executeBatch();
            con.commit();
            return valid.size();
        } catch (SQLException | RuntimeException e) {
            con.rollback();
            throw e;
        } finally {
            con.setAutoCommit(old);
        }
    }

    static void reset(Connection c) throws Exception {
        try (Statement s = c.createStatement()) {
            for (String q : Files.readString(Path.of("schema_b4.sql")).replaceAll("(?m)^--.*$", "").split(";")) if (!q.isBlank()) s.execute(q);
        }
    }
    static void writeFile(Path p, int n, boolean inject) throws Exception {
        try (var w = Files.newBufferedWriter(p)) {
            w.write(BusPassFileStore.HEADER); w.newLine();
            for (int i = 0; i < n; i++) {
                String name = i % 97 == 0 ? "\"Kumar, R. \"\"Ravi\"\"\"" : "Student " + i;
                w.write((100000 + i) + "," + (192500000 + i % 900000) + "," + name + "," + (1 + i % 40) + ",Stop-" + (i % 120) + ",2027-05-31,4500.00");
                w.newLine();
                if (inject && i == 10) { w.write("100011x,192500011,Bad Id,3,Stop-1,2027-05-31,4500.00"); w.newLine(); }
                if (inject && i == 20) { w.write("100021,19250002,Short Reg,3,Stop-1,2027-05-31,4500.00"); w.newLine(); }
                if (inject && i == 30) { w.write("100031,192500031,Route Zero,0,Stop-1,2027-05-31,4500.00"); w.newLine(); }
                if (inject && i == 40) { w.write("100041,192500041,Bad Date,3,Stop-1,2027-02-30,4500.00"); w.newLine(); }
                if (inject && i == 50) { w.write("100051,192500051,Neg Amount,3,Stop-1,2027-05-31,-10.00"); w.newLine(); }
                if (inject && i == 60) { w.write("100005,192500005,Duplicate Id,3,Stop-1,2027-05-31,4500.00"); w.newLine(); }
                if (inject && i == 70) { w.newLine(); }
                if (inject && i == 80) { w.write("100081,192500081,Too,Few"); w.newLine(); }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(Path.of("data"));
        try (Connection con = DriverManager.getConnection(URL, "sa", "")) {
            // ---------- B4.1 migration with failure report ----------
            reset(con);
            Path file = Path.of("data/passes_8000.csv");
            writeFile(file, 8_000, true);
            List<String> failures = new ArrayList<>();
            long t0 = System.nanoTime();
            int loaded = migrate(con, file, failures);
            long t1 = System.nanoTime();
            System.out.printf("B4.1 migration of %s: %d rows loaded, %d records failed validation, %.0f ms%n", file, loaded, failures.size(), (t1 - t0) / 1e6);
            System.out.println("Failure report:");
            failures.forEach(f -> System.out.println("  " + f));
            Files.write(Path.of("migration_failures.txt"), failures);
            try (Statement s = con.createStatement(); ResultSet rs = s.executeQuery("SELECT COUNT(*), COUNT(DISTINCT pass_id), SUM(amount) FROM bus_pass_all")) {
                rs.next(); System.out.println("Check in DB: rows=" + rs.getInt(1) + ", distinct ids=" + rs.getInt(2) + ", total amount=" + rs.getBigDecimal(3));
            }

            // ---------- B4.2 DatabaseMetaData ----------
            System.out.println();
            DatabaseMetaData md = con.getMetaData();
            System.out.println("B4.2 DatabaseMetaData");
            System.out.println("  product : " + md.getDatabaseProductName() + " " + md.getDatabaseProductVersion());
            System.out.println("  driver  : " + md.getDriverName() + " " + md.getDriverVersion() + " (JDBC " + md.getJDBCMajorVersion() + "." + md.getJDBCMinorVersion() + ")");
            System.out.println("  URL     : " + md.getURL() + ", user " + md.getUserName());
            System.out.println("  transactions supported: " + md.supportsTransactions() + ", batch updates: " + md.supportsBatchUpdates()
                    + ", default isolation: " + md.getDefaultTransactionIsolation());
            try (ResultSet t = md.getTables(null, "PUBLIC", "%", new String[]{"TABLE"})) {
                while (t.next()) {
                    String tbl = t.getString("TABLE_NAME");
                    StringBuilder cols = new StringBuilder();
                    try (ResultSet c = md.getColumns(null, "PUBLIC", tbl, "%")) { while (c.next()) cols.append(c.getString("COLUMN_NAME")).append(' ').append(c.getString("TYPE_NAME")).append(", "); }
                    StringBuilder idx = new StringBuilder();
                    try (ResultSet ix = md.getIndexInfo(null, "PUBLIC", tbl, false, false)) { while (ix.next()) idx.append(ix.getString("INDEX_NAME")).append('(').append(ix.getString("COLUMN_NAME")).append(") "); }
                    System.out.println("  table " + tbl + ": " + cols.toString().replaceAll(", $", ""));
                    System.out.println("        indexes: " + idx);
                }
            }

            // ---------- B4.3 evidence at 100x scale ----------
            System.out.println();
            System.out.println("B4.3 scale test: 800,000 passes (100 x 8,000)");
            reset(con);
            Path big = Path.of("data/passes_800000.csv");
            writeFile(big, 800_000, false);
            failures.clear();
            long m0 = System.nanoTime(); int n = migrate(con, big, failures); long m1 = System.nanoTime();
            System.out.printf("  migrate: %d rows in %.1f s (file %.1f MB)%n", n, (m1 - m0) / 1e9, Files.size(big) / 1e6);
            BusPassFileStore fs = new BusPassFileStore(big);
            long f0 = System.nanoTime(); fs.find(100000 + 799_999); long f1 = System.nanoTime();
            List<?> routeFile = fs.listByRoute(17); long f2 = System.nanoTime();
            long d0 = 0, d1 = 0, d2 = 0; int routeDb = 0;
            try (PreparedStatement byId = con.prepareStatement("SELECT * FROM bus_pass_all WHERE pass_id = ?");
                 PreparedStatement byRoute = con.prepareStatement("SELECT * FROM bus_pass_all WHERE route_no = ?")) {
                for (int w = 0; w < 50; w++) { byId.setInt(1, 100000 + w); try (ResultSet rs = byId.executeQuery()) { rs.next(); } }
                d0 = System.nanoTime();
                byId.setInt(1, 100000 + 799_999); try (ResultSet rs = byId.executeQuery()) { rs.next(); }
                d1 = System.nanoTime();
                byRoute.setInt(1, 17); try (ResultSet rs = byRoute.executeQuery()) { while (rs.next()) routeDb++; }
                d2 = System.nanoTime();
            }
            System.out.printf("  find by pass ID : text file scan %.1f ms | database (primary key) %.3f ms%n", (f1 - f0) / 1e6, (d1 - d0) / 1e6);
            System.out.printf("  list route 17   : text file scan %.1f ms (%d passes) | database (index) %.1f ms (%d passes)%n", (f2 - f1) / 1e6, routeFile.size(), (d2 - d1) / 1e6, routeDb);

            // concurrent counters: 12 campuses x 1 counter thread, each issuing 500 passes
            AtomicInteger next = new AtomicInteger(2_000_000), errors = new AtomicInteger();
            ExecutorService pool = Executors.newFixedThreadPool(12);
            long c0 = System.nanoTime();
            for (int campus = 1; campus <= 12; campus++) {
                final int cmp = campus;
                pool.submit(() -> {
                    try (Connection c = DriverManager.getConnection(URL, "sa", "");
                         PreparedStatement ps = c.prepareStatement("INSERT INTO bus_pass_all(pass_id, reg_no, name, route_no, stop, valid_until, amount, campus) VALUES (?,?,?,?,?,?,?,?)")) {
                        for (int i = 0; i < 500; i++) {
                            int id = next.getAndIncrement();
                            ps.setInt(1, id); ps.setString(2, "19260" + String.format("%04d", i)); ps.setString(3, "Counter " + cmp); ps.setInt(4, 1 + i % 40);
                            ps.setString(5, "Stop-1"); ps.setDate(6, Date.valueOf("2027-05-31")); ps.setBigDecimal(7, new BigDecimal("4500.00")); ps.setInt(8, cmp);
                            ps.executeUpdate();                 // auto-commit: each pass is durable on its own
                        }
                    } catch (SQLException e) { errors.incrementAndGet(); }
                });
            }
            pool.shutdown(); pool.awaitTermination(2, TimeUnit.MINUTES);
            long c1 = System.nanoTime();
            try (Statement s = con.createStatement(); ResultSet rs = s.executeQuery("SELECT COUNT(*), COUNT(DISTINCT campus) FROM bus_pass_all WHERE pass_id >= 2000000")) {
                rs.next();
                System.out.printf("  12 concurrent counters x 500 passes: %d rows from %d campuses in %.0f ms, errors=%d (each counter has its own connection; the DB serialises writes)%n",
                        rs.getInt(1), rs.getInt(2), (c1 - c0) / 1e6, errors.get());
            }
        }
    }
}
