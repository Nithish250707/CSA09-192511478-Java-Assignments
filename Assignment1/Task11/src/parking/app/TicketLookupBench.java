package parking.app;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Exit processing: find the active ticket by regNo in an array, an ArrayList and a HashMap. */
public class TicketLookupBench {
    record Ticket(long no, String regNo, LocalDateTime entry) { }

    public static void main(String[] args) {
        int[] sizes = {1_000, 10_000, 100_000};
        int q = 10_000;
        Random rnd = new Random(7);
        System.out.printf("%-8s %-16s %-16s %-16s %-14s %-14s%n", "n", "array ns/find", "ArrayList ns/find", "HashMap ns/find", "heap array KB", "heap map KB");
        for (int n : sizes) {
            Runtime rt = Runtime.getRuntime();
            Ticket[] arr = new Ticket[n];
            List<Ticket> list = new ArrayList<>();
            LocalDateTime now = LocalDateTime.of(2026, 11, 27, 9, 0);
            for (int i = 0; i < n; i++) { arr[i] = new Ticket(i, "TN" + (100000 + i), now); list.add(arr[i]); }
            System.gc(); long before = rt.totalMemory() - rt.freeMemory();
            Map<String, Ticket> map = new HashMap<>();
            for (Ticket t : arr) map.put(t.regNo(), t);
            System.gc(); long after = rt.totalMemory() - rt.freeMemory();
            String[] keys = new String[q];
            for (int i = 0; i < q; i++) keys[i] = "TN" + (100000 + rnd.nextInt(n));
            long sink = 0; double ta = 0, tl = 0, tm = 0;
            for (int r = 0; r < 4; r++) {
                long t0 = System.nanoTime();
                for (String k : keys) for (Ticket t : arr) if (t.regNo().equals(k)) { sink += t.no(); break; }
                long t1 = System.nanoTime();
                for (String k : keys) for (Ticket t : list) if (t.regNo().equals(k)) { sink += t.no(); break; }
                long t2 = System.nanoTime();
                for (String k : keys) sink += map.get(k).no();
                long t3 = System.nanoTime();
                if (r > 0) { ta += t1 - t0; tl += t2 - t1; tm += t3 - t2; }
            }
            long arrayBytes = 16 + 4L * n;   // reference array itself (compressed oops)
            System.out.printf("%-8d %-16.0f %-16.0f %-16.1f %-14d %-14d%n", n, ta / 3 / q, tl / 3 / q, tm / 3 / q,
                    arrayBytes / 1024, Math.max(0, after - before) / 1024);
            if (sink == -1) System.out.println();
        }
    }
}
