# Task A4 – What Should Be Serialized? (K4)

> Design answer plus a supporting experiment (`v0`, `v1`, `v2`, `v2b` versions of `Hostel.java`, driven by `HostelIO.java`).

## A4.1 – Decide what to persist

The model is `Hostel` → `List<Room>` → each `Room` → `List<Resident>`. A `Resident` has `name`, `regNo`, `password` and a live `java.sql.Connection`.

| Field | Persist? | Reason |
|---|---|---|
| `Hostel.name`, `Hostel.rooms` | yes | the state the program must restore |
| `Room.number`, `Room.residents` | yes | |
| `Resident.name`, `Resident.regNo` | yes | identity and data of the resident |
| `Resident.password` | **`transient`** | a secret. Writing it to a `.ser` file stores it in a readable binary form that anyone with the file can extract. Passwords belong in the authentication system as salted hashes, never in a data dump |
| `Resident.db` (`Connection`) | **`transient`** | a *live resource* (socket, session, transaction state) that is meaningless after a restart, and `JdbcConnection` does not implement `Serializable` at all. It must be re-opened after loading |
| `Resident.room` (back-reference) | yes (or `transient` and rebuilt) | serialization handles cycles, see below |

**Evidence:** version `v0`, with `Connection` *not* transient, fails at once:

```
NotSerializableException: org.h2.jdbc.JdbcConnection
```

Version `v1` (both fields transient) writes 484 bytes and reads back as `Resident10/192511000 pwd=null db=null`. After loading, transient fields have their **default values** (`null`), so the program must reconnect, e.g. in a custom `readObject()` or a post-load `init()`.

**What happens to the object graph.** `writeObject(hostel)` serializes the *whole graph reachable* from the Hostel:

* the Hostel, its `ArrayList`, each Room, each Room's list, and each Resident;
* recursively, every non-transient, non-static field;
* each object's class description (name, `serialVersionUID`, field names and types), written once per class.

Every object is written **once**. A second reference to an object already written is stored as a *handle* (back-reference). Shared objects and cycles (`Room → Resident → Room`) are therefore preserved. Real output: `back-reference restored to the SAME Room object: true`.

Every class in the graph must be `Serializable`, otherwise `NotSerializableException` is thrown. Static fields are not written.

## A4.2 – Plan for change: adding `phone` to `Resident`

**What happens when an old file is read** depends entirely on `serialVersionUID`:

| Case | Experiment | Result |
|---|---|---|
| `serialVersionUID` **declared and unchanged** (`1L`), `phone` added (`v2`) | read the v1 file with the v2 class | **works**: `read OK … phone=null`. Serialization treats adding a field as a *compatible change*: fields present in the class but not in the stream get their default (`null`/0/false), and fields in the stream but no longer in the class are ignored |
| `serialVersionUID` **changed** to `2L` (`v2b`) | read the v1 file | **fails**: `InvalidClassException: Hostel$Resident; local class incompatible: stream classdesc serialVersionUID = 1, local class serialVersionUID = 2` |
| **No** `serialVersionUID` declared | `ObjectStreamClass.lookup(...)` on copies of the class without the declaration | the JVM *computes* one from the class structure: **−2939678687032759466** without `phone`, but **444247226457991632** with `phone`. Adding one field changes it, so an old file throws `InvalidClassException` even though the change was compatible. Different compilers can also compute different values |

**Plan:**

1. Always declare `private static final long serialVersionUID = 1L;` in every serializable class.
2. Keep the same value for compatible changes (adding fields, adding methods).
3. Initialise new fields after loading where `null` is not acceptable (a custom `readObject` that sets `phone = "unknown"`).
4. Change the value deliberately only for incompatible changes (a field's type changed, a class moved in the hierarchy), together with a migration tool.

## Alternative Concept and Complexity Analysis – CSV or JSON text instead of Java serialization

```java
// CSV (one resident per line, rooms referenced by number)
w.write("name,regNo,room\n");
for (Resident r : residents) w.write(esc(r.name) + "," + r.regNo + "," + r.room.number + "\n");
// load: read lines, split, build Residents, re-link each to its Room by number (a Map<String, Room>)

// JSON (with a library such as Jackson/Gson, or written by hand)
{ "hostel": "Ganga Hostel", "rooms": [ { "number": "G-101", "residents": [ {"name": "...", "regNo": "...", "phone": "..."} ] } ] }
```

**Measured** (`HostelIO compare`, n residents, 2-run average after warm-up):

| n | Serialized size | Serialize write / read | CSV size | CSV write / read |
|---|---|---|---|---|
| 1,000 | 39,142 B | 1.0 / 1.2 ms | 26,906 B | 0.6 / 0.4 ms |
| 10,000 | 399,142 B | 4.4 / 6.1 ms | 278,906 B | 4.3 / 2.7 ms |
| 100,000 | 4,089,142 B | 30.2 / 27.4 ms | 2,888,906 B | 13.0 / 38.2 ms |

| | Java serialization | CSV / JSON text |
|---|---|---|
| File size | O(n). About **1.4× larger** here (class descriptors, type tags, handles, and `writeUTF` length prefixes per string) | O(n). Smallest for CSV; JSON adds field names to every record (~1.5–2× CSV) |
| Time to save/load n residents | O(n), with reflection per object; similar magnitude to CSV (both ~30 ms at 100k) | O(n): string formatting and parsing; CSV write 2× faster, read similar |
| Object graph and cycles | automatic (handles) | manual: references become IDs (room number) and must be re-linked on load (an O(n) map) |
| New field added | works *only* with a fixed `serialVersionUID`; the new field is `null` | CSV: a new column at the end; old files simply lack it (treat as empty), but the header must be checked. JSON: missing keys default naturally, which is the most tolerant |
| Readability and portability | opaque binary, Java-only; a version mismatch can make old files unreadable | human-readable, editable, usable from any language or Excel |
| Security | deserializing untrusted `.ser` files is a known remote-code-execution risk | parsing text has no code-execution risk |

**Conclusion:**

* Java serialization is convenient for a quick snapshot of a complex in-memory graph.
* For long-lived data that must survive class changes (residents stored for years), use a text format (CSV for flat tables, JSON for nested structures) or a database.
* Whichever format is used, the password and the `Connection` are never persisted.
