# Task A1 – Design a File Format: Transport Office Bus-Pass Records (K4)

> Part A is design work, so all algorithms are given as pseudocode, as the assignment requires. `FixedLengthDemo.java` is only a *supporting measurement* for the alternative-concept analysis (file sizes and look-up times). It is not a substitute for the pseudocode.

## A1.1 – Represent the record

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

## A1.2 – Operations for the text-file design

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

## A1.3 – Designing for damaged data

| Problem | Detection | Handling |
|---|---|---|
| **Damaged line** (wrong field count, non-numeric route/amount, bad date, unbalanced quote) | `PARSE_CSV` returns DAMAGED when the field count is not 7 or any conversion fails (a caught `NumberFormatException` or `DateTimeParseException`) | **skip** the line, **log** its line number and content to `passes.errors.log`, and continue. One bad line must never hide the other 7,999 passes. The count of skipped lines is reported to the operator |
| **Missing file** | `Files.exists(F)` is false, or `FileNotFoundException`/`NoSuchFileException` | *find/list*: return "not found" or an empty list and warn that no pass file exists yet. *add*: create the file with the header. Never treat a missing file as "no passes" silently in a report: show the warning |
| **Incomplete write after a power failure** | the last line has no terminating newline, or fails to parse (truncated mid-record); in the binary file, `EOFException` in the middle of a record | (1) Every record ends with `\n`, so a reader treats a final line *without* `\n` as incomplete and ignores and logs it. (2) For safety, *add* writes the whole line in one buffered write and closes (flushes) immediately; it can also call `FileChannel.force(true)` for a durable sync. (3) For rewrites (e.g. deleting a pass), write `passes.csv.tmp`, then atomically `Files.move(tmp, passes.csv, ATOMIC_MOVE)`, so the old file is never half-overwritten. (4) An optional per-line checksum field (CRC32 of the other fields) detects silent corruption |

## Alternative Concept and Complexity Analysis – fixed-length records in a `RandomAccessFile`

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
