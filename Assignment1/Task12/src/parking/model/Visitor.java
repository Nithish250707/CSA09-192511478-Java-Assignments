package parking.model;

/** MODIFIED: visitors may now hold a one-day pass; without one they pay the full fee. */
public class Visitor extends User {
    public Visitor(String name) { super("VIS", name, null); }
    public Visitor(String name, DayPass pass) { super("VIS", name, pass); }
    // isFeeExempt(date) is now inherited from User: free only while the day pass is valid.
}
