/** Prints the serialVersionUID the JVM uses for Hostel.Resident (computed when none is declared). */
public class UidPrinter {
    public static void main(String[] a) { System.out.println(java.io.ObjectStreamClass.lookup(Hostel.Resident.class).getSerialVersionUID()); }
}
