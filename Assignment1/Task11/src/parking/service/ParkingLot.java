package parking.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import parking.model.Chargeable;
import parking.model.User;
import parking.model.Vehicle;

public class ParkingLot {
    private final String[][] slots;                          // jagged: floors may differ
    private final Map<String, ParkingTicket> active = new HashMap<>();
    private final List<ParkingTicket> closed = new ArrayList<>();
    private double collection;

    public ParkingLot(int[] slotsPerFloor) {
        if (slotsPerFloor.length == 0) throw new IllegalArgumentException("no floors");
        slots = new String[slotsPerFloor.length][];
        for (int f = 0; f < slotsPerFloor.length; f++) {
            if (slotsPerFloor[f] <= 0) throw new IllegalArgumentException("floor " + f + " has no slots");
            slots[f] = new String[slotsPerFloor[f]];
        }
    }

    public ParkingTicket enter(Vehicle v, User u, LocalDateTime at) {
        if (active.containsKey(v.getRegNo()))
            throw new ParkingException("duplicate entry: " + v.getRegNo() + " is already parked");
        for (int f = 0; f < slots.length; f++)
            for (int s = 0; s < slots[f].length; s++)
                if (slots[f][s] == null) {
                    slots[f][s] = v.getRegNo();
                    ParkingTicket t = new ParkingTicket(v, u, f, s, at);
                    active.put(v.getRegNo(), t);
                    return t;
                }
        throw new ParkingException("facility full - " + v.getRegNo() + " not admitted");
    }

    /** Closes the ticket and returns it with the fee filled in. */
    public ParkingTicket exit(String regNo, LocalDateTime at, int kWhCharged) {
        ParkingTicket t = active.get(regNo.toUpperCase());
        if (t == null) throw new ParkingException("no active ticket for " + regNo);
        if (at.isBefore(t.getEntryTime())) throw new ParkingException("exit before entry for " + regNo);
        Vehicle v = t.getVehicle();
        double parking = v.calculateFee(t.getEntryTime(), at);
        if (t.getUser().isFeeExempt(at.toLocalDate())) parking = 0;
        double charging = 0;
        if (kWhCharged > 0) {
            if (!(v instanceof Chargeable c)) throw new ParkingException(v + " cannot use a charging slot");
            charging = c.chargingFee(kWhCharged);
        }
        t.close(at, parking, charging);
        release(t.getFloor(), t.getSlot());
        active.remove(t.getVehicle().getRegNo());
        closed.add(t);
        collection += t.getTotal();
        return t;
    }

    public boolean release(int floor, int slot) {
        if (floor < 0 || floor >= slots.length || slot < 0 || slot >= slots[floor].length) return false;
        if (slots[floor][slot] == null) return false;
        slots[floor][slot] = null;
        return true;
    }

    public int occupancy() { return active.size(); }
    public int capacity() { int c = 0; for (String[] f : slots) c += f.length; return c; }
    public int floors() { return slots.length; }
    public double getCollection() { return collection; }
    public List<ParkingTicket> closedTickets() { return List.copyOf(closed); }
}
