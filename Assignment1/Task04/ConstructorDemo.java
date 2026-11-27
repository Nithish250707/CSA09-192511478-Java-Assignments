import java.time.LocalDateTime;

public class ConstructorDemo {
    public static void main(String[] args) {
        LocalDateTime t = LocalDateTime.of(2026, 11, 27, 9, 0);
        ParkingTicket a = new ParkingTicket("TN01AB1111", 0, 3, t);   // parameterised
        ParkingTicket b = new ParkingTicket("TN02CD2222", 1, 0);      // overloaded (time = now)
        ParkingTicket dup = new ParkingTicket(a);                     // copy constructor
        ParkingTicket c = ParkingTicket.issue("TN03EF3333", 2, 7, t); // static factory
        System.out.println(a);
        System.out.println("b number = " + b.getTicketNo() + ", entry time set: " + (b.getEntryTime() != null));
        System.out.println(dup);
        System.out.println(c);
        System.out.println("a == dup ? " + (a == dup) + "  (different objects on the heap)");
        System.out.println("same ticket number ? " + (a.getTicketNo() == dup.getTicketNo()));

        ParkingTicket ref = a;                    // second reference, same object
        System.out.println("ref == a ? " + (ref == a) + "  (two stack variables, one heap object)");

        try { new ParkingTicket("", 0, 0, t); }
        catch (IllegalArgumentException e) { System.out.println("Rejected by constructor: " + e.getMessage()); }

        MutableTicket m = new MutableTicket();
        m.setRegNo("TN04GH4444");                 // forgot floor, slot, time
        System.out.println("Setter-built ticket complete? " + m.isComplete() + " -> " + m);

        // Cost of creating n tickets in each style. Objects are kept in an array so that
        // the JIT cannot remove the allocation by escape analysis.
        int n = 1_000_000;
        Object[] keep = new Object[n];
        long sink = 0;
        for (int round = 0; round < 4; round++) {          // round 0 = warm-up
            long t0 = System.nanoTime();
            for (int i = 0; i < n; i++) keep[i] = new ParkingTicket("TN09ZZ0001", 1, 2, t);
            long t1 = System.nanoTime();
            for (int i = 0; i < n; i++) {
                MutableTicket x = new MutableTicket();
                x.setTicketNo(i); x.setRegNo("TN09ZZ0001"); x.setFloor(1); x.setSlot(2); x.setEntryTime(t);
                keep[i] = x;
            }
            long t2 = System.nanoTime();
            for (int i = 0; i < n; i++) keep[i] = ParkingTicket.issue("TN09ZZ0001", 1, 2, t);
            long t3 = System.nanoTime();
            sink += keep[n - 1].hashCode();
            if (round > 0)
                System.out.printf("round %d: n=%d  constructor-chain %.1f ns/obj | default+setters %.1f ns/obj | static factory %.1f ns/obj%n",
                        round, n, (t1 - t0) / (double) n, (t2 - t1) / (double) n, (t3 - t2) / (double) n);
        }
        if (sink == 0) System.out.println();
    }
}
