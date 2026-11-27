import java.time.LocalDateTime;

/** Alternative: default constructor followed by setters (JavaBean style). */
public class MutableTicket {
    private long ticketNo;
    private String regNo;
    private int floor = -1, slot = -1;
    private LocalDateTime entryTime;

    public MutableTicket() { }                     // object exists but is NOT yet valid

    public void setTicketNo(long n) { ticketNo = n; }
    public void setRegNo(String r) { regNo = r; }
    public void setFloor(int f) { floor = f; }
    public void setSlot(int s) { slot = s; }
    public void setEntryTime(LocalDateTime t) { entryTime = t; }
    public boolean isComplete() { return regNo != null && floor >= 0 && slot >= 0 && entryTime != null; }
    @Override public String toString() { return "MutableTicket#" + ticketNo + "[" + regNo + " F" + floor + "-S" + slot + " " + entryTime + "]"; }
}
