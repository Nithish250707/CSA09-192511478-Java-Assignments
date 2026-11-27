package parking.model;

/** Duration of a stay with validating setter. */
public class Stay {
    private int minutes;
    protected String note = "";                 // protected: subclasses (e.g. ValetStay) may annotate

    public int getMinutes() { return minutes; }
    public void setMinutes(int minutes) {
        if (minutes < 0) throw new IllegalArgumentException("duration cannot be negative: " + minutes);
        if (minutes > 30 * 24 * 60) throw new IllegalArgumentException("stay longer than 30 days: " + minutes);
        this.minutes = minutes;
    }
}
