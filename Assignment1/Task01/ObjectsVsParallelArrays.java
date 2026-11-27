import java.util.Random;

/**
 * Task 01 - Alternative concept experiment.
 * Design A: each vehicle is an object (VehicleRecord[]).
 * Design B: plain parallel String arrays regNo[], type[], entryTime[].
 * Both are searched linearly by registration number; we measure the time and
 * show what "adding a new attribute" costs in each design.
 */
public class ObjectsVsParallelArrays {

    static final class VehicleRecord {
        final String regNo;
        final String type;
        final String entryTime;
        VehicleRecord(String regNo, String type, String entryTime) {
            this.regNo = regNo; this.type = type; this.entryTime = entryTime;
        }
    }

    static int findObject(VehicleRecord[] vs, String regNo) {
        for (int i = 0; i < vs.length; i++) if (vs[i].regNo.equals(regNo)) return i;
        return -1;
    }

    static int findParallel(String[] regNos, String regNo) {
        for (int i = 0; i < regNos.length; i++) if (regNos[i].equals(regNo)) return i;
        return -1;
    }

    public static void main(String[] args) {
        String[] types = {"TWO_WHEELER", "CAR", "EV"};
        int[] sizes = {1_000, 10_000, 100_000};
        int queries = 2_000;
        Random rnd = new Random(42);
        System.out.println("Linear search by regNo, " + queries + " random queries, average of 5 runs");
        System.out.printf("%-8s %-18s %-18s%n", "n", "objects (us/query)", "parallel (us/query)");
        for (int n : sizes) {
            VehicleRecord[] objs = new VehicleRecord[n];
            String[] reg = new String[n], type = new String[n], entry = new String[n];
            for (int i = 0; i < n; i++) {
                String r = String.format("TN%02dAB%04d", i % 99, i);
                String t = types[i % 3];
                String e = String.format("%02d:%02d", 6 + i % 12, i % 60);
                objs[i] = new VehicleRecord(r, t, e);
                reg[i] = r; type[i] = t; entry[i] = e;
            }
            String[] keys = new String[queries];
            for (int q = 0; q < queries; q++) keys[q] = reg[rnd.nextInt(n)];
            // warm-up
            long sink = 0;
            for (int q = 0; q < queries; q++) { sink += findObject(objs, keys[q]); sink += findParallel(reg, keys[q]); }
            double objTotal = 0, parTotal = 0;
            for (int run = 0; run < 5; run++) {
                long t0 = System.nanoTime();
                for (int q = 0; q < queries; q++) sink += findObject(objs, keys[q]);
                long t1 = System.nanoTime();
                for (int q = 0; q < queries; q++) sink += findParallel(reg, keys[q]);
                long t2 = System.nanoTime();
                objTotal += (t1 - t0); parTotal += (t2 - t1);
            }
            System.out.printf("%-8d %-18.2f %-18.2f%n", n,
                    objTotal / 5 / queries / 1000.0, parTotal / 5 / queries / 1000.0);
            if (sink == 42) System.out.println();
        }
        System.out.println();
        System.out.println("Adding a new attribute (e.g. 'ownerCategory'):");
        System.out.println("  objects : add 1 field + 1 constructor parameter to VehicleRecord; every array slot still holds 1 reference");
        System.out.println("  parallel: add a 4th array ownerCategory[], and every insert/delete/shift routine must now update 4 arrays in step");
    }
}
