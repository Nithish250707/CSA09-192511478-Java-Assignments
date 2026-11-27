# Task B4 – Final Engineering Decision (K5)

**New requirement:** all 12 campuses, **100×** the current number of passes (≈ 8,000 → 800,000), and several counters issuing passes at the same time.

## B4.1 – A practical migration strategy (`src/Migration.java`)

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

## B4.2 – Inspecting the database with `DatabaseMetaData`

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

## B4.3 – Production decision: text files, serialization, or a database?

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

## Alternative Concept and Complexity Analysis – one serialized file per campus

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
