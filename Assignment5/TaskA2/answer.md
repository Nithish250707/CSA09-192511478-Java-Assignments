# Task A2 – Don't Read What You Don't Need (K4)

## A2.1 – Predict the cost

The program counts lines in a 50 MB attendance log with `FileInputStream.read()`, one byte at a time.

* **Number of read calls:** `read()` returns exactly one byte, so the loop calls it once per byte, plus one final call that returns −1. For 50 MB = 50 × 1,048,576 = **52,428,800 bytes**, that is **52,428,801 calls**.
* **Why it is slow:** `FileInputStream` has **no buffer**. Every `read()` is a native method that makes a **system call** (`read(fd, &b, 1)`). Each system call switches from user mode to kernel mode and back, checks the file descriptor, copies one byte from the OS page cache and returns. That overhead costs tens of nanoseconds or more per call, *regardless* of the 1 byte of useful work. The work is dominated by the 52 million transitions, not by the data, so time grows linearly: about **(file size in bytes) × (cost of one system call)**.
* **Prediction:** around 15–20 seconds for 50 MB, i.e. about 0.3 s per MB.

The supporting measurement on a 5.2 MB log (`ReadCallCounter.java`) confirms the count exactly: **5,242,917 calls** for 5,242,916 bytes (+1 for EOF), taking **1,694 ms** (≈ 0.32 µs per byte), which extrapolates to ≈ 17 s for 50 MB. B1.3 measures 1, 10 and 50 MB directly.

## A2.2 – Redesign using buffering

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

## A2.3 – When buffering gives little or no benefit

* **The program already reads large blocks.** If the code calls `read(byte[] buf)` with a 64 KB array (as above) or uses `Files.readAllBytes`, wrapping it in a `BufferedInputStream` adds a *second* copy (OS → buffer → your array) with no saving. `BufferedInputStream` even bypasses its own buffer for reads larger than it.
* **Very small files**, smaller than one buffer, need only one OS call either way.
* **Random access with long seeks** (fetching one 81-byte record from a large `RandomAccessFile`, as in Task A1) wastes the rest of every 8 KB fill.
* **Interactive or streaming input** that must be processed as soon as each byte arrives (a serial device, `System.in` from a human): the bottleneck is the source's speed, not the number of calls.

## Alternative Concept and Complexity Analysis – `Files.readAllLines()`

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
