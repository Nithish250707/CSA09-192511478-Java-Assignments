import parking.model.Slot;

/** Deliberately illegal: proves the access modifiers are enforced by the compiler. */
public class BadAccess {
    void hack(Slot s) {
        s.occupant = "FAKE";        // private field
        s.occupy("FAKE");           // package-private method, other package
    }
}
