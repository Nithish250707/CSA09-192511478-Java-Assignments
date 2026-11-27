import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** TODO 1 written with @Override but the name misspelled. */
public class WithOverride {
    MouseAdapter a = new MouseAdapter() {
        @Override public void mouseclicked(MouseEvent e) { }
    };
}
