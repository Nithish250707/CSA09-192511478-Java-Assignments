import java.lang.ref.WeakReference;

/** Task 05 - static members, object passing and object life cycle. */
public class StaticDemo {

    /** Wrong design: counter is an instance variable of each facility. */
    static class FacilityInstanceCounter {
        private final String name;
        private long nextTicket = 1;              // one counter PER facility object
        FacilityInstanceCounter(String name) { this.name = name; }
        long issue() { return nextTicket++; }
    }

    /** Correct design: one counter for the whole campus. */
    static class Facility {
        private static long nextTicket;           // one counter for the CLASS
        private static int totalOccupancy;
        static final int MAX_FLOORS;
        static {                                  // static block: runs once when the class is loaded
            nextTicket = 1000;
            MAX_FLOORS = 5;
            System.out.println("[static block] Facility class loaded, ticket numbers start at " + nextTicket);
        }
        private final String name;
        Facility(String name) { this.name = name; }
        long issue() { totalOccupancy++; return nextTicket++; }
        void exit() { totalOccupancy--; }
        static int occupancy() { return totalOccupancy; }   // static method: needs no object
    }

    static class Ticket {
        final long no; final String regNo;
        Ticket(long no, String regNo) { this.no = no; this.regNo = regNo; }
        @Override public String toString() { return "T" + no + "(" + regNo + ")"; }
    }

    /** Object passed in: the reference is copied, so the method sees the same object. */
    static Ticket issueTicket(Facility f, String regNo) { return new Ticket(f.issue(), regNo); }

    /** Reassigning the parameter does not affect the caller (pass-by-value of the reference). */
    static void tryToReplace(Ticket t) { t = new Ticket(-1, "FAKE"); }

    public static void main(String[] args) {
        System.out.println("main started");
        FacilityInstanceCounter northI = new FacilityInstanceCounter("North");
        FacilityInstanceCounter southI = new FacilityInstanceCounter("South");
        System.out.println("Instance counter -> North: " + northI.issue() + ", " + northI.issue()
                + " | South: " + southI.issue() + ", " + southI.issue() + "   <-- DUPLICATE ticket numbers");

        Facility north = new Facility("North"), south = new Facility("South");
        Ticket a = issueTicket(north, "TN01AA0001");
        Ticket b = issueTicket(south, "TN02BB0002");
        Ticket c = issueTicket(north, "TN03CC0003");
        System.out.println("Static counter   -> " + a + " " + b + " " + c + "   <-- unique across gates");
        System.out.println("Total occupancy (static method, no object needed): " + Facility.occupancy());

        tryToReplace(a);
        System.out.println("After tryToReplace(a): a is still " + a);

        // Life cycle: when the vehicle leaves, the last strong reference is dropped
        WeakReference<Ticket> watch = new WeakReference<>(c);
        north.exit();
        c = null;                                  // ticket removed from the active list
        for (int i = 0; i < 5 && watch.get() != null; i++) { System.gc(); try { Thread.sleep(50); } catch (InterruptedException e) { } }
        System.out.println("After exit and c = null, ticket reachable? " + (watch.get() != null)
                + " (false = collected by GC)");
        System.out.println("Occupancy now: " + Facility.occupancy());
    }
}
