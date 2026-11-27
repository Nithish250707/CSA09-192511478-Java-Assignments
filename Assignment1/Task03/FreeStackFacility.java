import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Task 03 - alternative concept: a free-slot counter and a stack of free slot
 * numbers per floor, so allocate() never scans occupied slots.
 * Also benchmarks allocate() against the scanning ParkingFacility.
 */
public class FreeStackFacility {
    private final String[][] slots;
    private final int[] freeCount;
    private final Deque<Integer>[] freeStack;

    @SuppressWarnings("unchecked")
    public FreeStackFacility(int[] slotsPerFloor) {
        slots = new String[slotsPerFloor.length][];
        freeCount = new int[slotsPerFloor.length];
        freeStack = new Deque[slotsPerFloor.length];
        for (int f = 0; f < slotsPerFloor.length; f++) {
            slots[f] = new String[slotsPerFloor[f]];
            freeCount[f] = slotsPerFloor[f];
            freeStack[f] = new ArrayDeque<>();
            for (int s = slotsPerFloor[f] - 1; s >= 0; s--) freeStack[f].push(s); // lowest slot on top
        }
    }

    public int[] allocate(String vehicleNo) {
        for (int f = 0; f < slots.length; f++) {          // O(F) - skip full floors by counter
            if (freeCount[f] == 0) continue;
            int s = freeStack[f].pop();                   // O(1)
            slots[f][s] = vehicleNo;
            freeCount[f]--;
            return new int[]{f, s};
        }
        return null;
    }

    public boolean release(int floor, int slot) {
        if (floor < 0 || floor >= slots.length || slot < 0 || slot >= slots[floor].length
                || slots[floor][slot] == null) return false;
        slots[floor][slot] = null;
        freeStack[floor].push(slot);                      // O(1)
        freeCount[floor]++;
        return true;
    }

    public static void main(String[] args) {
        int[][] layouts = {{20}, {50, 50, 50}, {100, 100, 100, 100, 100}};
        int ops = 200_000;
        System.out.println("Worst case: facility full except the LAST slot; " + ops + " allocate+release pairs, avg of 5 runs");
        System.out.printf("%-22s %-16s %-16s%n", "layout", "scan (ns/op)", "free-stack (ns/op)");
        for (int[] layout : layouts) {
            int last = layout.length - 1, lastSlot = layout[last] - 1;
            ParkingFacility scan = new ParkingFacility(layout);
            FreeStackFacility stack = new FreeStackFacility(layout);
            int total = 0; for (int x : layout) total += x;
            for (int i = 0; i < total - 1; i++) { scan.allocate("V" + i); stack.allocate("V" + i); }
            double tScan = 0, tStack = 0;
            for (int run = 0; run < 6; run++) {
                long t0 = System.nanoTime();
                for (int i = 0; i < ops; i++) { scan.allocate("X"); scan.release(last, lastSlot); }
                long t1 = System.nanoTime();
                for (int i = 0; i < ops; i++) { stack.allocate("X"); stack.release(last, lastSlot); }
                long t2 = System.nanoTime();
                if (run > 0) { tScan += t1 - t0; tStack += t2 - t1; }   // run 0 = warm-up
            }
            String name = layout.length + " x " + layout[0];
            System.out.printf("%-22s %-16.1f %-16.1f%n", name, tScan / 5 / ops, tStack / 5 / ops);
        }
    }
}
