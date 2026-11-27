import java.io.Serializable;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.List;

/** Version 0: the Connection field is NOT transient. */
public class Hostel implements Serializable {
    private static final long serialVersionUID = 1L;
    final String name; final List<Room> rooms = new ArrayList<>();
    Hostel(String name) { this.name = name; }

    static class Room implements Serializable {
        private static final long serialVersionUID = 1L;
        final String number; final List<Resident> residents = new ArrayList<>();
        Room(String n) { number = n; }
    }
    static class Resident implements Serializable {
        private static final long serialVersionUID = 1L;
        final String name; final String regNo;
        transient String password;               // secret: never written to disk
        Connection db;                           // v0 MISTAKE: not transient
        Room room;                                // back-reference: creates a cycle in the graph
        Resident(String name, String regNo, String password, Connection db) { this.name = name; this.regNo = regNo; this.password = password; this.db = db; }
        @Override public String toString() { return name + "/" + regNo + " pwd=" + password + " db=" + (db == null ? "null" : "open") ; }
    }
}
