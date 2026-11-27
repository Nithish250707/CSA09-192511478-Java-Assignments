# CSA09 – Assignment 5: Data Persistence Engineering – Files and Databases (CO5)

| | |
|---|---|
| **Name** | Nithish G |
| **Register Number** | 192511478 |
| **Programme** | B.E. Computer Science and Engineering, SIMATS Engineering, Chennai |
| **Course** | Programming in Java – CSA0921 (printed as CSA09 in the assignment) |
| **Assignment** | 5 – CO5: Java I/O streams, File, serialization; JDBC Statement/PreparedStatement, transactions, batch, metadata |
| **Java version** | `java version "21.0.12.1" 2026-08-18 LTS` (Java HotSpot 64-Bit Server VM, build 21.0.12.1+1-LTS-4) |
| **Database** | H2 2.2.224 (`lib/h2-2.2.224.jar`) in MySQL mode, as a local test database |
| **Report** | [REPORT.md](REPORT.md) – all written answers in task order |

## Repository layout

* **Part A – design** (`TaskA1` … `TaskA5`): `answer.md` holds the record layouts, the **pseudocode** and the reasoning. A small Java program in each folder is only a *supporting measurement* (sizes, call counts, version errors, a crash test). It is not offered in place of the pseudocode.
* **Part B – implementation** (`TaskB1` … `TaskB4`): Java source, SQL scripts (`TaskB2/test_users.sql`, `TaskB3/bus_pass.sql`, `TaskB4/schema_b4.sql`), test inputs (`TaskB2/damaged_passes.csv`), `output.txt` with the real results and measurements, and `answer.md`.
* Each folder's `run.sh` compiles and runs the code. `data/` folders (generated logs up to 50 MB, pass files, database files) are created at run time and are not committed.

## Compile and run

Run from the repository root (on Windows, use `;` in `-cp`).

| Task | Compile | Run |
|---|---|---|
| A1 | `cd TaskA1 && javac -d out FixedLengthDemo.java` | `java -cp out FixedLengthDemo` |
| A2 | `cd TaskA2 && javac -d out ReadCallCounter.java` | `java -cp out ReadCallCounter` |
| A3 | `cd TaskA3 && javac -d out src/*.java` | `java -cp out:../lib/h2-2.2.224.jar DaoDemo` |
| A4 | `cd TaskA4 && bash run.sh` (compiles 4 versions of `Hostel`) | e.g. `java -cp out/v1:../lib/h2-2.2.224.jar HostelIO write`, then `java -cp out/v2 ... HostelIO read` |
| A5 | `cd TaskA5 && javac -d out WalletTransaction.java` | `java -cp out:../lib/h2-2.2.224.jar WalletTransaction` |
| B1 | `cd TaskB1 && javac -d out/c complete/PassStore.java && javac -d out src/*.java` | `java -cp out/c PassStore` · `java -cp out B1Demo` (≈ 25 s: includes the 50 MB unbuffered read) |
| B2 | `cd TaskB2 && javac -d out LoginCheck.java DamagedFileTest.java ../TaskB1/src/BusPass*.java` | `java -cp out:../lib/h2-2.2.224.jar LoginCheck` · `java -cp out DamagedFileTest` |
| B3 | `cd TaskB3 && javac -d out complete/PassLoader.java src/B3Experiments.java` | `java -cp out:../lib/h2-2.2.224.jar B3Experiments` |
| B4 | `cd TaskB4 && javac -d out src/Migration.java ../TaskB1/src/BusPass*.java` | `java -Xmx2g -cp out:../lib/h2-2.2.224.jar Migration` |

## Result of each task

| Task | Result |
|---|---|
| A1 – File format | Text (CSV with RFC-4180 quoting) and DataOutputStream layouts; pseudocode for add/find/list; damaged-data design (skip + log, missing file, atomic temp-file rename). RAF fixed-length: O(1) seek (18–29 µs vs up to 1.26 ms scan) but 26 % padding. |
| A2 – Buffering | Predicted one system call per byte; measured exactly 5,242,917 calls for 5.2 MB vs 642 with an 8 KB buffer. `readAllLines` used 12.3 MB for a 5.2 MB file. |
| A3 – DAO pattern | Common 7-step pattern identified; `Dao<T,K>` + `JdbcTemplate` + `StudentDao` run against H2; object–table mapping; a renamed column means 1 place to change vs O(s·q); about 1–2 µs of overhead. |
| A4 – Serialization | Non-transient `Connection` → `NotSerializableException`; transient password and Connection restored as `null`; adding `phone` with a fixed UID works, a changed UID → `InvalidClassException`; the computed UID changes when a field is added. CSV is 1.4× smaller. |
| A5 – Transactions / injection | Crash between the two updates: auto-commit lost ₹500 (2100 → 1600), the transaction rolled back (2100). Injection analysis + PreparedStatement redesign. |
| B1 – File store | **Completed `PassStore` matches the expected output.** 7 validation tests pass. Buffering at 50 MB: 17.1 s → 0.23 s (BufferedInputStream) → 0.012 s (byte[]), matching the prediction. `find` grows linearly: 1.2 ms → 34 ms (1k → 100k). |
| B2 – Adversarial inputs | 4 injection inputs logged in as **admin** on the unsafe version; PreparedStatement rejected all of them and handled `o'brien`. Damaged pass file: 5 kinds of damage reported, valid passes still found. |
| B3 – Statement vs PS vs batch | **Completed `PassLoader`**: an invalid amount half-way leaves **0 rows** (auto-commit batch left 5,000). Statement is 2.5–2.9× slower than PreparedStatement; ResultSetMetaData verified the types. |
| B4 – Final decision | Migration: 8,000 rows loaded, 8 bad records reported. DatabaseMetaData shown. At 800k: DB lookup 0.021 ms vs 299 ms file scan; 12 concurrent counters inserted 6,000 passes without error. **Decision: database.** |

## Assumptions and notes

* **MySQL → H2:** the assignment names MySQL. All JDBC work runs on H2 in `MODE=MySQL` so the repository runs without a database server. The SQL scripts use MySQL syntax. Where behaviour differs (MySQL's backslash escaping in B2, `fsync` per commit and `LOAD DATA` in B3), the answers say so explicitly.
* **Pseudocode** follows the same numbered `ALGORITHM / INPUT / OUTPUT / BEGIN … END` format used in all five assignments. The "SIMATS Engineering – Standard for Algorithmic Pseudocode" document itself was not included in the PDFs.
* The B3 "MySQL table" (`bus_pass`) keeps the 5 columns used by the given `PassLoader`. B4 uses a fuller 7-column table (`bus_pass_all`) to match the A1 record design.
* Timings come from one machine (Apple Silicon Mac, JDK 21, SSD). Absolute values will differ; the trends are the evidence.
* Because these are console programs, `output.txt` is the output evidence in place of screenshots.
