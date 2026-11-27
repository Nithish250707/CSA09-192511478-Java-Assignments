package parking.model;

/** A parking slot. State can change only through validated methods. */
public class Slot {
    private final int floor;            // private: set once, validated in constructor
    private final int number;
    private String occupant;            // private: only occupy()/free() may change it

    public Slot(int floor, int number, int maxFloors, int slotsOnFloor) {
        if (floor < 0 || floor >= maxFloors) throw new IllegalArgumentException("invalid floor " + floor);
        if (number < 0 || number >= slotsOnFloor) throw new IllegalArgumentException("invalid slot " + number);
        this.floor = floor; this.number = number;
    }
    public int getFloor() { return floor; }
    public int getNumber() { return number; }
    public boolean isFree() { return occupant == null; }
    public String getOccupant() { return occupant; }

    /** package-private: only classes in parking.model (e.g. the slot map) may occupy a slot. */
    void occupy(String regNo) {
        if (!isFree()) throw new IllegalStateException("slot " + this + " already holds " + occupant);
        occupant = regNo;
    }
    void free() { occupant = null; }
    @Override public String toString() { return "F" + floor + "-S" + number; }
}
