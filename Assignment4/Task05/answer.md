# Task 5 – Same Screen, Different Event-Handling Styles (K5)

## Complete the Code – `complete/Converter.java` (lambda style)

```java
// TODO 1 – ONE lambda listener for both triggers
ActionListener onConvert = e -> convert();
convertButton.addActionListener(onConvert);
amount.addActionListener(onConvert);          // JTextField fires ActionEvent on Enter

// TODO 2
try {
    double inr = Double.parseDouble(amount.getText().trim());
    String cur = (String) target.getSelectedItem();
    result.setText(String.format("%.2f %s", inr * rate(cur), cur));
} catch (NumberFormatException e) {
    result.setText("Invalid amount");
}
pack();
```

`main()` and the rest of the class are unchanged. `ConverterDriver` operates the window through reflection, so the class itself is untouched. Real results:

| Input | Trigger | Result label | Screenshot |
|---|---|---|---|
| `2500` INR → USD | Enter in the amount field | `30.00 USD` (2500 × 0.012) ✔ | `screenshots/complete_valid_conversion.png` |
| `25OO` (letter O) | Convert button | `Invalid amount` ✔ | `screenshots/complete_invalid_amount.png` |

The driver also confirmed that exactly **1** listener object is shared by the button and the field.

## Task 5.1 – Four implementations (`v1/`)

All four have the same screen (amount, From/To `JComboBox`, Convert button, result label), and close with a **`WindowAdapter`** (`windowClosing → dispose()`).

| Style | Code |
|---|---|
| (a) frame implements `ActionListener` | `class ConverterA extends JFrame implements ActionListener` · `convert.addActionListener(this)` · `public void actionPerformed(ActionEvent e) { result.setText(compute()); }` |
| (b) named inner class | `class ConvertHandler implements ActionListener { … }` · `convert.addActionListener(new ConvertHandler())` |
| (c) anonymous inner class | `convert.addActionListener(new ActionListener() { public void actionPerformed(ActionEvent e) { … } })` |
| (d) lambda | `convert.addActionListener(e -> result.setText(compute()))` |

Real output: all four convert 100 INR to `1.20 USD` on a click. Pressing Enter does nothing yet (the original requirement). Each registers 1 listener object.

## Task 5.2 – Changed requirement: Enter also converts, and the result appears in a dialog (`v2/`)

All five versions (including the shared-Action alternative E) opened the **"Conversion result"** dialog when Enter was pressed in the amount field (`dialog … shown: true`). See `screenshots/v2_ConverterE_dialog.png`.

**Change effort**, measured with `diff v1/ConverterX.java v2/ConverterX.java` (lines removed + added):

| Style | Lines changed | What had to change |
|---|---|---|
| (a) frame implements | **7** | register `this` on the field too, *and* `actionPerformed` must now tell the sources apart (`e.getSource() == convert \|\| e.getSource() == amount`), because the frame is the listener for everything; add the dialog |
| (b) named inner class | **8** | keep the handler in a variable, register it twice, add the dialog. `ConverterB.this` is needed to reach the frame as the dialog parent |
| (c) anonymous inner class | **10** | the anonymous object cannot be registered twice unless it is first stored in a variable, so the whole block had to be restructured; `ConverterC.this` for the parent |
| (d) lambda | **4** | store the lambda in a variable, register it on the field, and extend its body with the dialog |

## Task 5.3 – Comparing the styles

| Criterion | (a) frame implements | (b) named inner | (c) anonymous inner | (d) lambda |
|---|---|---|---|---|
| Readability | poor once there are several sources: one `actionPerformed` holds an if-chain on `getSource()` | good: the handler has a name and its own place | handler at the point of registration, but 5 lines of boilerplate | **best**: one line beside the component it serves |
| Access to the frame's fields | direct (it *is* the frame) | direct (an inner class holds `Outer.this`) | direct, plus effectively-final locals | direct, plus effectively-final locals; `this` is the frame |
| Reuse of the handler | none: the frame is the handler for everything | **good**: `new ConvertHandler()` anywhere in the class | only if stored in a variable | only if stored in a variable (or as a method reference) |
| Ease of change (measured) | 7 lines, and a source-dispatch condition had to be added | 8 lines | 10 lines | **4 lines** |
| Hidden costs | exposes `actionPerformed` as a public method of the frame; a new button can accidentally trigger the wrong branch | one extra named class | one extra `.class` file per listener | none (a synthetic class created at runtime) |

**For a large application:**

* Use **lambdas, or method references (`this::convert`), that call small named methods** for simple per-component reactions.
* Use **`javax.swing.Action` objects** for commands that have several triggers (button + menu + shortcut) or that need enabling and disabling.

The logic itself belongs in service classes, as in Task 1. Style (a) does not scale: every new component makes the shared `actionPerformed` longer and more fragile.

## Alternative Concept and Complexity Analysis – method reference, or one shared `Action`

```java
// Method reference: same object count as a lambda, but the handler is a named, testable method
convertButton.addActionListener(this::convert);    // convert(ActionEvent) or a wrapper
amount.addActionListener(this::convert);           // NOTE: each this::convert creates a NEW listener object

// Shared Action (v2/ConverterE): one object drives every trigger
Action convertAction = new AbstractAction("Convert") { public void actionPerformed(ActionEvent e) { ... } };
convert.setAction(convertAction);                  // button
amount.setAction(convertAction);                   // Enter key
menuItem = new JMenuItem(convertAction);           // Tools ▸ Convert
menuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_K, menuShortcutMask));   // Cmd/Ctrl+K
```

| Approach | Listener objects for t triggers | Work to add trigger t + 1 | Notes |
|---|---|---|---|
| (a) frame implements | 1 (the frame) | register `this` + edit the if-chain: O(t) branches | the dispatch condition grows with t |
| (b) named inner class | 1 if stored and shared, else t | 1 line | |
| (c) anonymous inner class | 1 if stored, else t (t extra classes if written inline) | 1 line, but often a restructure | |
| (d) lambda | 1 if stored (measured: 1) | 1 line | |
| method reference `this::convert` | **t** (each evaluation creates a new object), O(t) space, ~16 B each | 1 line | cannot be removed later unless the same reference is kept |
| shared `Action` | **1** for button, field, menu item and key (measured: 1) | **1 line** (`setAction` / `new JMenuItem(action)`) | also shares the caption, icon, tooltip and **enabled state**: `convertAction.setEnabled(false)` greys out every trigger at once |

Dispatch time is O(1) per event for all of them, since Swing calls the registered listener directly; only style (a) adds O(t) source comparisons. Space is O(1)–O(t) small objects, a few bytes each, so the deciding factors are change effort and consistency. The shared `Action` scales best as triggers are added.
