import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Task A2 - supporting measurement: how many read calls reach the FileInputStream (i.e. the OS) per strategy. */
public class ReadCallCounter {
    /** Counts every call that reaches the underlying stream. */
    static final class Counting extends FilterInputStream {
        long calls;
        Counting(InputStream in) { super(in); }
        @Override public int read() throws IOException { calls++; return super.read(); }
        @Override public int read(byte[] b, int off, int len) throws IOException { calls++; return super.read(b, off, len); }
    }

    public static void main(String[] args) throws IOException {
        Path dir = Path.of("data"); Files.createDirectories(dir);
        Path log = dir.resolve("attendance_5MB.log");
        StringBuilder sb = new StringBuilder();
        int lines = 0;
        while (sb.length() < 5 * 1024 * 1024) { sb.append(String.format("2026-11-%02d 09:%02d,1925%05d,CSA09,PRESENT%n", 1 + lines % 28, lines % 60, lines % 100000)); lines++; }
        Files.writeString(log, sb);
        long size = Files.size(log);
        System.out.printf("File: %d bytes, %d lines%n%n", size, lines);

        // 1. unbuffered: one read() per byte
        try (Counting c = new Counting(new FileInputStream(log.toFile()))) {
            long t0 = System.nanoTime(); int b, n = 0;
            while ((b = c.read()) != -1) if (b == '\n') n++;
            System.out.printf("FileInputStream.read() per byte : %,10d calls to the file stream, %d lines, %6.0f ms%n", c.calls, n, (System.nanoTime() - t0) / 1e6);
        }
        // 2. BufferedInputStream (default 8 KB) - we still call read() per byte, but on the buffer
        try (Counting c = new Counting(new FileInputStream(log.toFile())); InputStream in = new BufferedInputStream(c)) {
            long t0 = System.nanoTime(); int b, n = 0;
            while ((b = in.read()) != -1) if (b == '\n') n++;
            System.out.printf("BufferedInputStream (8 KB)      : %,10d calls to the file stream, %d lines, %6.0f ms%n", c.calls, n, (System.nanoTime() - t0) / 1e6);
        }
        // 3. own byte[] buffer of 64 KB
        try (Counting c = new Counting(new FileInputStream(log.toFile()))) {
            long t0 = System.nanoTime(); byte[] buf = new byte[64 * 1024]; int r, n = 0;
            while ((r = c.read(buf, 0, buf.length)) != -1) for (int i = 0; i < r; i++) if (buf[i] == '\n') n++;
            System.out.printf("byte[64 KB] read(buf)           : %,10d calls to the file stream, %d lines, %6.0f ms%n", c.calls, n, (System.nanoTime() - t0) / 1e6);
        }
        // 4. Files.readAllLines - whole file in memory
        com.sun.management.ThreadMXBean mx = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        long a0 = mx.getCurrentThreadAllocatedBytes(), t0 = System.nanoTime();
        List<String> all = Files.readAllLines(log);
        System.out.printf("Files.readAllLines              : %d lines, %6.0f ms, %.1f MB allocated for a %.1f MB file%n",
                all.size(), (System.nanoTime() - t0) / 1e6, (mx.getCurrentThreadAllocatedBytes() - a0) / 1e6, size / 1e6);
    }
}
