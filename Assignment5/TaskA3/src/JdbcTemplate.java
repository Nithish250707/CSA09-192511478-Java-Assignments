import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** The steps that were copied into StudentDB, CourseDB and MarksDB - written ONCE. */
public final class JdbcTemplate {
    @FunctionalInterface public interface Binder { void bind(PreparedStatement ps) throws SQLException; }
    @FunctionalInterface public interface RowMapper<T> { T map(ResultSet rs) throws SQLException; }

    private final String url;
    public JdbcTemplate(String url) { this.url = url; }

    public <T> List<T> query(String sql, Binder binder, RowMapper<T> mapper) throws DaoException {
        try (Connection c = DriverManager.getConnection(url);            // 1. open connection
             PreparedStatement ps = c.prepareStatement(sql)) {          // 2. prepare SQL
            binder.bind(ps);                                            // 3. bind parameters      (DIFFERS)
            try (ResultSet rs = ps.executeQuery()) {                    // 4. execute
                List<T> out = new ArrayList<>();
                while (rs.next()) out.add(mapper.map(rs));              // 5. map rows to objects  (DIFFERS)
                return out;
            }
        } catch (SQLException e) {                                      // 6. translate errors
            throw new DaoException("query failed: " + sql, e);
        }                                                               // 7. close (automatic)
    }

    public int update(String sql, Binder binder) throws DaoException {
        try (Connection c = DriverManager.getConnection(url); PreparedStatement ps = c.prepareStatement(sql)) {
            binder.bind(ps);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DaoException("update failed: " + sql, e);
        }
    }
}
