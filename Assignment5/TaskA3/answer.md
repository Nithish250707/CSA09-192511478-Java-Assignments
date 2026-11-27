# Task A3 – Discover the Data-Access Design Pattern (K4)

## A3.1 – The common pattern

Each of `StudentDB`, `CourseDB` and `MarksDB` performs the same seven steps:

| Step | Repeated identically | Differs per class |
|---|---|---|
| 1. Open a connection (`DriverManager.getConnection(url, user, pwd)`) | ✔ | – |
| 2. Build the SQL string | the *shape* (SELECT … FROM … WHERE key = ?) | **table name, column list, WHERE column** |
| 3. Create a `(Prepared)Statement` and bind parameters | the call sequence | **which values, of which types, in which positions** |
| 4. Execute (`executeQuery` / `executeUpdate`) | ✔ | – |
| 5. Loop over the `ResultSet` and build objects | the `while (rs.next())` loop | **how one row becomes a `Student` / `Course` / `Marks`** (the row mapping) |
| 6. Handle `SQLException` | ✔ (usually copied, often inconsistently) | – |
| 7. Close ResultSet, Statement and Connection | ✔ | – |

Steps 1, 4, 6 and 7 are pure **boilerplate**, identical in all three classes. Only the **SQL text**, the **parameter binding** and the **row mapping** are specific to a table. This is the *Template Method* idea: write the fixed algorithm once, and pass in the three variable parts. Combined with a generic interface, it gives the **DAO (Data Access Object) pattern**.

## A3.2 – A generic data-access interface

```java
public interface Dao<T, K> {                         // T = entity, K = primary-key type
    void insert(T entity) throws DaoException;
    Optional<T> findById(K id) throws DaoException;  // Optional: "not found" is not an error
    List<T> findAll() throws DaoException;
    boolean update(T entity) throws DaoException;    // true if a row was changed
    boolean delete(K id) throws DaoException;
}
```

The repeated steps 1, 4, 6 and 7 go into one helper, `JdbcTemplate`. It takes the variable parts as lambdas (`Binder` for step 3, `RowMapper<T>` for step 5) and uses try-with-resources and a `PreparedStatement`:

```java
public <T> List<T> query(String sql, Binder binder, RowMapper<T> mapper) throws DaoException {
    try (Connection c = DriverManager.getConnection(url); PreparedStatement ps = c.prepareStatement(sql)) {
        binder.bind(ps);
        try (ResultSet rs = ps.executeQuery()) {
            List<T> out = new ArrayList<>();
            while (rs.next()) out.add(mapper.map(rs));
            return out;
        }
    } catch (SQLException e) { throw new DaoException("query failed: " + sql, e); }
}
```

**How `StudentDao` implements the interface.** It contains only the parts that differ:

```java
public class StudentDao implements Dao<Student, String> {
    private static final String COLS = "reg_no, name, dept, year_of_study, cgpa";
    private static final RowMapper<Student> MAPPER = rs -> new Student(rs.getString("reg_no"),
            rs.getString("name"), rs.getString("dept"), rs.getInt("year_of_study"), rs.getDouble("cgpa"));
    public Optional<Student> findById(String regNo) throws DaoException {
        return jdbc.query("SELECT " + COLS + " FROM student WHERE reg_no = ?",
                          ps -> ps.setString(1, regNo), MAPPER).stream().findFirst();
    }
    // insert / findAll / update / delete: same style, one line of SQL + binding each
}
```

`CourseDao implements Dao<Course, String>` and `MarksDao implements Dao<Marks, MarksKey>` follow the same pattern, each about 30 lines instead of a full copy of the JDBC code.

**Demonstration** (`DaoDemo`, real output, against H2): insert ×2, `findAll`, `findById`, update (cgpa 8.7 → 8.9), delete, `findById` of a missing key returning `Optional.empty`, and a duplicate insert surfacing as `DaoException` with cause `JdbcSQLIntegrityConstraintViolationException`. Only the DAO layer ever sees `SQLException`.

## A3.3 – Mapping the Student object to the STUDENT table

```sql
CREATE TABLE student (
  reg_no        CHAR(9)      PRIMARY KEY,   -- ← Student.regNo  (String)  : primary key K
  name          VARCHAR(60)  NOT NULL,      -- ← Student.name   (String)
  dept          VARCHAR(10),                -- ← Student.dept   (String)
  year_of_study INT,                        -- ← Student.year   (int)     : name differs (YEAR is a reserved word)
  cgpa          DECIMAL(4,2)                -- ← Student.cgpa   (double)  : DECIMAL keeps 2 exact places in the DB
);
```

| Field (Java) | Type | Column (SQL) | Type | Read with / write with |
|---|---|---|---|---|
| `regNo` | `String` | `reg_no` **PK** | `CHAR(9)` | `rs.getString` / `ps.setString` |
| `name` | `String` | `name` | `VARCHAR(60) NOT NULL` | `getString` / `setString` |
| `dept` | `String` | `dept` | `VARCHAR(10)` | `getString` / `setString` |
| `year` | `int` | `year_of_study` | `INT` | `getInt` / `setInt` |
| `cgpa` | `double` | `cgpa` | `DECIMAL(4,2)` | `getDouble` / `setDouble` (or `BigDecimal` for exact values) |

The primary key `reg_no` is the `K` of `Dao<Student, String>`. It is used in `findById`, in `delete`, and in the `WHERE` of `update`. The mapping is written in **one** place (`COLS` + `MAPPER`).

## Alternative Concept and Complexity Analysis – SQL written directly inside service/GUI classes

```java
// inside RegistrationService, AttendanceScreen, ReportGenerator, ... (each one):
try (Connection c = DriverManager.getConnection(URL, USER, PWD);
     PreparedStatement ps = c.prepareStatement("SELECT reg_no, name, dept, year_of_study, cgpa FROM student WHERE reg_no = ?")) {
    ps.setString(1, regNo);
    try (ResultSet rs = ps.executeQuery()) { if (rs.next()) { ...build Student by hand... } }
} catch (SQLException e) { ...each caller handles it differently... }
```

**Places that must change when a column is renamed** (e.g. `cgpa` → `cumulative_gpa`):

| Design | Places to edit | Risk |
|---|---|---|
| Generic DAO | **1–2 lines**, in one class (`COLS` and `MAPPER` in `StudentDao`) | the compiler and one test of `StudentDao` cover it |
| SQL inline in services/GUI | **one per query that mentions the column**, spread over every class (s classes × q queries, O(s·q)) | a missed query fails only at **runtime**, with `SQLException: Column "CGPA" not found`, perhaps in a rarely used screen |

**Time and space per database operation** (measured, `findById` × 20,000, H2 in-memory):

| Round | Generic DAO | Same SQL inline |
|---|---|---|
| 1 | 8.5 µs | 7.0 µs |
| 2 | 8.0 µs | 6.2 µs |

Both designs execute the **same SQL with the same number of round trips**, so the cost per operation is the same O(1) database work plus O(r) for r result rows. The DAO adds one or two lambda calls and a small `ArrayList` per query: about **1–2 µs** of overhead and O(r) objects, which disappear next to a real network round trip (≈ 0.2–1 ms to MySQL). Space is O(r) for the mapped objects in both. The DAO costs a constant, negligible amount at run time and turns a scattered O(s·q) maintenance problem into an O(1) one.
