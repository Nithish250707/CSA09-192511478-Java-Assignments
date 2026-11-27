import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;

/** Usage: HostelIO write | read | compare   (compiled against v0, v1, v2 or v2b of Hostel). */
public class HostelIO {
    static Hostel build(Connection db) {
        Hostel h = new Hostel("Ganga Hostel");
        for (int r = 1; r <= 2; r++) {
            Hostel.Room room = new Hostel.Room("G-" + (100 + r));
            for (int k = 0; k < 2; k++) {
                Hostel.Resident res = new Hostel.Resident("Resident" + r + k, "19251" + r + "00" + k, "secret" + r + k, db);
                res.room = room; room.residents.add(res);
            }
            h.rooms.add(room);
        }
        return h;
    }
    public static void main(String[] args) throws Exception {
        Connection db = DriverManager.getConnection("jdbc:h2:mem:hostel");
        Path f = Path.of("data/hostel.ser"); Files.createDirectories(f.getParent());
        switch (args[0]) {
            case "write" -> {
                try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(f.toFile()))) {
                    Hostel h = build(db);
                    System.out.println("in memory before writing: " + h.rooms.get(0).residents.get(0));
                    out.writeObject(h);
                    System.out.println("wrote " + Files.size(f) + " bytes; object graph: 1 Hostel -> 2 Rooms -> 4 Residents (each Resident -> its Room)");
                } catch (NotSerializableException e) {
                    System.out.println("NotSerializableException: " + e.getMessage());
                }
            }
            case "read" -> {
                try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(f.toFile()))) {
                    Hostel h = (Hostel) in.readObject();
                    Hostel.Resident r0 = h.rooms.get(0).residents.get(0);
                    System.out.println("read OK: " + h.rooms.size() + " rooms; first resident = " + r0);
                    System.out.println("back-reference restored to the SAME Room object: " + (r0.room == h.rooms.get(0)));
                } catch (InvalidClassException e) {
                    System.out.println("InvalidClassException: " + e.getMessage());
                }
            }
            case "compare" -> compare();
        }
    }
    /** Java serialization vs CSV for n residents (size and time). */
    static void compare() throws Exception {
        System.out.printf("%-8s %12s %11s %11s %12s %11s %11s%n", "n", "ser bytes", "ser write", "ser read", "csv bytes", "csv write", "csv read");
        for (int n : new int[]{1_000, 10_000, 100_000}) {
            List<Hostel.Resident> list = new ArrayList<>();
            Hostel.Room room = new Hostel.Room("G-1");
            for (int i = 0; i < n; i++) { Hostel.Resident r = new Hostel.Resident("Resident " + i, String.valueOf(192500000 + i), "pw", null); r.room = room; list.add(r); }
            Path ser = Path.of("data/residents.ser"), csv = Path.of("data/residents.csv");
            double[] t = new double[4];
            for (int rep = 0; rep < 3; rep++) {
                long a = System.nanoTime();
                try (ObjectOutputStream o = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(ser.toFile())))) { o.writeObject(list); }
                long b = System.nanoTime();
                try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(new FileInputStream(ser.toFile())))) { in.readObject(); }
                long c = System.nanoTime();
                try (BufferedWriter w = Files.newBufferedWriter(csv)) { w.write("name,regNo,room\n"); for (Hostel.Resident r : list) { w.write(r.name + "," + r.regNo + "," + r.room.number); w.newLine(); } }
                long d = System.nanoTime();
                List<Hostel.Resident> back = new ArrayList<>();
                try (BufferedReader rd = Files.newBufferedReader(csv)) { rd.readLine(); String l; while ((l = rd.readLine()) != null) { String[] p = l.split(","); back.add(new Hostel.Resident(p[0], p[1], null, null)); } }
                long e = System.nanoTime();
                if (rep > 0) { t[0] += b - a; t[1] += c - b; t[2] += d - c; t[3] += e - d; }
            }
            System.out.printf("%-8d %12d %8.1f ms %8.1f ms %12d %8.1f ms %8.1f ms%n", n, Files.size(ser), t[0] / 2e6, t[1] / 2e6, Files.size(csv), t[2] / 2e6, t[3] / 2e6);
        }
    }
}
