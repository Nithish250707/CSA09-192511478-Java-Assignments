# Task B1 – Implement and Instrument the File Store (K4)

## Complete the Code – `complete/PassStore.java`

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

## The full store from Task A1 (`src/BusPassFileStore.java`)

* 7 fields with the A1 header.
* RFC-4180 quoting, so names may contain `,` or `"`.
* `add` (append, writing the header on first use), `find(passId)` and `listByRoute(route)`.
* Damaged lines (wrong field count, unbalanced quote, non-numeric number, bad date, empty line) are skipped and recorded in `problems()`.
* A missing file returns "not found" and records a warning.

## B1.1 – Validating the implementation (real output)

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

## B1.2 – Implementation compared with the Part A pseudocode

| Pseudocode (A1.2) | Implementation | Change and reason |
|---|---|---|
| `PARSE_CSV(line)` | `parse()`: a character state machine for quotes | `String.split(",")` (as in the given `PassStore`) cannot handle quoted commas. The name `Kumar, R. "Ravi"` would have produced 8 fields. Needed a real parser |
| "IF DAMAGED THEN LOG and CONTINUE" | `toPass()` returns `null` and adds to `problems()` | logging to a list instead of a file, so tests can assert on it; added an explicit **unbalanced-quote** case and an **empty-line** case that the pseudocode had not listed |
| return the pass / NOT FOUND | `Optional<BusPass>` | an `Optional` makes "not found" explicit to callers instead of `null` |
| SKIP header | `if (n == 1 && line.equals(HEADER))` | skip only if line 1 really *is* the header, so a header-less old file does not lose its first record |
| amount as rupees | `BigDecimal` | avoids `double` rounding (e.g. 4500.10) |
| Missing file (A1.3) | `Files.exists` check + warning | as designed |

## B1.3 – The effect of buffering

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

## B1.4 – Growth of `find()`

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

## Alternative Concept and Complexity Analysis – load once into a `HashMap<String, String[]>`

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
