import java.time.LocalDateTime;

/** Task 04 - constructors: parameterised, overloaded, chained with this(...), and a copy constructor. */
public class ParkingTicket {
    private static long nextNumber = 1;           // shared counter (see Task 05)

    private final long ticketNo;
    private final String regNo;
    private final int floor;
    private final int slot;
    private final LocalDateTime entryTime;
    private final boolean duplicate;

    /** Full (canonical) constructor - every other constructor ends up here. */
    public ParkingTicket(String regNo, int floor, int slot, LocalDateTime entryTime) {
        this(nextNumber++, regNo, floor, slot, entryTime, false);
    }

    /** Overloaded: entry time defaults to "now". */
    public ParkingTicket(String regNo, int floor, int slot) {
        this(regNo, floor, slot, LocalDateTime.now());
    }

    /** Copy constructor: re-issue a duplicate of a lost ticket (same number, same entry time). */
    public ParkingTicket(ParkingTicket original) {
        this(original.ticketNo, original.regNo, original.floor, original.slot, original.entryTime, true);
    }

    /** Private chained target that validates once for all public constructors. */
    private ParkingTicket(long ticketNo, String regNo, int floor, int slot,
                          LocalDateTime entryTime, boolean duplicate) {
        if (regNo == null || regNo.isBlank()) throw new IllegalArgumentException("regNo required");
        if (floor < 0 || slot < 0) throw new IllegalArgumentException("invalid slot");
        if (entryTime == null) throw new IllegalArgumentException("entry time required");
        this.ticketNo = ticketNo;
        this.regNo = regNo;
        this.floor = floor;
        this.slot = slot;
        this.entryTime = entryTime;
        this.duplicate = duplicate;
    }

    /** Static factory alternative (named, can validate, can cache). */
    public static ParkingTicket issue(String regNo, int floor, int slot, LocalDateTime t) {
        return new ParkingTicket(regNo, floor, slot, t);
    }

    public long getTicketNo() { return ticketNo; }
    public String getRegNo() { return regNo; }
    public LocalDateTime getEntryTime() { return entryTime; }
    public boolean isDuplicate() { return duplicate; }

    @Override public String toString() {
        return "Ticket#" + ticketNo + "[" + regNo + " F" + floor + "-S" + slot + " " + entryTime
                + (duplicate ? " DUPLICATE" : "") + "]";
    }
}
