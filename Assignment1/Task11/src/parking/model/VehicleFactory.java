package parking.model;

/** Turns the gate's type code into an object; the only place that knows the codes. */
public final class VehicleFactory {
    private VehicleFactory() { }
    public static Vehicle create(String type, String regNo) {
        switch (type.toUpperCase()) {
            case "TWO_WHEELER": return new TwoWheeler(regNo);
            case "CAR":         return new Car(regNo);
            case "EV":          return new ElectricCar(regNo);
            default: throw new IllegalArgumentException("unknown vehicle type: " + type);
        }
    }
}
