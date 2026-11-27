import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.util.Optional;

public class B1Demo {
    static BusPass pass(int i) {
        return new BusPass(100000 + i, String.valueOf(192500000 + i), i % 50 == 0 ? "Kumar, R. \"Ravi\"" : "Student " + i,
                1 + i % 40, "Stop-" + i % 120, LocalDate.of(2027, 5, 31), new BigDecimal("4500.00"));
    }
    public static void main(String[] args) throws Exception {
        Path dir = Path.of("data"); Files.createDirectories(dir);
        // ---------------- B1.1 validation ----------------
        Path f = dir.resolve("passes_test.csv"); Files.deleteIfExists(f);
        BusPassFileStore store = new BusPassFileStore(f);
        store.add(pass(1)); store.add(pass(50)); store.add(pass(41));
        Files.writeString(f, "100099,192500099,Broken Line\n", StandardOpenOption.APPEND);                 // damaged: 3 fields
        Files.writeString(f, "100098,192500098,Meena,7,Stop-1,2027-05-31,FREE\n", StandardOpenOption.APPEND); // damaged: amount
        store.add(pass(81));
        System.out.println("B1.1 tests on " + f + ":");
        System.out.println("| Test | Call | Expected | Actual |");
        System.out.println("|---|---|---|---|");
        System.out.println("| normal find | find(100001) | pass 100001 Student 1 | " + store.find(100001).map(p -> "pass " + p.passId() + " " + p.name()).orElse("not found") + " |");
        System.out.println("| name with comma+quotes | find(100050) | Kumar, R. \"Ravi\" | " + store.find(100050).map(BusPass::name).orElse("not found") + " |");
        System.out.println("| non-existent ID | find(999999) | not found | " + store.find(999999).map(p -> "FOUND?!").orElse("not found") + " |");
        System.out.println("| record AFTER damaged lines | find(100081) | found | " + (store.find(100081).isPresent() ? "found" : "not found") + " |");
        System.out.println("| damaged ID itself | find(100099) | not found (skipped) | " + store.find(100099).map(p -> "FOUND?!").orElse("not found") + " |");
        System.out.println("| list route 2 | listByRoute(2) | 100001, 100041, 100081 | " + store.listByRoute(2).stream().map(p -> String.valueOf(p.passId())).toList() + " |");
        System.out.println("| missing file | find on nofile.csv | not found + warning | " + new BusPassFileStore(dir.resolve("nofile.csv")).find(1).map(p -> "?").orElse("not found") + " |");
        System.out.println("Damaged lines reported (distinct): " + store.problems().stream().distinct().toList());

        // ---------------- B1.3 buffering ----------------
        System.out.println();
        System.out.println("B1.3 line counting (ms): unbuffered read() vs BufferedInputStream(64 KB) vs byte[64 KB]");
        System.out.printf("%-8s %12s %14s %12s %10s%n", "size", "unbuffered", "buffered", "byte[]", "lines");
        String line = "2026-11-27 09:15,192511478,CSA09,PRESENT\n";
        for (int mb : new int[]{1, 10, 50}) {
            Path p = dir.resolve("attendance_" + mb + "MB.log");
            if (!Files.exists(p) || Files.size(p) < mb * 1_000_000L) {
                try (var w = Files.newBufferedWriter(p)) { long written = 0; while (written < mb * 1_048_576L) { w.write(line); written += line.length(); } }
            }
            long t0 = System.nanoTime(); long a = LineCounter.unbuffered(p);
            long t1 = System.nanoTime(); long b = LineCounter.buffered(p);
            long t2 = System.nanoTime(); long c = LineCounter.byteArray(p);
            long t3 = System.nanoTime();
            if (a != b || b != c) throw new AssertionError("counts differ");
            System.out.printf("%-8s %12.0f %14.0f %12.0f %10d%n", mb + " MB", (t1 - t0) / 1e6, (t2 - t1) / 1e6, (t3 - t2) / 1e6, a);
        }

        // ---------------- B1.4 growth ----------------
        System.out.println();
        System.out.println("B1.4 find() time as the file grows (us, mean of 20 finds after warm-up)");
        System.out.printf("%-10s %12s %16s %16s%n", "records", "file KB", "find last ID", "find missing ID");
        for (int n : new int[]{1_000, 10_000, 50_000, 100_000}) {
            Path g = dir.resolve("passes_" + n + ".csv"); Files.deleteIfExists(g);
            try (var w = Files.newBufferedWriter(g)) {
                w.write(BusPassFileStore.HEADER); w.newLine();
                for (int i = 0; i < n; i++) { BusPass p = pass(i); w.write(String.join(",", "" + p.passId(), p.regNo(), BusPassFileStore.quote(p.name()), "" + p.route(), p.stop(), p.validUntil().toString(), p.amount().toPlainString())); w.newLine(); }
            }
            BusPassFileStore s = new BusPassFileStore(g);
            for (int k = 0; k < 5; k++) s.find(100000 + n - 1);
            long t0 = System.nanoTime(); for (int k = 0; k < 20; k++) s.find(100000 + n - 1); long t1 = System.nanoTime();
            for (int k = 0; k < 20; k++) s.find(1); long t2 = System.nanoTime();
            System.out.printf("%-10d %12d %16.0f %16.0f%n", n, Files.size(g) / 1024, (t1 - t0) / 1e3 / 20, (t2 - t1) / 1e3 / 20);
        }
    }
}
