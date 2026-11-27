package parking.model;

/** The only class allowed to change slot occupancy (same package). */
public class SlotMap {
    private final Slot[][] slots;
    public SlotMap(int[] perFloor) {
        slots = new Slot[perFloor.length][];
        for (int f = 0; f < perFloor.length; f++) {
            slots[f] = new Slot[perFloor[f]];
            for (int s = 0; s < perFloor[f]; s++) slots[f][s] = new Slot(f, s, perFloor.length, perFloor[f]);
        }
    }
    public Slot park(String regNo) {
        for (Slot[] floor : slots) for (Slot s : floor) if (s.isFree()) { s.occupy(regNo); return s; }
        return null;
    }
    public boolean leave(int floor, int slot) {
        if (floor < 0 || floor >= slots.length || slot < 0 || slot >= slots[floor].length) return false;
        Slot s = slots[floor][slot];
        if (s.isFree()) return false;
        s.free();
        return true;
    }
}
