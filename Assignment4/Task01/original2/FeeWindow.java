// The junior developer's code, exactly as given in the assignment (only imports added so javac can report the real problems).
import java.awt.*;
import java.awt.event.*;
import java.sql.*;

public class FeeWindow extends Frame implements ActionListener {
static final String URL = "jdbc:h2:mem:x", USER = "sa", PWD = "";   // added ONLY so javac can get past the missing symbols
TextField regNo = new TextField(); TextField amount = new TextField();
Button pay = new Button("Pay"), clear = new Button("Clear"), receipt = new
Button("Receipt");
public void actionPerformed(ActionEvent e) {
if (e.getActionCommand() == "Pay") {
double a = Double.parseDouble(amount.getText());
Connection c = DriverManager.getConnection(URL, USER, PWD);
c.createStatement().executeUpdate("INSERT INTO fees VALUES('" + regNo.getText() +
"'," + a + ")");
Thread.sleep(3000); // wait for bank confirmation
System.out.println("Paid");
} else { regNo.setText(""); amount.setText(""); }
}
}
