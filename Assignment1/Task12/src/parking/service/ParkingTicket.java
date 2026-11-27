package parking.service;

import java.time.LocalDateTime;
import parking.model.User;
import parking.model.Vehicle;

public class ParkingTicket {
    private static long nextNumber = 1;
    private final long ticketNo;
    private final Vehicle vehicle;
    private final User user;
    private final int floor, slot;
    private final LocalDateTime entryTime;
    private LocalDateTime exitTime;
    private double parkingFee, chargingFee;

    ParkingTicket(Vehicle vehicle, User user, int floor, int slot, LocalDateTime entryTime) {
        this.ticketNo = nextNumber++;
        this.vehicle = vehicle; this.user = user; this.floor = floor; this.slot = slot; this.entryTime = entryTime;
    }
    void close(LocalDateTime exit, double parkingFee, double chargingFee) {
        this.exitTime = exit; this.parkingFee = parkingFee; this.chargingFee = chargingFee;
    }
    public long getTicketNo() { return ticketNo; }
    public Vehicle getVehicle() { return vehicle; }
    public User getUser() { return user; }
    public int getFloor() { return floor; }
    public int getSlot() { return slot; }
    public LocalDateTime getEntryTime() { return entryTime; }
    public LocalDateTime getExitTime() { return exitTime; }
    public double getParkingFee() { return parkingFee; }
    public double getChargingFee() { return chargingFee; }
    public double getTotal() { return parkingFee + chargingFee; }
    @Override public String toString() {
        return "Ticket#" + ticketNo + " " + vehicle + " F" + floor + "-S" + slot;
    }
}
