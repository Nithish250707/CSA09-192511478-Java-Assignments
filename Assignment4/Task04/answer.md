# Task 4 – Event-Handling Forensics: the Drawing Pad (K4)

## Task 4.1 – Locate the defect

```java
addMouseListener(new MouseAdapter() {
    public void mouseclicked(MouseEvent e) { ... }     // lower-case 'c'
});
```

* **Why the click is never handled.** `MouseListener` declares `mouseClicked` with a **capital C**. `MouseAdapter` implements it with an *empty* body. `mouseclicked` (lower-case c) is therefore a **new, unrelated method** that nobody calls. When AWT delivers a `MOUSE_CLICKED` event, it calls `mouseClicked`, which runs the adapter's empty version. The anonymous class compiles without complaint, because adding a method is legal and an adapter does not force any method to be implemented.
* **Why the label never changes.** Even inside the misspelled method, nothing ever calls `status.setText(...)`. Only `count` is incremented. So two defects keep the label at "Clicks: 0": the handler never runs, and if it did run, it still would not update the label.

**Evidence** (`buggy/DrawPad.java`, the given code; three real `MOUSE_CLICKED` events were dispatched to the frame):

```
After 3 dispatched MOUSE_CLICKED events: count = 0, label = 'Clicks: 0'
```

## Task 4.2 – A failing interaction after the first defect is fixed

With `mouseClicked` spelled correctly and the label updated, but still drawing with `getGraphics()` (`getgraphics/DrawPad.java`):

1. Click 5 times on the pad. Five dots appear and the label shows "Clicks: 5".
2. **Minimise** the window (yellow button), then **restore** it from the Dock.
3. The label still says "Clicks: 5", but **all the dots are gone**. Dragging another window across the pad, or resizing it, erases dots in the same way.

Real run:

```
After 5 clicks: count = 5, label = 'Clicks: 5', points stored = 0 (none kept)
  windowIconified
  windowDeiconified -> the OS asks the window to repaint itself
paint() calls after minimise/restore + screenshot: 3 - each one repaints only the background, so the dots are gone
```

`screenshots/getgraphics_after_restore.png` shows the restored window: an empty pad.

**Why it happens.**

* `getGraphics()` draws **directly onto the window's current pixels, once**. The program keeps no record of what it drew.
* AWT and the OS do not keep a window's contents when it is hidden, minimised or covered. When the window must be shown again, they send a repaint request, and AWT calls **`paint(Graphics)`** to *re-create* the pixels.
* The default `paint()` only knows how to draw the background and the child components (the label), so the dots are not redrawn.

Anything that should survive must be part of the component's **state** and drawn in `paint()`.

## Task 4.3 – Repaired program (Complete the Code, `src/DrawPad.java`)

```java
// TODO 1
@Override public void mouseClicked(MouseEvent e) {
    points.add(e.getPoint());                   // 1. remember the click (state)
    status.setText("Clicks: " + points.size()); // 2. update the label
    repaint();                                  // 3. ask AWT to call paint() soon
}
// TODO 2
@Override public void paint(Graphics g) {
    for (Point p : points) g.fillOval(p.x - 3, p.y - 3, 6, 6);   // 6×6, centred on the click
}
```

The rest of the given class, including `main()`, is unchanged. `DrawPadDemo` dispatched 6 clicks, then minimised and restored the window:

| Screenshot | What it shows |
|---|---|
| `screenshots/drawpad_before_minimise.png` | 6 dots at the click positions |
| `screenshots/drawpad_after_restore.png` | the **same 6 dots** after `ICONIFIED → NORMAL`; label `'Clicks: 6'` (printed in `output.txt`) |

The screen was locked during the run, so the images were rendered by calling the frame's own `paint()` off-screen. That is the same method AWT calls after a restore, so they are a faithful test of "survives repainting". The AWT `Label` peer is not drawn by off-screen rendering, which is why its text is checked from the program output instead.

## Task 4.4 – How `@Override` would have exposed the first defect

`@Override` asks the compiler to *verify* that the method really overrides or implements a supertype method. Both variants were compiled:

| Variant | `javac` result |
|---|---|
| `@Override` **removed**, `mouseclicked` misspelled (`negative/WithoutOverride.java`) | compiles with **no error and no warning**; the bug is silent |
| `@Override` **kept**, `mouseclicked` misspelled (`negative/WithOverride.java`) | `error: method does not override or implement a method from a supertype` |

With the annotation, the misspelling becomes a **compile-time error** pointing at the exact line, so it can never reach a user. Prevention rule: always write `@Override` on every listener and adapter method, and on every overridden method, such as `paint`.

## Alternative Concept and Complexity Analysis – off-screen `BufferedImage`

```java
private final BufferedImage canvas = new BufferedImage(400, 300, BufferedImage.TYPE_INT_ARGB);
public void mouseClicked(MouseEvent e) {
    Graphics2D g = canvas.createGraphics();
    g.fillOval(e.getX() - 3, e.getY() - 3, 6, 6);   // draw ONCE into the image
    g.dispose();
    status.setText("Clicks: " + (++count));
    repaint();
}
public void paint(Graphics g) { g.drawImage(canvas, 0, 0, null); }   // copy the whole image
```

**Measured** (mean of 200 repaints after warm-up, on a 400 × 300 surface):

| n clicks | Redraw n stored points | Copy one image | Memory: point list | Memory: image |
|---|---|---|---|---|
| 100 | 95.6 µs | 57.7 µs | ~3 KB | 468 KB |
| 1,000 | 708.0 µs | 66.2 µs | ~39 KB | 468 KB |
| 10,000 | 6,948.0 µs | 102.5 µs | ~390 KB | 468 KB |
| 100,000 | **70,815.8 µs** (71 ms – slower than a 60 fps frame) | **64.8 µs** | ~3,906 KB | 468 KB |

| | Stored points + redraw | Off-screen image |
|---|---|---|
| Time per repaint | **O(n)**: grows linearly (×10 points ≈ ×10 time) | **O(W·H)**: constant for a fixed window, ≈ 60–100 µs regardless of n |
| Time per click | O(1) append | O(1) (one oval drawn into the image) |
| Space | **O(n)**: ~40 B per `Point` + list slot | **O(W·H)**: 4 B per pixel, fixed at 468 KB |
| Strengths | resolution-independent; points can be edited, undone, saved or scaled; tiny for few clicks | constant repaint time for any number of strokes |
| Weaknesses | repaint becomes visibly slow beyond ~10,000 points | resizing needs a new image; undo/redo means keeping history anyway; memory is used even for 1 click |

Break-even here is at about 100 points. Below that the point list is smaller and almost as fast; above it the image wins on repaint time. Beyond ~12,000 points the image also uses less memory. For a simple dot pad the stored-points design is fine. A painting application with thousands of strokes would use an image, often *together with* a stroke list for undo.
