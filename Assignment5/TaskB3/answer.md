# Task B3 – Statement vs PreparedStatement vs Batch (K4)

> The PDF says to move the records into MySQL. As agreed, this was done on an **H2 file database in MySQL mode** (`./data/transport`). `bus_pass.sql` is the creation script, in MySQL syntax. The JDBC code is the same for MySQL; only the URL and the driver jar would change.

## Complete the Code – `complete/PassLoader.java`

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

## B3.1 – Correctness on small data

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

## B3.2 – Increasing the data size

Times in milliseconds on the H2 file database. (a), (b) and (c) ran with auto-commit **on** (every statement or batch is its own transaction); (d) is `loadAll`.

| Rows | (a) Statement | (b) PreparedStatement | (c) PS + `addBatch` / 1,000 | (d) `loadAll` (batch + one transaction) | multi-row INSERT (500 rows per statement) |
|---|---|---|---|---|---|
| 1,000 | 26.6 | 9.4 | 7.3 | 5.2 | 4.9 |
| 10,000 | 136.6 | 80.3 | 62.3 | 36.1 | 32.0 |
| 100,000 | 569.4 | 227.5 | 224.8 | 278.0 | 228.6 |

## B3.3 – Auto-commit vs one transaction, with a failure half-way

Batch insert of 10,000 passes with an invalid amount at row 5,001:

| Mode | Result | Rows left in the table |
|---|---|---|
| Auto-commit **on** (each batch commits) | `NumberFormatException` | **5,000**: a half-loaded table that cannot be told apart from a complete small load |
| One transaction (`loadAll`) | `NumberFormatException` → rollback | **0**: all or nothing; fix the file and re-run safely |

## B3.4 – Engineering trade-off

**What the measurements show:**

* **Statement vs PreparedStatement:** (a) was **2.5–2.9× slower** than (b) at every size. A `Statement` sends a *new SQL text* for every row, so the database parses and plans 100,000 different statements. A `PreparedStatement` is parsed once and re-executed with new values. It is also injection-proof (B2) and handles quotes in names.
* **Batching** removes the per-row call into the driver (one network round trip per 1,000 rows on a client/server database). On embedded H2 there is no network, so the gain over (b) is modest (9.4 → 7.3 ms, 80 → 62 ms). Over a real network to MySQL, where each round trip costs ~0.2–1 ms, batching is the biggest single win: 100,000 round trips ≈ 20–100 s, against 100 batched ones.
* **One transaction** was the fastest at 1k and 10k (5.2 and 36 ms), because it commits once instead of once per statement or batch. At 100k it was slightly slower than the auto-commit batch on H2 (278 vs 225 ms): a single huge uncommitted transaction keeps 100k rows of undo information, and H2 does not `fsync` on every commit anyway. On MySQL/InnoDB, with durable commits (`innodb_flush_log_at_trx_commit=1`), every auto-commit forces a log flush (~0.1–10 ms), so auto-commit per row or per batch would be far slower than one transaction.
* **Correctness differs completely:** auto-commit left **5,000 orphan rows** after a failure; the transaction left **0**.

**Decisions:**

* **(a) Nightly import of 100,000 passes:** `PreparedStatement` + `addBatch()`/`executeBatch()` every 1,000 rows, inside **one transaction**, i.e. `loadAll` as completed. All-or-nothing makes the import safely re-runnable, and batching minimises round trips. Validate all rows *before* loading (as B4 does), so one bad row does not waste the whole run. For an even larger import, commit in chunks of e.g. 10,000 with a checkpoint table, to limit lock time and undo size.
* **(b) A single pass issued at the counter:** one `PreparedStatement` `executeUpdate()` in auto-commit mode, which is already atomic for a single row and gives the lowest latency. Use an explicit transaction if issuing a pass touches more than one table (pass + payment).

## Alternative Concept and Complexity Analysis – multi-row INSERT or `LOAD DATA`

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
