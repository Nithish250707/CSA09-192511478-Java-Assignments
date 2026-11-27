# Task 3 – From Sketch to Layout: Campus Library Search Screen (K4)

## Task 3.1 – Layout managers chosen, and why (against the resizing requirement)

The requirement: when the window is resized, the **results area must grow**, while the **search row and buttons keep their size**.

| Container | Layout manager | Justification |
|---|---|---|
| `JFrame` content pane | **BorderLayout** | NORTH and SOUTH get their *preferred height* only; CENTER receives **all** extra width and height. Putting the results in CENTER gives "results grow, others don't" with no code at all |
| `top` (title + search row) | **BorderLayout** | The title goes in NORTH and the search row in CENTER. The whole panel sits in the frame's NORTH, so its height stays fixed |
| `searchRow` | **FlowLayout(LEFT)** | Lays the text field, the category combo (the Swing equivalent of the AWT `Choice`) and the Search button out at their **preferred sizes**, left to right. Widening the window adds empty space on the right instead of stretching the button |
| `centre` | **CardLayout** | Two cards in the same space: the results list (in a `JScrollPane`) and a "No matching items" message. `cards.show()` switches between them. The card panel fills CENTER, so whichever card is visible grows |
| `bottom` (buttons + status) | **BorderLayout** | Buttons in CENTER, status message in SOUTH; it sits in the frame's SOUTH, so its height stays fixed |
| `buttonRow` | **FlowLayout(CENTER)** | Prev / Next / Reserve keep their preferred sizes and stay centred |

**GridLayout was rejected** for the button and search rows: it would stretch every cell to an equal share of the width, so the buttons would grow, which violates the requirement.

## Task 3.2 – Nested container structure

```
JFrame "Library Search"                         BorderLayout
├── NORTH  top : JPanel                         BorderLayout
│          ├── NORTH  title : JLabel (bold, centred)
│          └── CENTER searchRow : JPanel        FlowLayout(LEFT)
│                     ├── JLabel "Find:"
│                     ├── JTextField query (22 cols)
│                     ├── JComboBox category  (≈ AWT Choice)
│                     └── JButton "Search"
├── CENTER centre : JPanel                      CardLayout   ← the only region that grows
│          ├── card "results" : JScrollPane → JTextArea results
│          └── card "empty"   : JLabel "No matching items."
└── SOUTH  bottom : JPanel                      BorderLayout
           ├── CENTER buttonRow : JPanel        FlowLayout(CENTER)
           │          ├── JButton "Prev"  ├── JButton "Next"  └── JButton "Reserve"
           └── SOUTH  status : JLabel
```

## Task 3.3 – Implementation

The screen is in `src/LibrarySearch.java` (Swing). Search fills the results card, and an empty query switches to the "empty" card. Enter in the query field also searches.

## Task 3.4 – Resizing behaviour at three window sizes

Region bounds were measured programmatically in pixels (`output.txt`), and screenshots were saved at each size:

| Window | Search row | Results (centre) | Search button | Reserve button | Screenshot |
|---|---|---|---|---|---|
| 520 × 360 | 520 × **39** | 520 × 216 | 85 × 29 at (5, **59**) ⚠ | 92 × **29** | `screenshots/nested_520x360.png` |
| 760 × 520 | 760 × **39** | 760 × **376** | 85 × **29** at (457, 27) | 92 × **29** | `screenshots/nested_760x520.png` |
| 1000 × 700 | 1000 × **39** | 1000 × **556** | 85 × **29** at (457, 27) | 92 × **29** | `screenshots/nested_1000x700.png` |

* **Results area: as designed.** It grew from 216 → 376 → 556 px high and 520 → 1000 px wide. All extra space went to CENTER.
* **Buttons: as designed.** Search and Reserve stayed at 85 × 29 and 92 × 29 at every size. The button row and the status line kept their heights (only their positions moved down).
* **Search row: as designed at 760 and 1000 px, but a defect at 520 px.** The row keeps its 39 px height, but at 520 px wide the row's preferred width (~545 px) no longer fits. FlowLayout **wrapped the Search button onto a second line** (y = 59), which lies outside the 39 px the BorderLayout NORTH region gives the row. The button is clipped and **invisible**, as the 520 × 360 screenshot shows (no Search button).
* **Fix applied and verified:** `setMinimumSize(searchRow.preferredWidth + 20, 300)`. Requesting 520 × 360 afterwards gave **567 × 360**, with the Search button visible at (457, 27) (`screenshots/nested_min_size_fix.png`).
* `screenshots/nested_empty_card.png` shows the CardLayout switching to the "No matching items." card.

The screen was locked during the automated run, so the PNGs were rendered from the live component tree with `printAll()` (no OS title bar). The geometry is the real on-screen layout.

## Alternative Concept and Complexity Analysis – GridBagLayout or absolute positioning

Both alternatives are implemented in `src/AlternativeLayouts.java`:

```java
// GridBagLayout: one panel, a constraint per component; only the results cell has weight
c.gridy = 2; c.gridwidth = 6; c.weightx = 1; c.weighty = 1; c.fill = GridBagConstraints.BOTH;
p.add(new JScrollPane(results), c);        // every other cell: weightx = weighty = 0, fill = NONE

// Absolute positioning: setLayout(null) + setBounds for every component
JScrollPane sp = new JScrollPane(results); sp.setBounds(10, 65, 440, 180);
```

**Resizing behaviour at 1000 × 700:**

* **GridBagLayout** (`screenshots/gridbag_1000x700.png`) behaves correctly: the weighted results cell takes the extra space, and the other rows keep their preferred size. It is also the most flexible option (alignment across rows, column spans). The price is long, error-prone constraint code. In my version, forgetting `c.weighty = 0` on a later row made that row grow too, and the constraints object being reused is a classic source of bugs.
* **Null layout** (`screenshots/nulllayout_1000x700.png`): nothing moves or grows. The results box stays 440 × 180 in the top-left corner and the rest of the window is empty. It also breaks with a different font, look-and-feel or DPI setting (text gets clipped), and every new component means recalculating coordinates by hand.

**Measured** (20,000 × `invalidate()` + `validate()` of the whole frame at 1000 × 700, after warm-up):

| Design | Layout time per pass | Containers with children | Total components |
|---|---|---|---|
| Nested Border/Flow/Card | **2.67 µs** | 9 | 22 |
| Single GridBagLayout | 8.20 µs | 5 | 17 |
| Null layout (`setBounds`) | 2.12 µs | 4 | 16 |

| | Layout computation time | Space (container objects) |
|---|---|---|
| Nested simple layouts | O(n): each container lays out only its own children, using cheap rules (preferred sizes, one CENTER) | O(n) components + **more panels** (here 5 extra `JPanel`s) |
| GridBagLayout | O(n) cells, but each pass builds row/column min/preferred/weight arrays and distributes extra space by weight: the largest constant (3× slower here) | fewest panels; one constraints object per component |
| Null layout | O(n) with almost nothing to compute (bounds are fixed) – fastest, but nothing resizes | fewest objects |

All three take microseconds, far below one frame (16 ms), so speed is not the deciding factor. **Decision:** the nested BorderLayout/FlowLayout/CardLayout design meets the resizing requirement with the simplest code, at the cost of a few extra panel objects. GridBagLayout is kept for complex form grids. Null layout is unsuitable for a resizable window.
