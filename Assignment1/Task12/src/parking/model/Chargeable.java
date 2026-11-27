package parking.model;

public interface Chargeable {
    double RATE_PER_KWH = 12;
    double chargingFee(int kWh);
}
