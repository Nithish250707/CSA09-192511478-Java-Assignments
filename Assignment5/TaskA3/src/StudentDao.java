import java.util.List;
import java.util.Optional;

/** Only what is specific to the STUDENT table lives here: SQL text, parameter binding and row mapping. */
public class StudentDao implements Dao<Student, String> {
    // object field  ->  table column (the mapping is written in exactly one place)
    private static final String TABLE = "student";
    private static final String COLS = "reg_no, name, dept, year_of_study, cgpa";
    private static final JdbcTemplate.RowMapper<Student> MAPPER = rs ->
            new Student(rs.getString("reg_no"), rs.getString("name"), rs.getString("dept"), rs.getInt("year_of_study"), rs.getDouble("cgpa"));

    private final JdbcTemplate jdbc;
    public StudentDao(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override public void insert(Student s) throws DaoException {
        jdbc.update("INSERT INTO " + TABLE + " (" + COLS + ") VALUES (?, ?, ?, ?, ?)", ps -> {
            ps.setString(1, s.regNo()); ps.setString(2, s.name()); ps.setString(3, s.dept()); ps.setInt(4, s.year()); ps.setDouble(5, s.cgpa());
        });
    }
    @Override public Optional<Student> findById(String regNo) throws DaoException {
        return jdbc.query("SELECT " + COLS + " FROM " + TABLE + " WHERE reg_no = ?", ps -> ps.setString(1, regNo), MAPPER).stream().findFirst();
    }
    @Override public List<Student> findAll() throws DaoException {
        return jdbc.query("SELECT " + COLS + " FROM " + TABLE + " ORDER BY reg_no", ps -> { }, MAPPER);
    }
    @Override public boolean update(Student s) throws DaoException {
        return jdbc.update("UPDATE " + TABLE + " SET name = ?, dept = ?, year_of_study = ?, cgpa = ? WHERE reg_no = ?", ps -> {
            ps.setString(1, s.name()); ps.setString(2, s.dept()); ps.setInt(3, s.year()); ps.setDouble(4, s.cgpa()); ps.setString(5, s.regNo());
        }) == 1;
    }
    @Override public boolean delete(String regNo) throws DaoException {
        return jdbc.update("DELETE FROM " + TABLE + " WHERE reg_no = ?", ps -> ps.setString(1, regNo)) == 1;
    }
}
