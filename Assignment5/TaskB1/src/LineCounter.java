import java.io.BufferedInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;

/** Task A2 design, implemented: unbuffered vs buffered line counting. */
public class LineCounter {
    public static long unbuffered(Path p) throws IOException {
        long lines = 0;
        try (InputStream in = new FileInputStream(p.toFile())) { int b; while ((b = in.read()) != -1) if (b == '\n') lines++; }
        return lines;
    }
    public static long buffered(Path p) throws IOException {
        long lines = 0;
        try (InputStream in = new BufferedInputStream(new FileInputStream(p.toFile()), 64 * 1024)) { int b; while ((b = in.read()) != -1) if (b == '\n') lines++; }
        return lines;
    }
    public static long byteArray(Path p) throws IOException {
        long lines = 0; byte[] buf = new byte[64 * 1024];
        try (InputStream in = new FileInputStream(p.toFile())) { int n; while ((n = in.read(buf)) != -1) for (int i = 0; i < n; i++) if (buf[i] == '\n') lines++; }
        return lines;
    }
}
