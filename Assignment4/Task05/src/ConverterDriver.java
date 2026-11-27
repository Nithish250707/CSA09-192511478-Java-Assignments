import java.awt.Window;
import java.awt.event.ActionListener;
import java.lang.reflect.Field;
import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** Drives converter frames by reflection so the converter classes stay exactly as written. */
public class ConverterDriver {
    static Object get(Object o, String f) throws Exception { Field x = o.getClass().getDeclaredField(f); x.setAccessible(true); return x.get(o); }
    static JFrame make(String cls) throws Exception {
        JFrame[] f = new JFrame[1];
        Shot.onEdt(() -> { try { f[0] = (JFrame) Class.forName(cls).getDeclaredConstructor().newInstance(); f[0].setLocation(160, 160); f[0].setVisible(true); } catch (Exception e) { throw new RuntimeException(e); } });
        return f[0];
    }
    static int listenerObjects(JFrame f) throws Exception {
        java.util.Set<Object> ids = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (String name : new String[]{"convert", "convertButton", "amount"}) {
            Object c; try { c = get(f, name); } catch (NoSuchFieldException e) { continue; }
            if (c instanceof AbstractButton b) for (ActionListener l : b.getActionListeners()) ids.add(l);
            if (c instanceof JTextField t) for (ActionListener l : t.getActionListeners()) ids.add(l);
        }
        return ids.size();
    }

    public static void main(String[] args) throws Exception {
        String mode = args[0];
        if (mode.equals("complete")) {
            JFrame f = make("Converter");
            JTextField amount = (JTextField) get(f, "amount");
            JLabel result = (JLabel) get(f, "result");
            Shot.onEdt(() -> { amount.setText("2500"); amount.postActionEvent(); });          // Enter key in the field
            Shot.onEdt(() -> System.out.println("INR 2500 -> USD : result label = '" + result.getText() + "'"));
            Shot.take(f, "screenshots/complete_valid_conversion.png");
            Shot.onEdt(() -> { amount.setText("25OO"); for (java.awt.Component c : f.getContentPane().getComponents()) if (c instanceof AbstractButton b) b.doClick(); });
            Shot.onEdt(() -> System.out.println("INR '25OO' (letter O) -> result label = '" + result.getText() + "'"));
            Shot.take(f, "screenshots/complete_invalid_amount.png");
            System.out.println("listener objects registered (button + field): " + listenerObjects(f));
            Shot.onEdt(f::dispose);
        } else {
            for (int i = 1; i < args.length; i++) {
                JFrame f = make(args[i]);
                JTextField amount = (JTextField) get(f, "amount");
                AbstractButton convert = (AbstractButton) get(f, "convert");
                JLabel result = (JLabel) get(f, "result");
                Shot.onEdt(() -> amount.setText("100"));
                if (mode.equals("v1")) {
                    Shot.onEdt(convert::doClick);
                    Shot.onEdt(() -> System.out.printf("%-12s click Convert: '%s' | Enter in field: ", args[0].equals("x") ? "" : f.getClass().getSimpleName(), result.getText()));
                    Shot.onEdt(() -> { result.setText("-"); amount.postActionEvent(); });
                    Shot.onEdt(() -> System.out.println("'" + result.getText() + "' (" + ("-".equals(result.getText()) ? "no reaction" : "converted") + "), listener objects = " + safe(f)));
                    if (i == args.length - 1) Shot.take(f, "screenshots/v1_" + f.getClass().getSimpleName() + ".png");
                } else {
                    SwingUtilities.invokeLater(amount::postActionEvent);                  // Enter key -> modal dialog
                    JDialog d = waitForDialog();
                    System.out.printf("%-12s Enter in field -> dialog '%s' shown: %s | listener objects = %d%n", f.getClass().getSimpleName(),
                            d == null ? "-" : d.getTitle(), d != null, listenerObjects(f));
                    if (d != null) { if (i == args.length - 1) Shot.take(d, "screenshots/v2_" + f.getClass().getSimpleName() + "_dialog.png"); SwingUtilities.invokeLater(d::dispose); Shot.pause(300); }
                }
                Shot.onEdt(f::dispose);
            }
        }
        System.exit(0);
    }
    static int safe(JFrame f) { try { return listenerObjects(f); } catch (Exception e) { return -1; } }
    static JDialog waitForDialog() {
        for (int k = 0; k < 40; k++) {
            for (Window w : Window.getWindows()) if (w instanceof JDialog d && d.isShowing()) return d;
            Shot.pause(100);
        }
        return null;
    }
}
