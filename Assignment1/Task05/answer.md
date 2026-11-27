# Task 5 – Apply static Members and the Object Life Cycle (K4)

## 5.1 Where static variables are needed

| Member | static? | Why an instance variable would be wrong |
|---|---|---|
| `nextTicket` (ticket counter) | **static** | The rule is "a ticket number is never reused" *campus-wide*. An instance counter restarts at 1 for every facility object. Real output: `North: 1, 2 | South: 1, 2  <-- DUPLICATE ticket numbers`. |
| `totalOccupancy` | **static** | Security and the dashboard need one number for the whole campus, not one per gate object. |
| `MAX_FLOORS`, rates per type | `static final` | Constants are the same for every object, so storing a copy in each object wastes memory and risks inconsistent values. |
| `regNo`, `entryTime`, `slots[][]` | instance | These differ per vehicle or facility, so making them static would make all objects share one value (a serious bug). |

## 5.2 Static methods and the static block

* `static int occupancy()` uses only static data, so it can be called as `Facility.occupancy()` without any facility object.
* Static utility methods with no object state, such as `billableHours(int minutes)`, are also natural candidates.
* The **static block** runs exactly once, when the class is first loaded. It initialises the counter start value and `MAX_FLOORS`. In a real system it would load the starting ticket number from a file, so numbers carry on across restarts. The output shows it runs *after* `main started` and only when `Facility` is first used: class loading is lazy.

## 5.3 Life cycle of a `ParkingTicket` after the vehicle leaves

1. **Created** at entry by `new`, and referenced from the active-ticket map and from local variables.
2. **In use** while the vehicle is parked. At exit it is read to compute the fee.
3. **Closed:** the service removes it from the active map (or copies it into a day log for the collection report).
4. **Unreachable:** once no live reference remains (map entry removed, local variable out of scope or set to `null`), it is *eligible* for garbage collection. The JVM decides *when* to collect it; `System.gc()` is only a request.
5. **Collected:** the memory is reclaimed. Java has no destructor; `finalize()` is deprecated.

Evidence: a `WeakReference` watched ticket `c`. After `north.exit(); c = null;` and a few GC requests, `ticket reachable? false`. The object had become eligible and was collected. If the ticket is kept in the day log, it remains reachable until the end-of-day report is produced.

## 5.4 How objects are passed and returned

Java passes **the value of the reference**. `issueTicket(Facility f, String regNo)` receives a copy of the reference to the *same* facility, so `f.issue()` changes the shared counter and occupancy. The method then *returns* a reference to a new `Ticket` created on the heap. `tryToReplace(Ticket t)` reassigns its local copy `t`, which does not affect the caller: `a is still T1000(TN01AA0001)`. Methods can change an object's state through the reference, but they cannot change which object the caller's variable points to.

## Alternative Concept and Complexity Analysis – counter as an instance variable

**Case 1: instance counter, two facilities (north, south).** Each object starts at 1, so ticket 1 is issued at both gates. Looking up "ticket 1" at exit is ambiguous, and the "never reused" rule is broken (demonstrated above).

Possible solutions if the counter must stay per object:

* (a) **Prefix the number with the gate**, e.g. `N-1`, `S-1`. The ticket id becomes a composite `(facilityId, localNo)`, which is unique.
* (b) **Number ranges**: north issues 1, 3, 5, …; south issues 2, 4, 6, … (`next += k`). This works only while k is fixed.
* (c) **Inject one shared `TicketNumberGenerator` object** into both facilities. This is effectively a static counter, made explicit and testable. Its `next()` must be `synchronized` (or use `AtomicLong`) when the gates run on separate threads.

**Case 2: static counter.** One counter for the class, unique automatically.

| Design | Space for the counter with k facility objects | Space for n tickets | Uniqueness |
|---|---|---|---|
| static counter | O(1) – one `long` (8 B), regardless of k | O(n) | guaranteed |
| instance counter | O(k) – 8 B per facility | O(n) | **broken** without a prefix |
| instance counter + gate prefix | O(k) | O(n) (each ticket stores facilityId too, +4 B) | guaranteed |
| injected shared generator | O(1) generator + O(k) references | O(n) | guaranteed |

Issuing a number is O(1) in every design. **Decision:** a static counter, or a single shared generator object, is correct. A per-facility counter is only acceptable together with a facility prefix in the ticket id.
