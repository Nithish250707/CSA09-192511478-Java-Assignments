import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;

public class DaoDemo {
    public static void main(String[] args) throws Exception {
        String url = "jdbc:h2:mem:college;DB_CLOSE_DELAY=-1";
        try (Connection c = DriverManager.getConnection(url); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE student(reg_no CHAR(9) PRIMARY KEY, name VARCHAR(60) NOT NULL, dept VARCHAR(10), year_of_study INT, cgpa DECIMAL(4,2))");
        }
        Dao<Student, String> dao = new StudentDao(new JdbcTemplate(url));
        dao.insert(new Student("192511478", "Nithish G", "CSE", 2, 8.70));
        dao.insert(new Student("192511001", "Arun K", "ECE", 2, 7.95));
        System.out.println("findAll           -> " + dao.findAll());
        System.out.println("findById(1925..78) -> " + dao.findById("192511478"));
        System.out.println("update cgpa 8.9   -> " + dao.update(new Student("192511478", "Nithish G", "CSE", 2, 8.90)) + ", now " + dao.findById("192511478").orElseThrow());
        System.out.println("delete 192511001  -> " + dao.delete("192511001") + ", findAll -> " + dao.findAll());
        System.out.println("findById(missing) -> " + dao.findById("000000000"));
        try { dao.insert(new Student("192511478", "Dup", "CSE", 1, 5)); }
        catch (DaoException e) { System.out.println("duplicate insert -> DaoException: " + e.getMessage() + " | cause: " + e.getCause().getClass().getSimpleName()); }

        // Cost per operation: generic DAO vs hand-written JDBC inline
        int n = 20_000; long sink = 0;
        for (int rep = 0; rep < 3; rep++) {
            long t0 = System.nanoTime();
            for (int i = 0; i < n; i++) sink += dao.findById("192511478").isPresent() ? 1 : 0;
            long t1 = System.nanoTime();
            for (int i = 0; i < n; i++) {
                try (Connection c = DriverManager.getConnection(url);
                     java.sql.PreparedStatement ps = c.prepareStatement("SELECT reg_no, name, dept, year_of_study, cgpa FROM student WHERE reg_no = ?")) {
                    ps.setString(1, "192511478");
                    try (java.sql.ResultSet rs = ps.executeQuery()) { if (rs.next()) sink++; }
                }
            }
            long t2 = System.nanoTime();
            if (rep > 0) System.out.printf("round %d: findById via generic DAO %.1f us | same SQL inline %.1f us%n", rep, (t1 - t0) / 1e3 / n, (t2 - t1) / 1e3 / n);
        }
        if (sink < 0) System.out.println();
    }
}
