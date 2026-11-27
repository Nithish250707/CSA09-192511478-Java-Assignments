import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** As the assignment asks: @Override removed and the name misspelled. */
public class WithoutOverride {
    MouseAdapter a = new MouseAdapter() {
        public void mouseclicked(MouseEvent e) { }
    };
}
