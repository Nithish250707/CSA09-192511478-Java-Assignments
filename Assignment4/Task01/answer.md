# Task 1 – GUI Design Review: Diagnose and Repair a Poor Event-Handling Design (K4)

## Task 1.1 – Diagnose the design

The given code (`original/FeeWindow.java`) does not even compile. Real `javac` output:

* first `cannot find symbol URL / USER / PWD`;
* with those constants supplied (`original2/`), four more errors: `unreported exception SQLException` ×3 and `unreported exception InterruptedException`.

Beyond those compile errors, the design has the following deficiencies:

| # | Deficiency | What the user experiences / what can go wrong |
|---|---|---|
| 1 | **No separation of interface and logic.** Parsing, JDBC, the bank wait and console output all sit inside `actionPerformed` of the window | Nothing can be tested without clicking a window. Changing the database or the bank means editing the GUI class, and the same rules cannot be reused from a web or mobile front-end |
| 2 | **`e.getActionCommand() == "Pay"`** compares String *references*, not contents | It happens to work only while the literal "Pay" is interned on both sides. After localisation (`new Button(bundle.getString("pay"))`) or `setActionCommand(new String("Pay"))`, a Pay click falls into the `else` and **clears the form** |
| 3 | **Every other button goes to the `else` branch** | "Receipt" also clears the form, and the Receipt feature does not exist at all |
| 4 | **No validation of input.** `Double.parseDouble(amount.getText())` on empty or "abc" text | `NumberFormatException` on the event-dispatch thread: nothing happens on screen and a stack trace appears on the console. Negative amounts or 10.555 are accepted. A blank register number is stored |
| 5 | **Database work and `Thread.sleep(3000)` on the event-dispatch thread (EDT)** | The EDT also paints the window, so for 3 s or more the window **freezes**: buttons don't respond and the window does not repaint ("Not Responding"). Impatient users click Pay again, and the clicks are queued, so **duplicate payments** follow |
| 6 | **SQL built by string concatenation** | SQL injection: a register number such as `x', 0); DROP TABLE fees;--` changes the statement. Quotes in input break it, and `double` loses paisa precision |
| 7 | **No feedback to the user** – only `System.out.println("Paid")` | The user sees nothing in the window: no success, no failure, no receipt number. They cannot tell whether they were charged |
| 8 | **Connection never closed**, and `Statement` never closed | One leaked connection per payment; the database eventually refuses connections |
| 9 | **Window cannot be closed** – no `WindowListener`, and `Frame` ignores the close button by default | The user must kill the program, which can happen mid-payment |
| 10 | **Checked exceptions not handled** (`SQLException`, `InterruptedException`) | The code does not compile. Wrapping it in a blind `try/catch` would swallow failures, so the user would think they had paid |
| 11 | Components are never added to the frame and there is no layout | An empty window, even if it compiled |

## Task 1.2 – Repaired design (`src/`)

```mermaid
classDiagram
    class FeeWindow {
        <<JFrame - UI only>>
        -JTextField regNo, amount
        -JButton pay, clear, receipt
        -JLabel status
        -onPay() -onReceipt()
    }
    class FeeService {
        +validate(regNo, amountText) String
        +pay(regNo, amountText) Result
        +receipt(receiptNo) String
    }
    class BankGateway { <<interface>> +confirm(regNo, amount) boolean }
    class Result { <<record>> ok message receiptNo }
    FeeWindow --> FeeService : uses
    FeeService --> BankGateway : uses
    FeeService ..> Result
```

* **`FeeWindow`** (Swing) *only* collects input and shows results. Each button has **its own listener** (a lambda), so there is no action-command comparison. Pressing Enter in the amount field also pays.
* **`FeeService`** does validation, payment and receipts:
  * validation returns a message;
  * amounts are `BigDecimal`;
  * JDBC uses `PreparedStatement` inside try-with-resources;
  * failures are translated into a user-readable `Result`.
* **`BankGateway`** is an interface. The real bank and a test fake are interchangeable.

The rewritten event handling:

