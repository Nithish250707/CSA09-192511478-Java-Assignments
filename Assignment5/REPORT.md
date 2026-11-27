# CSA09 – Programming in Java – Assignment 5 Report

## Cover Page

| | |
|---|---|
| **GitHub Repository Link** | https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment5 |
| Name | Nithish G |
| Register Number | 192511478 |
| Programme | B.E. Computer Science and Engineering, SIMATS Engineering, Chennai |
| Course | Programming in Java (CSA0921; printed as CSA09 in the assignment) |
| Assignment | 5 – CO5: Data Persistence Engineering – Files and Databases |

---

## Contents

- [Task A1 – Design a File Format: Transport Office Bus-Pass Records (K4)](#task-a1--design-a-file-format-transport-office-bus-pass-records-k4)
- [Task A2 – Don't Read What You Don't Need (K4)](#task-a2--dont-read-what-you-dont-need-k4)
- [Task A3 – Discover the Data-Access Design Pattern (K4)](#task-a3--discover-the-data-access-design-pattern-k4)
- [Task A4 – What Should Be Serialized? (K4)](#task-a4--what-should-be-serialized-k4)
- [Task A5 – Design for Correctness and Safety (K4)](#task-a5--design-for-correctness-and-safety-k4)
- [Task B1 – Implement and Instrument the File Store (K4)](#task-b1--implement-and-instrument-the-file-store-k4)
- [Task B2 – Engineer an Adversarial Input (K4)](#task-b2--engineer-an-adversarial-input-k4)
- [Task B3 – Statement vs PreparedStatement vs Batch (K4)](#task-b3--statement-vs-preparedstatement-vs-batch-k4)
- [Task B4 – Final Engineering Decision (K5)](#task-b4--final-engineering-decision-k5)

All program outputs quoted below are copied from the `output.txt` file in each task folder, produced by actually running the code (see README for commands).

---

<!-- folder: TaskA1 -->
## Task A1 – Design a File Format: Transport Office Bus-Pass Records (K4)

> Part A is design work, so all algorithms are given as pseudocode, as the assignment requires. `FixedLengthDemo.java` is only a *supporting measurement* for the alternative-concept analysis (file sizes and look-up times). It is not a substitute for the pseudocode.

### A1.1 – Represent the record

Fields of a pass: pass ID, student register number, name, route number, boarding stop, validity date, amount paid. There are about 8,000 passes per year.

### (a) Delimited text file (`passes.csv`, UTF-8, one pass per line)

| # | Field | Format | Example |
|---|---|---|---|
| 1 | pass ID | integer, 6 digits | `104217` |
| 2 | register no. | 9 digits (kept as text, so leading zeros survive) | `192511478` |
| 3 | name | text, quoted if needed | `"Kumar, R. ""Ravi"""` |
| 4 | route no. | integer 1–99 | `12` |
| 5 | boarding stop | text, quoted if needed | `Poonamallee` |
| 6 | validity date | ISO `yyyy-MM-dd` | `2027-05-31` |
| 7 | amount paid | decimal rupees with 2 places | `4500.00` |

* **Delimiter:** comma `,`; record terminator: newline.
* The first line is a header (`pass_id,reg_no,name,route,stop,valid_until,amount`), which documents the format and allows it to be versioned.
* **A name containing the delimiter** follows RFC 4180 quoting. If a field contains `,`, `"` or a newline, wrap it in double quotes and double any inner quote: `Kumar, R. "Ravi"` is stored as `"Kumar, R. ""Ravi"""`. The reader therefore splits with a small state machine (inside/outside quotes), *not* with `String.split(",")`.
* An alternative is a delimiter that cannot appear in names (TAB or `|`), with that character rejected on input. It is simpler to parse but more fragile if the rule is ever relaxed.

### (b) Binary file written with `DataOutputStream` (`passes.dat`)

| # | Field | Written with | Size (bytes) |
|---|---|---|---|
| 1 | pass ID | `writeInt` | 4 |
| 2 | register no. | `writeUTF` | 2 (length) + 9 |
| 3 | name | `writeUTF` | 2 + length in modified UTF-8 (≤ 65,535) |
| 4 | route no. | `writeShort` | 2 |
| 5 | boarding stop | `writeUTF` | 2 + length |
| 6 | validity date | `writeLong(epochDay)` | 8 |
| 7 | amount paid | `writeLong(paise)` – integer paise, so no floating-point error | 8 |

* The fields are written in this fixed order and must be read back in the same order with the matching `readXxx`.
* **Delimiters are not needed:** `writeUTF` stores a 2-byte length before the bytes, so a comma or quote in a name is just another byte.
* A file header (magic number `0x42505331` "BPS1" + format version `short`) is written once at the start, so a wrong or old file is detected immediately.
* Typical record ≈ 4 + 11 + 2 + n + 2 + 2 + s + 8 + 8 bytes.
* **Measured** for 8,000 passes: text **479,043 B**; DataOutputStream **448,203 B**.

### A1.2 – Operations for the text-file design

**Stream choices:**

| Operation | Classes | Why |
|---|---|---|
| Add a pass | `FileWriter(file, append = true)` wrapped in `BufferedWriter` (character stream, UTF-8) | Text is characters, so a character stream handles the encoding. Append mode adds to the end without rewriting the file. Buffering turns the ~7 field writes into one OS call. `newLine()` writes the platform line separator |
| Find by pass ID | `FileReader` wrapped in `BufferedReader` | `readLine()` gives one record per call. The buffer (8 KB) makes reading roughly 1 OS call per 8 KB instead of one per character |
| List passes on a route | `FileReader` + `BufferedReader` | same: a sequential scan of lines |
| (not used) `FileInputStream`/`FileOutputStream` | byte streams | right for the *binary* design. For text they would need manual encoding/decoding of characters |

```
ALGORITHM AddPass
INPUT : file F, pass p
OUTPUT: p appended to F
BEGIN
1.  VALIDATE p (id unique-looking 6 digits, regNo 9 digits, route 1..99, date valid, amount ≥ 0)
2.  IF NOT EXISTS F THEN create F and write the header line END IF
3.  line ← JOIN with "," of [p.id, p.regNo, QUOTE(p.name), p.route, QUOTE(p.stop), ISO(p.validUntil), FORMAT(p.amount, 2)]
4.  OPEN w ← BufferedWriter(FileWriter(F, append = TRUE))         // try-with-resources
5.  w.WRITE(line); w.NEWLINE()
6.  CLOSE w                                                       // flushes the buffer to the OS
END

ALGORITHM QUOTE(s)
1.  IF s CONTAINS "," OR "\"" OR newline THEN RETURN "\"" + REPLACE(s, "\"", "\"\"") + "\"" END IF
2.  RETURN s

ALGORITHM FindPassById
INPUT : file F, id
OUTPUT: the pass, or NOT FOUND
BEGIN
1.  IF NOT EXISTS F THEN RETURN NOT FOUND END IF
2.  OPEN r ← BufferedReader(FileReader(F))
3.  SKIP header line
4.  WHILE (line ← r.READLINE()) ≠ NULL DO
5.      fields ← PARSE_CSV(line)
6.      IF fields = DAMAGED (count ≠ 7 or a number/date does not parse) THEN LOG and CONTINUE END IF
7.      IF fields[0] = id THEN CLOSE r; RETURN TO_PASS(fields) END IF        // stop at the first match
8.  END WHILE
9.  CLOSE r
10. RETURN NOT FOUND
END

ALGORITHM ListPassesOnRoute
INPUT : file F, route
OUTPUT: list L of passes on that route
BEGIN
1.  L ← empty list
2.  OPEN r ← BufferedReader(FileReader(F)); SKIP header
3.  WHILE (line ← r.READLINE()) ≠ NULL DO
4.      fields ← PARSE_CSV(line)
5.      IF fields = DAMAGED THEN LOG and CONTINUE END IF
6.      IF fields[3] = route THEN APPEND TO_PASS(fields) TO L END IF          // must read to the end
7.  END WHILE
8.  CLOSE r; RETURN L
END
```

### A1.3 – Designing for damaged data

| Problem | Detection | Handling |
|---|---|---|
| **Damaged line** (wrong field count, non-numeric route/amount, bad date, unbalanced quote) | `PARSE_CSV` returns DAMAGED when the field count is not 7 or any conversion fails (a caught `NumberFormatException` or `DateTimeParseException`) | **skip** the line, **log** its line number and content to `passes.errors.log`, and continue. One bad line must never hide the other 7,999 passes. The count of skipped lines is reported to the operator |
| **Missing file** | `Files.exists(F)` is false, or `FileNotFoundException`/`NoSuchFileException` | *find/list*: return "not found" or an empty list and warn that no pass file exists yet. *add*: create the file with the header. Never treat a missing file as "no passes" silently in a report: show the warning |
| **Incomplete write after a power failure** | the last line has no terminating newline, or fails to parse (truncated mid-record); in the binary file, `EOFException` in the middle of a record | (1) Every record ends with `\n`, so a reader treats a final line *without* `\n` as incomplete and ignores and logs it. (2) For safety, *add* writes the whole line in one buffered write and closes (flushes) immediately; it can also call `FileChannel.force(true)` for a durable sync. (3) For rewrites (e.g. deleting a pass), write `passes.csv.tmp`, then atomically `Files.move(tmp, passes.csv, ATOMIC_MOVE)`, so the old file is never half-overwritten. (4) An optional per-line checksum field (CRC32 of the other fields) detects silent corruption |

### Alternative Concept and Complexity Analysis – fixed-length records in a `RandomAccessFile`

**Fixed layout used in the experiment** (81 bytes per record):

| passId `int` 4 | regNo 9 | name 30 (UTF-8, zero-padded) | route `short` 2 | stop 20 (padded) | validity `long` 8 | paise `long` 8 |
|---|---|---|---|---|---|---|

```
ALGORITHM FindByIdFixed(id)
1.  i ← id − FIRST_ID                     // pass IDs issued consecutively → record number
2.  IF i < 0 OR i ≥ length(F) / REC THEN RETURN NOT FOUND END IF
3.  F.SEEK(i × REC)                        // one OS seek, no scanning
4.  READ REC bytes; decode fields; IF passId ≠ id THEN RETURN NOT FOUND (deleted slot) END IF
5.  RETURN pass

ALGORITHM AddFixed(p)
1.  F.SEEK(length(F)); WRITE p padded to REC bytes   // or overwrite slot (p.id − FIRST_ID)
```

If IDs are not consecutive, a small index file (id → record number), or a hash of the id into a slot, gives the same O(1) access.

**Measured** (`FixedLengthDemo`, 8,000 passes, third run):

| Find pass ID | Text scan | Binary (`DataInputStream`) scan | RAF seek |
|---|---|---|---|
| 100000 (first) | 36.5 µs | 20.2 µs | 17.7 µs |
| 104000 (middle) | 696.9 µs | 1,231.0 µs | 19.8 µs |
| 107999 (last) | 1,255.8 µs | 1,753.9 µs | 29.0 µs |

| | Delimited text | Fixed-length RAF |
|---|---|---|
| Find by ID | **O(n)**: grows with the record's position (37 µs → 1.26 ms) | **O(1)**: one seek (~18–29 µs, mostly file open) |
| List by route | O(n) scan | O(n) scan (no gain without an index) |
| Add | O(1) append | O(1) append / slot write |
| Update one pass | O(n): rewrite the file | **O(1)**: overwrite the record in place |
| Space | ≈ actual data (479 KB) | n × 81 B = **648 KB**; measured **26.1 % of the file is padding**. Names longer than 30 bytes are **truncated** |
| Human-readable / editable | yes | no |

Fixed-length records give O(1) lookup and in-place update, at the cost of padding (26 % here) and hard field-length limits. For 8,000 passes a 1 ms text scan is acceptable, so the text file is the simpler choice now. A RAF or a database becomes worthwhile as the volume grows (see B4).

*Source code and raw output: [`TaskA1/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment5/TaskA1)*

---

<!-- folder: TaskA2 -->
## Task A2 – Don't Read What You Don't Need (K4)

### A2.1 – Predict the cost

The program counts lines in a 50 MB attendance log with `FileInputStream.read()`, one byte at a time.

* **Number of read calls:** `read()` returns exactly one byte, so the loop calls it once per byte, plus one final call that returns −1. For 50 MB = 50 × 1,048,576 = **52,428,800 bytes**, that is **52,428,801 calls**.
* **Why it is slow:** `FileInputStream` has **no buffer**. Every `read()` is a native method that makes a **system call** (`read(fd, &b, 1)`). Each system call switches from user mode to kernel mode and back, checks the file descriptor, copies one byte from the OS page cache and returns. That overhead costs tens of nanoseconds or more per call, *regardless* of the 1 byte of useful work. The work is dominated by the 52 million transitions, not by the data, so time grows linearly: about **(file size in bytes) × (cost of one system call)**.
* **Prediction:** around 15–20 seconds for 50 MB, i.e. about 0.3 s per MB.

The supporting measurement on a 5.2 MB log (`ReadCallCounter.java`) confirms the count exactly: **5,242,917 calls** for 5,242,916 bytes (+1 for EOF), taking **1,694 ms** (≈ 0.32 µs per byte), which extrapolates to ≈ 17 s for 50 MB. B1.3 measures 1, 10 and 50 MB directly.

### A2.2 – Redesign using buffering

```
ALGORITHM CountLinesBuffered
INPUT : file F
OUTPUT: number of lines
BEGIN
1.  OPEN in ← FileInputStream(F)                    // try-with-resources
2.  buf ← new byte[64 × 1024]
3.  lines ← 0
4.  WHILE (n ← in.READ(buf, 0, 65536)) ≠ −1 DO      // ONE system call fills up to 64 KB
5.      FOR i ← 0 TO n − 1 DO
6.          IF buf[i] = '\n' THEN lines ← lines + 1 END IF
7.      END FOR
8.  END WHILE
9.  IF file is non-empty AND its last byte ≠ '\n' THEN lines ← lines + 1 END IF   // last line without newline
10. CLOSE in
11. RETURN lines
END
```

The equivalent with the library is to wrap the stream: `new BufferedInputStream(new FileInputStream(F))` (8 KB default buffer) and keep calling `read()`. Those calls are now served from the in-memory array, and only when it is empty does `BufferedInputStream` call the OS again to refill 8 KB.

**How buffering changes the number of OS calls:** from one per byte (N) to **one per buffer**, ⌈N / B⌉. Measured on 5.2 MB:

| Strategy | Calls reaching the file stream (OS) | Time |
|---|---|---|
| `FileInputStream.read()` per byte | 5,242,917 | 1,694 ms |
| `BufferedInputStream` (8 KB) | **642** (= 5,242,916 / 8,192 + EOF) | 27 ms |
| own `byte[64 KB]` | **82** | 6 ms |

That is a reduction of 8,000–64,000× in system calls, and 60–280× in time. Every byte is still examined once, so the *computation* stays O(N), but the expensive kernel transitions drop from O(N) to O(N / B).

### A2.3 – When buffering gives little or no benefit

* **The program already reads large blocks.** If the code calls `read(byte[] buf)` with a 64 KB array (as above) or uses `Files.readAllBytes`, wrapping it in a `BufferedInputStream` adds a *second* copy (OS → buffer → your array) with no saving. `BufferedInputStream` even bypasses its own buffer for reads larger than it.
* **Very small files**, smaller than one buffer, need only one OS call either way.
* **Random access with long seeks** (fetching one 81-byte record from a large `RandomAccessFile`, as in Task A1) wastes the rest of every 8 KB fill.
* **Interactive or streaming input** that must be processed as soon as each byte arrives (a serial device, `System.in` from a human): the bottleneck is the source's speed, not the number of calls.

### Alternative Concept and Complexity Analysis – `Files.readAllLines()`

```java
long lines = Files.readAllLines(path).size();   // whole file decoded into a List<String>
```

| | Buffered stream (8–64 KB) | `Files.readAllLines` |
|---|---|---|
| Time | O(N): each byte read once, ⌈N/B⌉ system calls | O(N): reads in large blocks, **plus** charset decoding into `String`s and building a `List` |
| Memory | **O(B)**: 8–64 KB, constant for any file size | **O(N)**: all lines kept at once. Measured: **12.3 MB allocated for a 5.2 MB file** (UTF-16/Latin-1 `String` objects, a header per line, and list growth), so a 50 MB log needs ≈ 120 MB of heap |
| Measured (5.2 MB) | 6–27 ms | 21 ms |
| Failure mode | none | `OutOfMemoryError` if the file is larger than the heap; `MalformedInputException` on bad UTF-8 |

* **Use a buffered stream (or `Files.lines()` / `BufferedReader.readLine`)** for large or unbounded files, logs, and anything that only needs one pass, such as counting, filtering or summing. Memory stays constant.
* **Use `readAllLines`** for small files (configuration, a few thousand records) that need **random access to lines or several passes**, where the code is simpler and O(N) memory is affordable.

*Source code and raw output: [`TaskA2/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment5/TaskA2)*

---

<!-- folder: TaskA3 -->
## Task A3 – Discover the Data-Access Design Pattern (K4)

### A3.1 – The common pattern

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

### A3.2 – A generic data-access interface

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

### A3.3 – Mapping the Student object to the STUDENT table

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

### Alternative Concept and Complexity Analysis – SQL written directly inside service/GUI classes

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

*Source code and raw output: [`TaskA3/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment5/TaskA3)*

---

<!-- folder: TaskA4 -->
## Task A4 – What Should Be Serialized? (K4)

> Design answer plus a supporting experiment (`v0`, `v1`, `v2`, `v2b` versions of `Hostel.java`, driven by `HostelIO.java`).

### A4.1 – Decide what to persist

The model is `Hostel` → `List<Room>` → each `Room` → `List<Resident>`. A `Resident` has `name`, `regNo`, `password` and a live `java.sql.Connection`.

| Field | Persist? | Reason |
|---|---|---|
| `Hostel.name`, `Hostel.rooms` | yes | the state the program must restore |
| `Room.number`, `Room.residents` | yes | |
| `Resident.name`, `Resident.regNo` | yes | identity and data of the resident |
| `Resident.password` | **`transient`** | a secret. Writing it to a `.ser` file stores it in a readable binary form that anyone with the file can extract. Passwords belong in the authentication system as salted hashes, never in a data dump |
| `Resident.db` (`Connection`) | **`transient`** | a *live resource* (socket, session, transaction state) that is meaningless after a restart, and `JdbcConnection` does not implement `Serializable` at all. It must be re-opened after loading |
| `Resident.room` (back-reference) | yes (or `transient` and rebuilt) | serialization handles cycles, see below |

**Evidence:** version `v0`, with `Connection` *not* transient, fails at once:

```
NotSerializableException: org.h2.jdbc.JdbcConnection
```

Version `v1` (both fields transient) writes 484 bytes and reads back as `Resident10/192511000 pwd=null db=null`. After loading, transient fields have their **default values** (`null`), so the program must reconnect, e.g. in a custom `readObject()` or a post-load `init()`.

**What happens to the object graph.** `writeObject(hostel)` serializes the *whole graph reachable* from the Hostel:

* the Hostel, its `ArrayList`, each Room, each Room's list, and each Resident;
* recursively, every non-transient, non-static field;
* each object's class description (name, `serialVersionUID`, field names and types), written once per class.

Every object is written **once**. A second reference to an object already written is stored as a *handle* (back-reference). Shared objects and cycles (`Room → Resident → Room`) are therefore preserved. Real output: `back-reference restored to the SAME Room object: true`.

Every class in the graph must be `Serializable`, otherwise `NotSerializableException` is thrown. Static fields are not written.

### A4.2 – Plan for change: adding `phone` to `Resident`

**What happens when an old file is read** depends entirely on `serialVersionUID`:

| Case | Experiment | Result |
|---|---|---|
| `serialVersionUID` **declared and unchanged** (`1L`), `phone` added (`v2`) | read the v1 file with the v2 class | **works**: `read OK … phone=null`. Serialization treats adding a field as a *compatible change*: fields present in the class but not in the stream get their default (`null`/0/false), and fields in the stream but no longer in the class are ignored |
| `serialVersionUID` **changed** to `2L` (`v2b`) | read the v1 file | **fails**: `InvalidClassException: Hostel$Resident; local class incompatible: stream classdesc serialVersionUID = 1, local class serialVersionUID = 2` |
| **No** `serialVersionUID` declared | `ObjectStreamClass.lookup(...)` on copies of the class without the declaration | the JVM *computes* one from the class structure: **−2939678687032759466** without `phone`, but **444247226457991632** with `phone`. Adding one field changes it, so an old file throws `InvalidClassException` even though the change was compatible. Different compilers can also compute different values |

**Plan:**

1. Always declare `private static final long serialVersionUID = 1L;` in every serializable class.
2. Keep the same value for compatible changes (adding fields, adding methods).
3. Initialise new fields after loading where `null` is not acceptable (a custom `readObject` that sets `phone = "unknown"`).
4. Change the value deliberately only for incompatible changes (a field's type changed, a class moved in the hierarchy), together with a migration tool.

### Alternative Concept and Complexity Analysis – CSV or JSON text instead of Java serialization

```java
// CSV (one resident per line, rooms referenced by number)
w.write("name,regNo,room\n");
for (Resident r : residents) w.write(esc(r.name) + "," + r.regNo + "," + r.room.number + "\n");
// load: read lines, split, build Residents, re-link each to its Room by number (a Map<String, Room>)

// JSON (with a library such as Jackson/Gson, or written by hand)
{ "hostel": "Ganga Hostel", "rooms": [ { "number": "G-101", "residents": [ {"name": "...", "regNo": "...", "phone": "..."} ] } ] }
```

**Measured** (`HostelIO compare`, n residents, 2-run average after warm-up):

| n | Serialized size | Serialize write / read | CSV size | CSV write / read |
|---|---|---|---|---|
| 1,000 | 39,142 B | 1.0 / 1.2 ms | 26,906 B | 0.6 / 0.4 ms |
| 10,000 | 399,142 B | 4.4 / 6.1 ms | 278,906 B | 4.3 / 2.7 ms |
| 100,000 | 4,089,142 B | 30.2 / 27.4 ms | 2,888,906 B | 13.0 / 38.2 ms |

| | Java serialization | CSV / JSON text |
|---|---|---|
| File size | O(n). About **1.4× larger** here (class descriptors, type tags, handles, and `writeUTF` length prefixes per string) | O(n). Smallest for CSV; JSON adds field names to every record (~1.5–2× CSV) |
| Time to save/load n residents | O(n), with reflection per object; similar magnitude to CSV (both ~30 ms at 100k) | O(n): string formatting and parsing; CSV write 2× faster, read similar |
| Object graph and cycles | automatic (handles) | manual: references become IDs (room number) and must be re-linked on load (an O(n) map) |
| New field added | works *only* with a fixed `serialVersionUID`; the new field is `null` | CSV: a new column at the end; old files simply lack it (treat as empty), but the header must be checked. JSON: missing keys default naturally, which is the most tolerant |
| Readability and portability | opaque binary, Java-only; a version mismatch can make old files unreadable | human-readable, editable, usable from any language or Excel |
| Security | deserializing untrusted `.ser` files is a known remote-code-execution risk | parsing text has no code-execution risk |

**Conclusion:**

* Java serialization is convenient for a quick snapshot of a complex in-memory graph.
* For long-lived data that must survive class changes (residents stored for years), use a text format (CSV for flat tables, JSON for nested structures) or a database.
* Whichever format is used, the password and the `Connection` are never persisted.

*Source code and raw output: [`TaskA4/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment5/TaskA4)*

---

<!-- folder: TaskA5 -->
## Task A5 – Design for Correctness and Safety (K4)

### A5.1 – Transaction design: ₹500 from the hostel wallet to the canteen wallet

```
ALGORITHM TransferWallet
INPUT : connection con, fromId = hostel wallet, toId = canteen wallet, amount = 500.00
OUTPUT: both balances changed, or neither
BEGIN
1.  IF amount ≤ 0 THEN RAISE "invalid amount" END IF
2.  oldAuto ← con.getAutoCommit()
3.  con.setAutoCommit(FALSE)                                   // start ONE transaction
4.  TRY
5.      rows ← EXECUTE PreparedStatement
6.             "UPDATE wallet SET balance = balance − ? WHERE id = ? AND balance >= ?"
7.             WITH (amount, fromId, amount)
8.      IF rows ≠ 1 THEN RAISE "insufficient balance or wallet missing" END IF
9.      rows ← EXECUTE PreparedStatement
10.            "UPDATE wallet SET balance = balance + ? WHERE id = ?" WITH (amount, toId)
11.     IF rows ≠ 1 THEN RAISE "canteen wallet missing" END IF
12.     (optional) INSERT INTO wallet_log(from, to, amount, time)   // audit row in the same transaction
13.     con.commit()                                           // both updates become permanent together
14. CATCH any SQLException OR RuntimeException
15.     con.rollback()                                         // undo the debit if the credit did not happen
16.     RE-RAISE / report "transfer failed – no money moved"
17. FINALLY
18.     con.setAutoCommit(oldAuto)
19. END TRY
END
```

**Why money is never lost or created:**

* Both updates belong to one transaction, which is atomic: until `commit()`, other sessions do not see the debit (isolation), and on any failure `rollback()` restores the previous balances.
* If the *program* dies between steps 7 and 10 (crash, power cut, killed process), the transaction never commits, and the database discards it on recovery.
* The `balance >= ?` condition, together with a `CHECK (balance >= 0)` constraint, prevents overdrawing.
* Committing means durability: once `commit()` returns, the transfer survives a crash.

**Experiment** (`WalletTransaction.java`, H2 file database, a crash injected between the two updates):

| Design | Before | After the failure | Money conserved? |
|---|---|---|---|
| Two auto-commit statements | hostel 2000, canteen 100, total **2100** | hostel **1500**, canteen 100, total **1600** | ✘ ₹500 vanished |
| One transaction with commit/rollback | hostel 2000, canteen 100, total **2100** | hostel 2000, canteen 100, total **2100** | ✔ rolled back |

A normal transfer afterwards worked in both cases (canteen +500, hostel −500).

### A5.2 – Injection analysis

```java
String sql = "SELECT * FROM users WHERE id= '" + id + "' AND pwd= '" + pwd + "'";
```

**Crafted input.** The user's text is pasted *into the SQL code*, so quotes typed by the user end the string literal and the rest is parsed as SQL.

* Input `id = admin` and `pwd = ' OR '1'='1` produces:
  ```sql
  SELECT * FROM users WHERE id= 'admin' AND pwd= '' OR '1'='1'
  ```
  `AND` binds tighter than `OR`, so the condition is `(id='admin' AND pwd='') OR ('1'='1')`. The second part is always true, so **every row** is returned and the check "a row was found" succeeds without a valid password.
* Input `id = admin'--` (with any password) gives `… WHERE id= 'admin'--' AND pwd= '…'`. `--` comments out the password test, so the attacker logs in as `admin`.
* With a driver that allows multiple statements, `'; DROP TABLE users; --` could even destroy data.

**Redesign with PreparedStatement:**

```java
String sql = "SELECT pwd_hash, salt FROM users WHERE id = ?";
try (PreparedStatement ps = con.prepareStatement(sql)) {
    ps.setString(1, id);                         // sent as DATA, never parsed as SQL
    try (ResultSet rs = ps.executeQuery()) {
        if (!rs.next()) return false;            // unknown user
        return slowHashEquals(pwd, rs.getString("salt"), rs.getString("pwd_hash"));   // e.g. PBKDF2/bcrypt, constant-time compare
    }
}
```

* The SQL text is fixed and compiled with `?` placeholders. The id is bound as a *value*, so `' OR '1'='1` is just a strange user name that matches no row.
* The redesign also stops storing and comparing plain passwords: it fetches the salted hash for the id and compares in Java. Even a leaked table then reveals no passwords.

Task B2 demonstrates both versions against a test database.

### Alternative Concept and Complexity Analysis – two separate auto-commit statements

**Outcome when the program fails between them:** the first `UPDATE` was committed by itself the moment it ran (auto-commit), so the debit is permanent and the credit never happens. **₹500 disappears** (measured above: total 2100 → 1600). If the order were reversed (credit first), money would be *created*. Nothing can roll the first statement back afterwards; only a manual compensation can fix it. Concurrent readers can also see the in-between state (hostel debited, canteen not yet credited).

**Time cost** (H2 file database, 5,000 transfers):

| Design | Time per transfer | Commits per transfer |
|---|---|---|
| Two auto-commit updates | 11.4 µs | 2 |
| One transaction (2 updates + 1 commit) | 8.9 µs | 1 |

Both are O(1) per transfer (two indexed single-row updates). The transaction was actually *faster*, because it makes one commit (log flush) instead of two. On a server database with a durable `fsync` per commit, the difference is larger: each commit costs a disk sync (~0.1–10 ms), so a transaction with k statements needs 1 sync instead of k. The transaction also holds row locks on both wallets until it commits. That is a few microseconds of extra contention, which is the price of correctness.

**Risk to correctness:** two auto-commit statements give no atomicity, so any crash, exception, timeout or network drop between them corrupts balances permanently. A transaction removes that risk at no extra cost, so a multi-row money movement must always be one transaction.

*Source code and raw output: [`TaskA5/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment5/TaskA5)*

---

<!-- folder: TaskB1 -->
## Task B1 – Implement and Instrument the File Store (K4)

### Complete the Code – `complete/PassStore.java`

```java
// TODO 1
try (BufferedReader r = Files.newBufferedReader(file)) {
    String line;
    while ((line = r.readLine()) != null) {
        String[] f = line.split(",", -1);
        if (f.length != 5) continue;              // damaged line: skip it, keep searching
        if (f[0].equals(passId)) return f;
    }
}
return null;                                      // (the given 'return null;')
```

| | Output |
|---|---|
| Expected | `[P1003, 192311003, Divya, 7, 3800.0]` / `null` |
| **Actual** | `[P1003, 192311003, Divya, 7, 3800.0]` / `null` ✔ |

**Why the damaged P1002 line does not stop the search.** The line `P1002,DAMAGED LINE` splits into 2 fields, not 5. The loop treats a wrong field count as "damaged" and `continue`s to the next line instead of throwing or returning. The search for P1003 therefore goes past it and finds the valid record on the next line. `find("P1002")` returns `null`, because the only line starting with P1002 is unusable, so the store never returns half a record. (`split(",", -1)` keeps trailing empty fields, so a line with a missing last value is also counted correctly as damaged.)

### The full store from Task A1 (`src/BusPassFileStore.java`)

* 7 fields with the A1 header.
* RFC-4180 quoting, so names may contain `,` or `"`.
* `add` (append, writing the header on first use), `find(passId)` and `listByRoute(route)`.
* Damaged lines (wrong field count, unbalanced quote, non-numeric number, bad date, empty line) are skipped and recorded in `problems()`.
* A missing file returns "not found" and records a warning.

### B1.1 – Validating the implementation (real output)

The test file holds 3 valid passes, then a 3-field line, then a line with amount `FREE`, then 1 more valid pass.

| Test | Call | Expected | Actual | What it verifies |
|---|---|---|---|---|
| normal case | `find(100001)` | pass 100001, "Student 1" | pass 100001 Student 1 ✔ | add/find round trip of all 7 fields |
| name with delimiter | `find(100050)` | `Kumar, R. "Ravi"` | `Kumar, R. "Ravi"` ✔ | quoting and unquoting works; the comma inside the name does not shift fields |
| non-existent ID | `find(999999)` | not found | not found ✔ | the whole file is scanned and an empty `Optional` is returned (no exception, no `null`) |
| record **after** damaged lines | `find(100081)` | found | found ✔ | damaged lines do not stop the scan |
| the damaged ID itself | `find(100099)` | not found | not found ✔ | a damaged record is never returned partially |
| list by route | `listByRoute(2)` | 100001, 100041, 100081 | [100001, 100041, 100081] ✔ | full scan, filtering, and skipping both damaged lines |
| missing file | `find` on `nofile.csv` | not found + warning | not found ✔ | a missing file is handled, not crashed on |

Problems recorded:

* `line 5: expected 7 fields, found 3 -> '100099,192500099,Broken Line'`
* `line 6: NumberFormatException -> '...,FREE'`

### B1.2 – Implementation compared with the Part A pseudocode

| Pseudocode (A1.2) | Implementation | Change and reason |
|---|---|---|
| `PARSE_CSV(line)` | `parse()`: a character state machine for quotes | `String.split(",")` (as in the given `PassStore`) cannot handle quoted commas. The name `Kumar, R. "Ravi"` would have produced 8 fields. Needed a real parser |
| "IF DAMAGED THEN LOG and CONTINUE" | `toPass()` returns `null` and adds to `problems()` | logging to a list instead of a file, so tests can assert on it; added an explicit **unbalanced-quote** case and an **empty-line** case that the pseudocode had not listed |
| return the pass / NOT FOUND | `Optional<BusPass>` | an `Optional` makes "not found" explicit to callers instead of `null` |
| SKIP header | `if (n == 1 && line.equals(HEADER))` | skip only if line 1 really *is* the header, so a header-less old file does not lose its first record |
| amount as rupees | `BigDecimal` | avoids `double` rounding (e.g. 4500.10) |
| Missing file (A1.3) | `Files.exists` check + warning | as designed |

### B1.3 – The effect of buffering

Line counting on generated attendance logs (`LineCounter.java`; same line counts from all three methods, checked):

| File | Unbuffered `read()` per byte | `BufferedInputStream` (64 KB) | `byte[64 KB]` | Lines |
|---|---|---|---|---|
| 1 MB | 332 ms | 9 ms | 2 ms | 25,576 |
| 10 MB | 3,388 ms | 47 ms | 5 ms | 255,751 |
| 50 MB | **17,128 ms** | **232 ms** | **12 ms** | 1,278,752 |

**Compared with the A2.1 prediction:**

* I predicted 52.4 million system calls and "about 15–20 s" for 50 MB. The measurement, **17.1 s**, falls inside that range.
* Cost scales linearly: 332 → 3,388 → 17,128 ms for 1 → 10 → 50 MB, i.e. ≈ 0.33 µs per byte, which is the cost of one `read` system call.
* Buffering cut the time by **74×** (BufferedInputStream) and **1,400×** (own byte array) for 50 MB.
* `BufferedInputStream` is slower than the raw byte array only because of the per-byte `read()` method call on the buffer. The OS-call count is the same (⌈N / 64 KB⌉ ≈ 800 calls for 50 MB).

### B1.4 – Growth of `find()`

| Records | File size | Find last ID (µs) | Find missing ID (µs) |
|---|---|---|---|
| 1,000 | 57 KB | 1,197 | 984 |
| 10,000 | 585 KB | 5,060 | 3,727 |
| 50,000 | 2,967 KB | 17,725 | 17,223 |
| 100,000 | 5,946 KB | 34,248 | 34,601 |

**The trend is linear: O(n).**

* From 10,000 to 100,000 records (×10) the time grew ×6.8–9.3, and from 50,000 to 100,000 it exactly doubled.
* Finding the last ID and finding a missing ID cost the same, because both must read the entire file. Every line is read, decoded from UTF-8, parsed and converted, whether or not it matches.
* The small sizes include a fixed cost of opening the file and starting the reader, which is why 1,000 records still take ≈ 1 ms.
* At 100,000 passes one lookup takes 34 ms. That is acceptable for an occasional counter query, but too slow for many lookups (see below).

### Alternative Concept and Complexity Analysis – load once into a `HashMap<String, String[]>`

```java
Map<String, String[]> index = new HashMap<>();
try (BufferedReader r = Files.newBufferedReader(file)) {           // once, at start-up
    String line;
    while ((line = r.readLine()) != null) {
        String[] f = line.split(",", -1);
        if (f.length == 5) index.put(f[0], f);                     // damaged lines skipped here, once
    }
}
String[] find(String id) { return index.get(id); }                 // each search: O(1)
// add(): append to the file AND put into the map, so both stay in step
```

| | Scan the file on every `find` | Load once into a `HashMap` |
|---|---|---|
| Time for q searches on n passes | **O(q × n)**: measured 34 ms per search at n = 100,000, so 1,000 searches ≈ 34 s | **O(n + q)**: one scan (≈ the cost of one search, ~35 ms), then each `get` is ~0.05 µs, so 1,000 searches ≈ 35 ms |
| Memory | **O(1)**: one line at a time | **O(n)**: about 100k × (5 Strings + array + map entry) ≈ 30–40 MB at 100k passes, ≈ 3 MB at the current 8,000 |
| Freshness | always reads the latest file | must be kept in sync: update the map on `add`, or reload if another program edits the file |

At the current scale (8,000 passes a year, ≈ 3 MB in memory), loading into a map is clearly better as soon as more than a handful of searches are made per run.

*Source code and raw output: [`TaskB1/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment5/TaskB1)*

---

<!-- folder: TaskB2 -->
## Task B2 – Engineer an Adversarial Input (K4)

**Local test database:** `test_users.sql` creates a `users` table with three made-up accounts in an in-memory H2 database, created only for this run. No real credentials are involved.

### 1. Attacking the login check

`LoginCheck.java` implements the unsafe check from A5.2 exactly (`"SELECT * FROM users WHERE id= '" + id + "' AND pwd= '" + pwd + "'"`) and the `PreparedStatement` redesign. For the alternative analysis it also implements two "patches": quote-escaping, and regex validation. Real output:

| Input id | Input password | Intent | **Unsafe concatenation** | **PreparedStatement** | Escape quotes | Regex whitelist |
|---|---|---|---|---|---|---|
| `192511478` | `nithish@123` | valid login | accepted | accepted | accepted | accepted |
| `192511478` | `wrong` | wrong password | rejected | rejected | rejected | rejected |
| `admin` | `' OR '1'='1` | tautology | **ACCEPTED as admin (ADMIN)** | rejected | rejected | rejected |
| `admin'--` | `anything` | comment out the password test | **ACCEPTED as admin (ADMIN)** | rejected | rejected | rejected |
| `' OR 1=1 --` | `x` | log in as the first row | **ACCEPTED as admin (ADMIN)** | rejected | rejected | rejected |
| `admin` | `x' UNION SELECT 'admin','x','ADMIN` | forge a result row | **ACCEPTED as admin (ADMIN)** | rejected | rejected | rejected |
| `o'brien` | `irish#1` | a *legitimate* user whose id contains `'` | **SQL error** (syntax error) | accepted ✔ | accepted | **wrongly rejected** |

The SQL that the unsafe version actually executed for the tautology was:

```sql
SELECT * FROM users WHERE id= 'admin' AND pwd= '' OR '1'='1'
```

Because `AND` binds tighter than `OR`, the condition is `(id='admin' AND pwd='') OR TRUE`, which is true for every row. **Four different crafted inputs gained administrator access without the password. The `PreparedStatement` version rejected all four**, because `?` parameters are sent as values and never parsed as SQL.

### What each adversarial input reveals about the original design

* **Tautology `' OR '1'='1`:** user data is mixed with SQL *code*. Whoever controls the data controls the logic of the query.
* **`admin'--`:** the attacker does not even need to guess the structure of the condition. A comment removes the password check entirely, so knowing a user name is enough.
* **`' OR 1=1 --`:** the code takes "the first row returned" as the user, so the attacker gets whichever account happens to come first, usually the administrator.
* **`UNION SELECT`:** the attacker can make the query *return rows that do not exist in the table*, including choosing their own role.
* **`o'brien`:** the unsafe version also breaks *honest* users. It throws a syntax error, which is also an information leak, because the error shows the SQL text. The flaw is a correctness bug as well as a security bug.
* **Plain-text passwords:** passwords are compared in SQL as plain text, so any injection that reads the table (UNION) would also reveal every password. Store salted hashes instead (A5.2).

### 2. Attacking the bus-pass file store

`damaged_passes.csv` was built deliberately, and the B1 store was run against it (`DamagedFileTest.java`):

| Line | Damage | Store's response |
|---|---|---|
| 3 | wrong number of fields (5) | skipped: `expected 7 fields, found 5` |
| 4 | non-numeric amount `FOUR THOUSAND` | skipped: `NumberFormatException`; `find(100003)` → not found |
| 5 | empty line | skipped: `empty` |
| 6 | name with an embedded comma and quotes (valid, but tricky) | parsed correctly: `Kumar, R. "Ravi"` |
| 7 | unclosed quote | skipped: `unbalanced quote` |
| 8 | date in the wrong format `31/05/2027` | skipped: `DateTimeParseException` |
| 2, 9 | valid | returned normally: `listByRoute(2)` = [100001, 100005, 100008]; `find(100008)` = found |

**What it reveals:**

* The given `PassStore` (split on commas, check `length == 5`) catches only *field-count* damage. A non-numeric amount or a bad date would have passed its check and failed later, wherever the value is used.
* It would also mis-parse a legitimate name containing a comma: wrongly as damaged, or worse, shifted into the wrong columns.
* Robust parsing must validate **every field's type**, honour quoting, report the line number for repair, and never let one bad line hide the valid records around it. The B1 store does this: 3 valid passes were still found among 5 damaged lines.

### Alternative Concept and Complexity Analysis – escaping quotes or regex validation instead of `PreparedStatement`

```java
// (a) escape quotes, then concatenate
String sql = "SELECT * FROM users WHERE id= '" + id.replace("'", "''") + "' AND pwd= '" + pwd.replace("'", "''") + "'";
// (b) whitelist validation, then concatenate
if (!id.matches("[A-Za-z0-9]{1,30}") || !pwd.matches("[A-Za-z0-9!@#$%^&*]{1,60}")) reject();
String sql = "SELECT * FROM users WHERE id= '" + id + "' AND pwd= '" + pwd + "'";
```

Both stopped my four attacks on H2, but they are **weaker** than parameters:

* **Escaping depends on the database dialect.**
  * MySQL (unlike H2 here) also treats backslash as an escape character in strings. The input `\' OR 1=1 -- ` becomes `\'' OR 1=1 -- ` after doubling quotes. MySQL reads `\'` as a literal quote, and the next `'` closes the string, so the injection works again.
  * Multibyte character-set tricks (GBK) have bypassed `addslashes`-style escaping in the past.
  * Every query writer must remember to escape *every* value, in *every* query, with the right function for that database.
* **Escaping does not protect non-string contexts.** In `"... WHERE route = " + escape(input)`, an input of `7 OR 1=1` contains no quotes, so nothing is escaped and the injection succeeds.
* **Regex validation is a blacklist or whitelist guess.** It rejected the **legitimate user `o'brien`** (a false rejection). A whitelist loose enough for real names and passwords ("allow apostrophes", "allow spaces") reopens the hole. Validation is useful for *business rules* (a register number is 9 digits) but is not an injection defence.
* **`PreparedStatement` separates code from data structurally.** The SQL is parsed *before* any value is bound, so no value can change the query's structure, in any dialect and any context. It also handled `o'brien` correctly with no special code.

**Time cost per query** (measured, 20,000 logins):

| Approach | Time per query |
|---|---|
| String-built `Statement` | 2.2 µs |
| `PreparedStatement`, prepared each time | 2.0 µs |
| `PreparedStatement`, prepared once and re-used | **1.1 µs** |
| Regex validation alone (before the query) | 0.46 µs extra |

* Escaping or validation adds O(L) work per query (L = input length): one `replace` or regex pass over each value, on top of the full parse and plan of a new SQL string every time.
* A `PreparedStatement` is O(L) to bind the values, and when re-used the database **skips re-parsing and re-planning**. It was the fastest option here, about 2× faster than the string-built version.
* The safest option is therefore also the cheapest, and there is no performance argument for the alternatives.

*Source code and raw output: [`TaskB2/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment5/TaskB2)*

---

<!-- folder: TaskB3 -->
## Task B3 – Statement vs PreparedStatement vs Batch (K4)

> The PDF says to move the records into MySQL. As agreed, this was done on an **H2 file database in MySQL mode** (`./data/transport`). `bus_pass.sql` is the creation script, in MySQL syntax. The JDBC code is the same for MySQL; only the URL and the driver jar would change.

### Complete the Code – `complete/PassLoader.java`

```java
// TODO 1
ps.setString(1, p[0]);
ps.setString(2, p[1]);
ps.setString(3, p[2]);
ps.setInt(4, Integer.parseInt(p[3]));          // route as int
ps.setDouble(5, Double.parseDouble(p[4]));     // amount as double
ps.addBatch();
n++;
if (n % 1000 == 0) ps.executeBatch();          // send every 1,000 rows
// TODO 2
con.commit();
return n;
// TODO 3
con.rollback();
throw e;
```

`loadAll()` was called with 1,000, 10,000 and 100,000 generated passes and returned **1000 / 10000 / 100000**. The table held exactly that many rows each time (B3.2 table).

**Invalid amount half-way** (`"45O0"`, letter O, at row 5,001 of 10,000):

```
one transaction : failed with NumberFormatException (For input string: "45O0") -> rows left in table = 0
```

`Double.parseDouble` threw a `RuntimeException`. The multi-catch `SQLException | RuntimeException` rolled back all 5,000 rows already sent in batches (they were inside the uncommitted transaction), then re-threw. **No rows remain**, which is as required. A database-side failure behaves the same way: a duplicate `pass_id` at row 3,001 gave `JdbcBatchUpdateException → rows left = 0`.

### B3.1 – Correctness on small data

10 records were inserted with each approach and read back with `SELECT * … ORDER BY pass_id`. Every column was compared with the input:

| Approach | Rows | Rows matching the input |
|---|---|---|
| Statement | 10 | 10 |
| PreparedStatement | 10 | 10 |
| PreparedStatement batch | 10 | 10 |
| `PassLoader.loadAll` | 10 | 10 |

**`ResultSetMetaData`** confirms the column types:

| Column | Type | Precision | Scale | Nullable |
|---|---|---|---|---|
| PASS_ID | CHARACTER VARYING | 10 | 0 | NO |
| REG_NO | CHARACTER | 9 | 0 | NO |
| NAME | CHARACTER VARYING | 60 | 0 | NO |
| ROUTE_NO | INTEGER | 32 (bits) | 0 | NO |
| AMOUNT | DECIMAL | 10 | 2 | NO |

Sample row: `P1, 192500001, Student 1, 2, 3750.00`. The amount is stored with exactly 2 decimals, as the schema says, even though Java sent a `double`.

### B3.2 – Increasing the data size

Times in milliseconds on the H2 file database. (a), (b) and (c) ran with auto-commit **on** (every statement or batch is its own transaction); (d) is `loadAll`.

| Rows | (a) Statement | (b) PreparedStatement | (c) PS + `addBatch` / 1,000 | (d) `loadAll` (batch + one transaction) | multi-row INSERT (500 rows per statement) |
|---|---|---|---|---|---|
| 1,000 | 26.6 | 9.4 | 7.3 | 5.2 | 4.9 |
| 10,000 | 136.6 | 80.3 | 62.3 | 36.1 | 32.0 |
| 100,000 | 569.4 | 227.5 | 224.8 | 278.0 | 228.6 |

### B3.3 – Auto-commit vs one transaction, with a failure half-way

Batch insert of 10,000 passes with an invalid amount at row 5,001:

| Mode | Result | Rows left in the table |
|---|---|---|
| Auto-commit **on** (each batch commits) | `NumberFormatException` | **5,000**: a half-loaded table that cannot be told apart from a complete small load |
| One transaction (`loadAll`) | `NumberFormatException` → rollback | **0**: all or nothing; fix the file and re-run safely |

### B3.4 – Engineering trade-off

**What the measurements show:**

* **Statement vs PreparedStatement:** (a) was **2.5–2.9× slower** than (b) at every size. A `Statement` sends a *new SQL text* for every row, so the database parses and plans 100,000 different statements. A `PreparedStatement` is parsed once and re-executed with new values. It is also injection-proof (B2) and handles quotes in names.
* **Batching** removes the per-row call into the driver (one network round trip per 1,000 rows on a client/server database). On embedded H2 there is no network, so the gain over (b) is modest (9.4 → 7.3 ms, 80 → 62 ms). Over a real network to MySQL, where each round trip costs ~0.2–1 ms, batching is the biggest single win: 100,000 round trips ≈ 20–100 s, against 100 batched ones.
* **One transaction** was the fastest at 1k and 10k (5.2 and 36 ms), because it commits once instead of once per statement or batch. At 100k it was slightly slower than the auto-commit batch on H2 (278 vs 225 ms): a single huge uncommitted transaction keeps 100k rows of undo information, and H2 does not `fsync` on every commit anyway. On MySQL/InnoDB, with durable commits (`innodb_flush_log_at_trx_commit=1`), every auto-commit forces a log flush (~0.1–10 ms), so auto-commit per row or per batch would be far slower than one transaction.
* **Correctness differs completely:** auto-commit left **5,000 orphan rows** after a failure; the transaction left **0**.

**Decisions:**

* **(a) Nightly import of 100,000 passes:** `PreparedStatement` + `addBatch()`/`executeBatch()` every 1,000 rows, inside **one transaction**, i.e. `loadAll` as completed. All-or-nothing makes the import safely re-runnable, and batching minimises round trips. Validate all rows *before* loading (as B4 does), so one bad row does not waste the whole run. For an even larger import, commit in chunks of e.g. 10,000 with a checkpoint table, to limit lock time and undo size.
* **(b) A single pass issued at the counter:** one `PreparedStatement` `executeUpdate()` in auto-commit mode, which is already atomic for a single row and gives the lowest latency. Use an explicit transaction if issuing a pass touches more than one table (pass + payment).

### Alternative Concept and Complexity Analysis – multi-row INSERT or `LOAD DATA`

```sql
-- one statement carries many rows (implemented with 500 rows per statement)
INSERT INTO bus_pass(pass_id, reg_no, name, route_no, amount)
VALUES (?,?,?,?,?), (?,?,?,?,?), ... ;          -- 500 groups → 2,500 parameters

-- MySQL bulk loader (server reads the CSV file directly)
LOAD DATA LOCAL INFILE 'passes.csv' INTO TABLE bus_pass
FIELDS TERMINATED BY ',' OPTIONALLY ENCLOSED BY '"' IGNORE 1 LINES
(pass_id, reg_no, name, route_no, amount);
```

| Approach | Total time for n rows | Memory for a batch of b rows | Measured (H2) |
|---|---|---|---|
| PS + `addBatch` (b = 1,000) | O(n) row work + O(n/b) round trips | O(b) parameter sets buffered in the driver (~1,000 × 5 values) | 100k: 225–278 ms |
| Multi-row INSERT (b = 500 per statement) | O(n) + O(n/b) statements; each statement is parsed once per distinct size | O(b) parameters in *one* SQL text (2,500 placeholders); limited by `max_allowed_packet` / parameter limits | 1k: 4.9 ms, 10k: 32.0 ms, 100k: 228.6 ms – **the fastest at every size** |
| `LOAD DATA INFILE` (MySQL) | O(n), done *inside* the server: no per-row protocol, no JDBC parameter binding; typically several times faster than batched INSERTs for large files | the server streams the file, so O(1) client memory | not measured (MySQL-specific; H2 offers `CSVREAD` instead) |

**Trade-offs:**

* Multi-row INSERT is about as fast as batching, but it builds large SQL statements and one bad row fails the whole statement.
* `LOAD DATA` is fastest for very large files, but it bypasses row-by-row validation in Java, needs file access rights on the server (and `local_infile` enabled), and is MySQL-only.

For the transport office, validated `PreparedStatement` batches in a transaction are the best balance of speed, portability and control.

*Source code and raw output: [`TaskB3/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment5/TaskB3)*

---

<!-- folder: TaskB4 -->
## Task B4 – Final Engineering Decision (K5)

**New requirement:** all 12 campuses, **100×** the current number of passes (≈ 8,000 → 800,000), and several counters issuing passes at the same time.

### B4.1 – A practical migration strategy (`src/Migration.java`)

**Strategy:**

1. Read the existing A1-format pass file line by line (buffered).
2. **Validate every record before touching the database**:
   * 7 fields;
   * numeric pass ID;
   * 9-digit register number;
   * route 1–99;
   * a real date;
   * a non-negative amount;
   * no pass ID repeated within the file.
3. Collect the failures in a report instead of stopping.
4. Load all valid rows with a `PreparedStatement` in **batches of 1,000**, inside **one transaction** (commit at the end, rollback on any database error).
5. Write the failure report to `migration_failures.txt` and verify the result with a `SELECT`.

**Run on an 8,000-pass file with 8 deliberately bad records** (real output):

```
B4.1 migration of data/passes_8000.csv: 8000 rows loaded, 8 records failed validation, 132 ms
Failure report:
  line 13: NumberFormatException (For input string: "100011x")
  line 24: register number '19250002' is not 9 digits
  line 35: route 0 out of range 1..99
  line 46: DateTimeParseException (Text '2027-02-30' could not be parsed: Invalid date 'FEBRUARY 30')
  line 57: negative amount
  line 68: duplicate pass ID 100005
  line 79: empty line
  line 90: expected 7 fields, found 4
Check in DB: rows=8000, distinct ids=8000, total amount=36000000.00
```

All 8,000 valid passes were loaded, each of the 8 bad records was reported with its line number and reason, and the database totals reconcile (8,000 × ₹4,500 = ₹3,60,00,000). The same loader handled the 100× file (800,000 rows) in **3.0 s**.

### B4.2 – Inspecting the database with `DatabaseMetaData`

```
product : H2 2.2.224 (2023-09-17)
driver  : H2 JDBC Driver 2.2.224 (2023-09-17) (JDBC 4.2)
URL     : jdbc:h2:./data/transport_all, user SA
transactions supported: true, batch updates: true, default isolation: 2   (READ_COMMITTED)
table BUS_PASS_ALL: PASS_ID INTEGER, REG_NO CHARACTER, NAME CHARACTER VARYING, ROUTE_NO INTEGER,
                    STOP CHARACTER VARYING, VALID_UNTIL DATE, AMOUNT DECIMAL, CAMPUS INTEGER
        indexes: PRIMARY_KEY_1(PASS_ID) IX_PASS_REG(REG_NO) IX_PASS_ROUTE(ROUTE_NO)
```

**Why this is useful when the application moves to another server** (e.g. from this H2 test database to the university's MySQL server):

* It confirms at start-up *which* product and version the program is actually talking to, and which driver version. That catches a wrong URL, or a driver too old for the server, before any data is written.
* It checks **capabilities** the code depends on (`supportsTransactions`, `supportsBatchUpdates`, the isolation level). If the migration requires transactions and the target cannot provide them, the program can refuse to run instead of half-loading data.
* It verifies that the expected **tables, column types and indexes exist** on the new server (here `BUS_PASS_ALL` and its three indexes), and could create missing ones. A missing index would not cause errors, only a silent slowdown (see the timings below).
* It can be written into the migration log as evidence of exactly where the data went.

### B4.3 – Production decision: text files, serialization, or a database?

**Measurements at the new scale (800,000 passes, a 49.4 MB file):**

| Operation | Text file (B1 store) | Database (indexed) |
|---|---|---|
| Find one pass by ID | **298.7 ms** (full scan, O(n)) | **0.021 ms** (primary key, O(log n)) – ~14,000× faster |
| List passes on route 17 (20,000 rows) | 296.5 ms (full scan) | 73.5 ms (index on `route_no`, mostly spent returning 20,000 rows) |
| Bulk load | – | 800,000 rows in 3.0 s (batch + transaction) |
| 12 counters issuing 500 passes each, **concurrently** | not safe: concurrent appends from several processes can interleave or corrupt lines; needs a file lock, so writes run one at a time | **6,000 rows from 12 campuses in 55 ms, 0 errors**; each counter has its own connection, and the database serialises conflicting writes and enforces the unique pass ID |

From earlier tasks:

* File scans grow linearly (B1.4: 34 ms at 100k → 299 ms at 800k).
* Auto-commit file-style partial loads leave orphan rows (B3.3).
* Java serialization rewrites the *whole* object graph on every save, and a class change can make old files unreadable (A4, `InvalidClassException`).

| Requirement | Text files | Serialization | **Database** |
|---|---|---|---|
| Search 800k passes by ID / route / register number | O(n) scan per query (~300 ms) | must load the whole graph into memory (~hundreds of MB) and keep it in sync | **indexed O(log n), ~0.02 ms** |
| Concurrent counters on 12 campuses | needs custom file locking; one writer at a time; no network access | one process owns the in-memory graph; other counters cannot write | **built-in concurrency control, isolation and constraints**; accessible over the network from all campuses |
| Safety (no partial or duplicate passes, survives a crash) | partial lines after a crash; duplicates are only caught by our code | a crash during a save can corrupt the whole file | **transactions (all-or-nothing), PRIMARY KEY/CHECK constraints, crash recovery, backups** |
| Schema change (new field) | new column, so every reader must be updated | `serialVersionUID` pitfalls | `ALTER TABLE ADD COLUMN`; old queries keep working |

**Decision: use a relational database** (MySQL in production; H2 for development and tests).

* Pass issue at the counter: one `PreparedStatement` per pass, auto-commit, with the `PRIMARY KEY` guaranteeing unique IDs (or `AUTO_INCREMENT`).
* Nightly bulk work: the validated batch + transaction loader above.
* Text files remain only as an **import/export format** (CSV from legacy systems, the migration report, reports for the office). Serialization is not used for persistent records.

### Alternative Concept and Complexity Analysis – one serialized file per campus

```
Design: campus k keeps List<BusPass> in memory and saves it with ObjectOutputStream to campus_k.ser.
Search all passes:
1. FOR k ← 1 TO 12 DO
2.     list_k ← DESERIALIZE(campus_k.ser)       // or fetch from campus k over the network
3.     FOR each pass IN list_k DO IF matches THEN add to result END IF END FOR
4. END FOR
Issue a pass at campus k:
1. LOCK campus k's file (one writer at a time)
2. list_k ← DESERIALIZE; add pass; SERIALIZE whole list_k back   // or keep the list in memory and save periodically
3. UNLOCK
Global uniqueness of pass IDs: needs a coordinator (e.g. IDs prefixed with campus number).
```

| | 12 serialized files | One shared database |
|---|---|---|
| Time to search all passes (N = 800k total, 12 campuses) | **O(N)**: deserialize and scan all 12 files (~67k each). Deserialisation dominates: A4 measured ≈ 0.3 µs per resident object, so ≈ 0.25 s+ per full search, *plus* collecting files from 12 sites over the network | **O(log N)** for an indexed key (0.02 ms measured); O(log N + k) for k results |
| Space | O(N) on disk, ~1.4× the CSV size (A4), **plus O(N/12) RAM per campus** if lists are kept in memory | O(N) on disk + O(N) index pages; clients hold only the rows they ask for |
| Issuing a pass | O(N/12) to rewrite the campus file each time (or risk losing in-memory passes on a crash) | O(log N) insert, durable at commit |
| Concurrent counters | within a campus: a file lock, so counters wait for each other and a lost lock corrupts the file; across campuses: no shared view, IDs can collide, cross-campus queries are slow | the database handles concurrent sessions with row locking and transactions; all campuses see the same data immediately |

Per-campus serialized files give each campus independence when the network is down, but the cost is O(N) cross-campus searches, whole-file rewrites, weak concurrency and no global integrity. For 12 campuses with simultaneous counters and university-wide searches, the shared database is the defensible choice.

*Source code and raw output: [`TaskB4/`](https://github.com/Nithish250707/CSA09-192511478-Java-Assignments/tree/main/Assignment5/TaskB4)*
