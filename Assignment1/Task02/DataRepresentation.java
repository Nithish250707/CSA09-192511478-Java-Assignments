import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * Task 02 - data types, casting risk and slot representations.
 * Reads parking durations (minutes) from standard input (input.txt) with a Scanner.
 */
public class DataRepresentation {

    static final double CAR_RATE = 30.0;          // Rs per started hour

    // WRONG 1: integer division truncates 130/60 to 2
    static double feeIntegerDivision(int minutes) { return (minutes / 60) * CAR_RATE; }

    // WRONG 2: the cast is applied after the integer division has already truncated
    static double feeLateCast(int minutes) { return (double) (minutes / 60) * CAR_RATE; }

    // WRONG 3: double division then (int) cast also truncates instead of rounding up
    static double feeTruncatingCast(int minutes) { return (int) (minutes / 60.0) * CAR_RATE; }

    // CORRECT: ceiling with integer arithmetic only, widen to double only at the end
    static double feeCorrect(int minutes) {
        int hours = (minutes + 59) / 60;          // every started hour is billed
        return hours * CAR_RATE;
    }

    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        System.out.println("Car fee at Rs 30 per started hour");
        System.out.printf("%-8s %-12s %-12s %-14s %-10s%n", "minutes", "m/60*rate", "(double)(m/60)", "(int)(m/60.0)", "correct");
        while (in.hasNextInt()) {
            int m = in.nextInt();
            System.out.printf("%-8d %-12.1f %-14.1f %-14.1f %-10.1f%n", m,
                    feeIntegerDivision(m), feeLateCast(m), feeTruncatingCast(m), feeCorrect(m));
        }

        // Precision risk of double for money
        double sum = 0;
        for (int i = 0; i < 10; i++) sum += 0.1;      // ten 10-paise top-ups
        System.out.println();
        System.out.println("0.1 added 10 times as double = " + sum + " (== 1.0 ? " + (sum == 1.0) + ")");
        long paise = 0;
        for (int i = 0; i < 10; i++) paise += 10;
        System.out.println("10 paise added 10 times as long = " + paise + " paise = Rs " + paise / 100 + "." + String.format("%02d", paise % 100));

        // Narrowing cast risk: long millisecond duration -> int
        long stayMillis = 30L * 24 * 60 * 60 * 1000;   // a 30-day stay in ms
        System.out.println("30 days in ms as long = " + stayMillis + ", cast to int = " + (int) stayMillis);

        // ---------------- Slot representation comparison ----------------
        int[] perFloor = {40, 60, 80, 100, 120};        // different number of slots per floor
        String[][] jagged = new String[perFloor.length][];
        for (int f = 0; f < perFloor.length; f++) jagged[f] = new String[perFloor[f]];

        int maxSlots = 120;                             // a flat array needs the widest floor
        String[] flatPadded = new String[perFloor.length * maxSlots];

        int[] offset = new int[perFloor.length];        // flat array with prefix offsets (no padding)
        int total = 0;
        for (int f = 0; f < perFloor.length; f++) { offset[f] = total; total += perFloor[f]; }
        String[] flatPacked = new String[total];

        List<String[]> list = new ArrayList<>();
        for (int p : perFloor) list.add(new String[p]);

        int lookups = 5_000_000;
        long sink = 0;
        for (int w = 0; w < 2; w++) {                   // run twice: 1st is warm-up
            long t0 = System.nanoTime();
            for (int i = 0; i < lookups; i++) { int f = i % 5, s = i % perFloor[f]; if (jagged[f][s] == null) sink++; }
            long t1 = System.nanoTime();
            for (int i = 0; i < lookups; i++) { int f = i % 5, s = i % perFloor[f]; if (flatPadded[f * maxSlots + s] == null) sink++; }
            long t2 = System.nanoTime();
            for (int i = 0; i < lookups; i++) { int f = i % 5, s = i % perFloor[f]; if (flatPacked[offset[f] + s] == null) sink++; }
            long t3 = System.nanoTime();
            for (int i = 0; i < lookups; i++) { int f = i % 5, s = i % perFloor[f]; if (list.get(f)[s] == null) sink++; }
            long t4 = System.nanoTime();
            if (w == 1) {
                System.out.println();
                System.out.println("Locate slot (floor, slot) " + lookups + " times, floors " + java.util.Arrays.toString(perFloor));
                System.out.printf("%-34s %8s %12s%n", "representation", "ns/op", "cells");
                System.out.printf("%-34s %8.2f %12d%n", "jagged String[f][]", (t1 - t0) / (double) lookups, total);
                System.out.printf("%-34s %8.2f %12d%n", "1-D f*maxSlots+s (padded)", (t2 - t1) / (double) lookups, flatPadded.length);
                System.out.printf("%-34s %8.2f %12d%n", "1-D offset[f]+s (packed)", (t3 - t2) / (double) lookups, flatPacked.length);
                System.out.printf("%-34s %8.2f %12d%n", "ArrayList<String[]>", (t4 - t3) / (double) lookups, total);
            }
        }
        if (sink == -1) System.out.println(sink);
    }
}