```java
pay.addActionListener(e -> onPay());
amount.addActionListener(e -> onPay());
clear.addActionListener(e -> { regNo.setText(""); amount.setText(""); status.setText("Cleared."); });
receipt.addActionListener(e -> onReceipt());

private void onPay() {
    String err = service.validate(regNo.getText(), amount.getText());   // instant, on the EDT
    if (err != null) { status.setText("Error: " + err); return; }
    pay.setEnabled(false);                                              // prevents double payment
    status.setText("Contacting bank... please wait");
    new SwingWorker<FeeService.Result, Void>() {
        protected FeeService.Result doInBackground() { return service.pay(regNo.getText(), amount.getText()); } // worker thread
        protected void done() { ...show result, enable Receipt, re-enable Pay... }                              // EDT
    }.execute();
}
```

The window uses `DISPOSE_ON_CLOSE`, so it closes properly, and every database call opens and closes its own connection.

### Evidence (real run, `output.txt` and `screenshots/`)

**Service tests run without any window:**

| Register no. | Amount | Result |
|---|---|---|
| 192511478 | 45000 | OK – Paid Rs 45000 |
| (blank) | 100 | REJECTED – Register number is required |
| 19251 | 100 | REJECTED – must be 9 digits |
| 192511478 | abc | REJECTED – Amount must be a number |
| 192511478 | −5 | REJECTED – Amount must be positive |
| 192511478 | 10.555 | REJECTED – at most 2 decimals |
| `192511478'); DROP TABLE fees;--` | 100 | REJECTED – must be 9 digits (and it would be harmless anyway, as a bound parameter) |
| 192511478 | 300000 | REJECTED – Bank declined |

Only 1 row was stored for 192511478, which is correct.

**Responsiveness:** `EDT responded 2.0 ms after Pay was clicked (bank call takes 1500 ms in the background)`. The original design would have blocked the EDT for 3,000 ms.

| Screenshot | Requirement it demonstrates |
|---|---|
| `screenshots/1_invalid_amount.png` | invalid input is rejected with a clear message in the window |
| `screenshots/2_payment_in_progress.png` | Pay disabled and "Contacting bank..." shown while the window stays live |
| `screenshots/3_payment_success.png` | success message with the receipt number; Receipt button enabled |
| `screenshots/4_receipt.png` | the Receipt button works (receipt #, reg no, amount, time) |

## Task 1.3 – Design defence (≤ 100 words)

All rules now live in `FeeService`, a plain class with no GUI dependency. Validation and payment are tested by direct method calls: eight cases ran in milliseconds without opening a window. The bank sits behind the `BankGateway` interface, so tests use a fake bank and a real database can be swapped without touching the UI. The window only wires buttons to service calls, so a layout change cannot break a business rule. Slow work runs in a `SwingWorker`, so the UI stays responsive. Each button has its own small handler, which can be changed independently. *(91 words)*

## Alternative Concept and Complexity Analysis – one listener with an if–else chain vs a listener per button

```java
// (a) one listener, k buttons:
public void actionPerformed(ActionEvent e) {
    String cmd = e.getActionCommand();
    if ("Pay".equals(cmd)) onPay();
    else if ("Clear".equals(cmd)) onClear();
    else if ("Receipt".equals(cmd)) onReceipt();
    ...                                   // up to k string comparisons
}
// (b) one listener object per button (implemented):
pay.addActionListener(e -> onPay());
// (c) Swing Action shared by a button, a menu item and a key binding:
Action payAction = new AbstractAction("Pay") { public void actionPerformed(ActionEvent e) { onPay(); } };
payButton.setAction(payAction); payMenuItem.setAction(payAction);
```

| | One listener + if–else | Listener per button / Action |
|---|---|---|
| Time to dispatch one event, k buttons | **O(k)** string comparisons in the worst case (the last branch); each `equals` is O(length of command) | **O(1)**: Swing calls the button's own listener directly |
| Space | 1 listener object | k listener objects (each a small lambda or inner-class instance, ~16–24 B): O(k) |
| Robustness | a typo or a renamed caption silently falls into the wrong branch (this is exactly how Receipt ended up clearing the form) | the compiler links each button to its method; nothing depends on captions |
| Change | every new button means editing the shared method | add one line per new button |

For k = 3 buttons the time difference is nanoseconds. The real benefit of per-button listeners is correctness and maintainability, and the cost is a few dozen bytes per button. An `Action` additionally keeps the enabled state and caption in sync between a button and a menu item.
