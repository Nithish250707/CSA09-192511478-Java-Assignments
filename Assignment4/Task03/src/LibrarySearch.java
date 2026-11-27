import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;

/** Campus library search screen built from nested BorderLayout / FlowLayout / CardLayout panels. */
public class LibrarySearch extends JFrame {
    final JLabel title = new JLabel("Campus Library – Catalogue Search", SwingConstants.CENTER);
    final JTextField query = new JTextField(22);
    final JComboBox<String> category = new JComboBox<>(new String[]{"All", "Books", "Journals", "Theses", "E-resources"});
    final JButton search = new JButton("Search");
    final JTextArea results = new JTextArea();
    final JButton prev = new JButton("Prev"), next = new JButton("Next"), reserve = new JButton("Reserve");
    final JLabel status = new JLabel("Ready.");
    final JPanel searchRow, centre, buttonRow;
    final CardLayout cards = new CardLayout();

    public LibrarySearch() {
        super("Library Search");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));

        searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT));              // keeps preferred sizes
        searchRow.add(new JLabel("Find:")); searchRow.add(query); searchRow.add(category); searchRow.add(search);

        JPanel top = new JPanel(new BorderLayout());                           // title above search row
        top.add(title, BorderLayout.NORTH);
        top.add(searchRow, BorderLayout.CENTER);

        centre = new JPanel(cards);                                            // results card / "nothing found" card
        results.setEditable(false);
        centre.add(new JScrollPane(results), "results");
        centre.add(new JLabel("No matching items.", SwingConstants.CENTER), "empty");

        buttonRow = new JPanel(new FlowLayout(FlowLayout.CENTER));
        buttonRow.add(prev); buttonRow.add(next); buttonRow.add(reserve);
        JPanel bottom = new JPanel(new BorderLayout());                        // buttons above status
        bottom.add(buttonRow, BorderLayout.CENTER);
        bottom.add(status, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);                                          // fixed height
        add(centre, BorderLayout.CENTER);                                      // takes ALL extra space
        add(bottom, BorderLayout.SOUTH);                                       // fixed height

        search.addActionListener(e -> doSearch());
        query.addActionListener(e -> doSearch());
        setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    }

    void doSearch() {
        String q = query.getText().trim();
        if (q.isEmpty()) { cards.show(centre, "empty"); status.setText("Type something to search."); return; }
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= 12; i++) sb.append(String.format("%2d. %s – %s, Vol %d (%s)%n", i, q, "Author " + (char) ('A' + i), i, category.getSelectedItem()));
        results.setText(sb.toString());
        cards.show(centre, "results");
        status.setText("12 results for \"" + q + "\" in " + category.getSelectedItem());
    }
}
