import javax.swing.*;
import javax.swing.event.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.io.PrintWriter;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;

public class ResearchDBApp extends JFrame {
    private static final String DB_HOST = "sql12.freesqldatabase.com";
    private static final String DB_NAME = "sql12804455";
    private static final String DB_USER = "sql12804455";
    private static final String DB_PASS = "Dm7Y1aSjDe";
    private static final String DB_URL = "jdbc:mysql://" + DB_HOST + ":3306/" + DB_NAME +
            "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";

    private JComboBox<String> tableListBox;
    private JTable resultTable;
    private JTextArea queryArea;
    private JLabel statusLabel, timeLabel;
    private JTextField searchField;
    private JButton addBtn, deleteBtn, exportBtn, refreshTablesBtn, runQueryBtn, erBtn;
    private JComboBox<String> categoryBox, commandBox;

    private Connection conn;
    private boolean programmaticUpdate = false;
    private Map<String, String> pkCache = new HashMap<>();

    public ResearchDBApp() {
        setTitle("Research Management System — Final");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 700);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Color.white);

        Font ui = new Font("Segoe UI", Font.PLAIN, 13);
        UIManager.put("Label.font", ui);
        UIManager.put("Button.font", ui);
        UIManager.put("ComboBox.font", ui);
        UIManager.put("TextArea.font", ui);
        UIManager.put("Table.font", ui);

        buildMenuBar();
        buildTopPanel();
        buildCenterPanel();
        buildBottomPanel();

        connectDB();
        setVisible(true);
    }

    private void buildMenuBar() {
        JMenuBar mb = new JMenuBar();
        JMenu file = new JMenu("File");
        JMenuItem refreshConn = new JMenuItem("Refresh Connection");
        refreshConn.addActionListener(e -> reconnectDB());
        JMenuItem exit = new JMenuItem("Exit");
        exit.addActionListener(e -> System.exit(0));
        file.add(refreshConn);
        file.addSeparator();
        file.add(exit);

        JMenu view = new JMenu("View");
        JMenuItem er = new JMenuItem("Show ER Diagram");
        er.addActionListener(a -> showERDiagram());
        view.add(er);

        JMenu help = new JMenu("Help");
        JMenuItem about = new JMenuItem("About");
        about.addActionListener(a -> showAbout());
        help.add(about);

        mb.add(file);
        mb.add(view);
        mb.add(help);
        setJMenuBar(mb);
    }

    private void buildTopPanel() {
        JPanel topContainer = new JPanel();
        topContainer.setLayout(new BoxLayout(topContainer, BoxLayout.Y_AXIS));
        topContainer.setBackground(new Color(250, 250, 250));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row1.setBackground(new Color(250, 250, 250));

        row1.add(new JLabel("Tables:"));
        tableListBox = new JComboBox<>();
        tableListBox.setPreferredSize(new Dimension(220, 26));
        tableListBox.addActionListener(e -> {
            if (tableListBox.getSelectedItem() != null) loadTable((String) tableListBox.getSelectedItem());
        });
        row1.add(tableListBox);

        addBtn = new JButton("Add Row");
        addBtn.addActionListener(e -> showAddRowDialog());
        row1.add(addBtn);

        deleteBtn = new JButton("Delete Selected");
        deleteBtn.addActionListener(e -> deleteSelectedRow());
        row1.add(deleteBtn);

        exportBtn = new JButton("Export CSV");
        exportBtn.addActionListener(e -> exportTableToCSV());
        row1.add(exportBtn);

        refreshTablesBtn = new JButton("Refresh Tables");
        refreshTablesBtn.addActionListener(e -> populateTableList());
        row1.add(refreshTablesBtn);

        row1.add(new JLabel("    Search:"));
        searchField = new JTextField(12);
        row1.add(searchField);
        JButton searchBtn = new JButton("Search");
        searchBtn.addActionListener(e -> searchInTable(searchField.getText()));
        row1.add(searchBtn);

        erBtn = new JButton("ER Diagram");
        erBtn.addActionListener(a -> showERDiagram());
        row1.add(erBtn);

        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT));
        row2.setBackground(new Color(250, 250, 250));

        row2.add(new JLabel("Query Category:"));
        categoryBox = new JComboBox<>(new String[]{"JOIN Queries", "AGGREGATE Queries", "SUBQUERY Queries"});
        categoryBox.setPreferredSize(new Dimension(170, 26));
        categoryBox.addActionListener(e -> populateCommandBox());
        row2.add(categoryBox);

        row2.add(new JLabel("  Command:"));
        commandBox = new JComboBox<>();
        commandBox.setPreferredSize(new Dimension(500, 26));
        row2.add(commandBox);

        runQueryBtn = new JButton("Run Selected");
        runQueryBtn.addActionListener(e -> runSelectedDropdownQuery());
        row2.add(runQueryBtn);

        topContainer.add(row1);
        topContainer.add(row2);

        add(topContainer, BorderLayout.NORTH);
    }

    private void buildCenterPanel() {
        resultTable = new JTable();
        resultTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        JScrollPane sp = new JScrollPane(resultTable);
        add(sp, BorderLayout.CENTER);
    }

    private void buildBottomPanel() {
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(new Color(245, 245, 245));

        queryArea = new JTextArea(5, 100);
        queryArea.setLineWrap(true);
        JScrollPane qs = new JScrollPane(queryArea);

        JPanel statusP = new JPanel(new FlowLayout(FlowLayout.LEFT));
        statusP.setBackground(new Color(245, 245, 245));
        statusLabel = new JLabel("Status: Disconnected ❌");
        timeLabel = new JLabel("Last Refresh: -");
        statusP.add(statusLabel);
        statusP.add(new JLabel("   "));
        statusP.add(timeLabel);

        bottom.add(qs, BorderLayout.CENTER);
        bottom.add(statusP, BorderLayout.SOUTH);

        add(bottom, BorderLayout.SOUTH);
    }

    private void connectDB() {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
            updateStatus(true);
            System.out.println("Connected to DB: " + DB_URL);
            populateTableList();
            populateCommandBox();
        } catch (Exception e) {
            updateStatus(false);
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Connection Failed: " + e.getMessage());
        }
    }

    private void reconnectDB() {
        try {
            if (conn != null && !conn.isClosed()) conn.close();
            pkCache.clear();
            connectDB();
            JOptionPane.showMessageDialog(this, "Connection refreshed.");
        } catch (SQLException e) {
            updateStatus(false);
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Reconnect failed: " + e.getMessage());
        }
    }

    private void updateStatus(boolean connected) {
        String now = new SimpleDateFormat("HH:mm:ss").format(new java.util.Date());
        statusLabel.setText("Status: " + (connected ? "Connected ✅" : "Disconnected ❌"));
        timeLabel.setText("Last Refresh: " + now);
    }

    private void populateTableList() {
        if (conn == null) return;
        try {
            tableListBox.removeAllItems();
            DatabaseMetaData md = conn.getMetaData();
            try (ResultSet rs = md.getTables(null, null, "%", new String[]{"TABLE"})) {
                List<String> names = new ArrayList<>();
                while (rs.next()) names.add(rs.getString("TABLE_NAME"));
                Collections.sort(names);
                for (String t : names) tableListBox.addItem(t);
            }
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Failed to fetch tables: " + e.getMessage());
        }
    }

    private void loadTable(String tableName) {
        if (conn == null) { JOptionPane.showMessageDialog(this, "No DB connection."); return; }
        queryArea.setText("SELECT * FROM " + tableName + " LIMIT 1000;");
        String sql = "SELECT * FROM `" + tableName + "` LIMIT 1000";
        try (Statement st = conn.createStatement(ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_READ_ONLY);
             ResultSet rs = st.executeQuery(sql)) {
            DefaultTableModel model = buildTableModel(rs);
            programmaticUpdate = true;
            resultTable.setModel(model);
            programmaticUpdate = false;
            model.addTableModelListener(evt -> {
                if (programmaticUpdate) return;
                if (evt.getType() == TableModelEvent.UPDATE) {
                    int row = evt.getFirstRow();
                    int col = evt.getColumn();
                    if (row < 0 || col < 0) return;
                    try {
                        Object newVal = model.getValueAt(row, col);
                        String colName = model.getColumnName(col);
                        Object pkVal = getPrimaryKeyValueForRow(tableName, model, row);
                        String pkCol = getPrimaryKeyColumn(tableName);
                        if (pkCol != null && pkVal != null) {
                            String upd = "UPDATE `" + tableName + "` SET `" + colName + "` = ? WHERE `" + pkCol + "` = ?";
                            try (PreparedStatement ps = conn.prepareStatement(upd)) {
                                ps.setObject(1, newVal);
                                ps.setObject(2, pkVal);
                                int c = ps.executeUpdate();
                                if (c == 0) JOptionPane.showMessageDialog(this, "Update affected 0 rows (PK may be changed).");
                            }
                        } else {
                            JOptionPane.showMessageDialog(this, "Primary key not found; cannot update.");
                        }
                    } catch (Exception ex) {
                        ex.printStackTrace();
                        JOptionPane.showMessageDialog(this, "Update error: " + ex.getMessage());
                    }
                }
            });
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Load table failed: " + e.getMessage());
        }
    }

    private static DefaultTableModel buildTableModel(ResultSet rs) throws SQLException {
        ResultSetMetaData md = rs.getMetaData();
        Vector<String> cols = new Vector<>();
        int ccount = md.getColumnCount();
        for (int i = 1; i <= ccount; i++) cols.add(md.getColumnName(i));
        Vector<Vector<Object>> data = new Vector<>();
        while (rs.next()) {
            Vector<Object> row = new Vector<>();
            for (int i = 1; i <= ccount; i++) row.add(rs.getObject(i));
            data.add(row);
        }
        return new DefaultTableModel(data, cols) {
            @Override
            public boolean isCellEditable(int row, int column) { return true; }
        };
    }

    private String getPrimaryKeyColumn(String table) {
        if (table == null) return null;
        if (pkCache.containsKey(table)) return pkCache.get(table);
        try {
            DatabaseMetaData md = conn.getMetaData();
            try (ResultSet pk = md.getPrimaryKeys(null, null, table)) {
                if (pk.next()) {
                    String col = pk.getString("COLUMN_NAME");
                    pkCache.put(table, col);
                    return col;
                }
            }
        } catch (SQLException e) { e.printStackTrace(); }
        pkCache.put(table, null);
        return null;
    }

    private Object getPrimaryKeyValueForRow(String table, DefaultTableModel model, int row) {
        String pk = getPrimaryKeyColumn(table);
        if (pk == null) return null;
        for (int c = 0; c < model.getColumnCount(); c++) {
            if (model.getColumnName(c).equalsIgnoreCase(pk)) return model.getValueAt(row, c);
        }
        return null;
    }

    private void showAddRowDialog() {
        String table = (String) tableListBox.getSelectedItem();
        if (table == null) { JOptionPane.showMessageDialog(this, "Select a table."); return; }
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM `" + table + "` LIMIT 1")) {
            ResultSetMetaData md = rs.getMetaData();
            int cols = md.getColumnCount();
            List<String> autoInc = detectAutoIncrementColumns(table);

            JPanel p = new JPanel(new GridLayout(cols, 2, 6, 6));
            JTextField[] fields = new JTextField[cols];
            String[] colNames = new String[cols];
            boolean[] isAuto = new boolean[cols];

            for (int i = 1; i <= cols; i++) {
                String col = md.getColumnName(i);
                colNames[i - 1] = col;
                isAuto[i - 1] = autoInc.contains(col);
                p.add(new JLabel(col + (isAuto[i - 1] ? " (auto)" : "")));
                fields[i - 1] = new JTextField();
                if (isAuto[i - 1]) fields[i - 1].setEditable(false);
                p.add(fields[i - 1]);
            }
            int res = JOptionPane.showConfirmDialog(this, new JScrollPane(p), "Add row to " + table, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (res == JOptionPane.OK_OPTION) {
                StringBuilder sbCols = new StringBuilder();
                StringBuilder sbVals = new StringBuilder();
                List<Object> values = new ArrayList<>();
                for (int i = 0; i < cols; i++) {
                    if (isAuto[i]) continue;
                    if (sbCols.length() > 0) { sbCols.append(", "); sbVals.append(", "); }
                    sbCols.append("`").append(colNames[i]).append("`");
                    sbVals.append("?");
                    String txt = fields[i].getText().trim();
                    values.add(txt.isEmpty() ? null : txt);
                }
                String ins = "INSERT INTO `" + table + "` (" + sbCols.toString() + ") VALUES (" + sbVals.toString() + ")";
                try (PreparedStatement ps = conn.prepareStatement(ins)) {
                    for (int i = 0; i < values.size(); i++) ps.setObject(i + 1, values.get(i));
                    int rc = ps.executeUpdate();
                    JOptionPane.showMessageDialog(this, "Inserted rows: " + rc);
                    loadTable(table);
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Insert failed: " + e.getMessage());
        }
    }

    private List<String> detectAutoIncrementColumns(String table) {
        List<String> list = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND EXTRA LIKE '%auto_increment%'")) {
            ps.setString(1, table);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(rs.getString(1));
            }
        } catch (SQLException ignored) { }
        return list;
    }

    private void deleteSelectedRow() {
        String table = (String) tableListBox.getSelectedItem();
        if (table == null) return;
        int sel = resultTable.getSelectedRow();
        if (sel == -1) { JOptionPane.showMessageDialog(this, "Select row first."); return; }
        DefaultTableModel model = (DefaultTableModel) resultTable.getModel();
        Object pkVal = getPrimaryKeyValueForRow(table, model, sel);
        String pkCol = getPrimaryKeyColumn(table);
        if (pkCol == null || pkVal == null) { JOptionPane.showMessageDialog(this, "Cannot determine primary key."); return; }
        int conf = JOptionPane.showConfirmDialog(this, "Delete selected row?", "Confirm", JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;
        String del = "DELETE FROM `" + table + "` WHERE `" + pkCol + "` = ?";
        try (PreparedStatement ps = conn.prepareStatement(del)) {
            ps.setObject(1, pkVal);
            int rc = ps.executeUpdate();
            JOptionPane.showMessageDialog(this, "Deleted: " + rc);
            loadTable(table);
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Delete failed: " + e.getMessage());
        }
    }

    private void searchInTable(String keyword) {
        String table = (String) tableListBox.getSelectedItem();
        if (table == null) { JOptionPane.showMessageDialog(this, "Select table."); return; }
        if (keyword == null || keyword.trim().isEmpty()) { loadTable(table); return; }
        try {
            String concat = getConcatStringForAllCols(table);
            String safe = keyword.replace("'", "''");
            String sql = "SELECT * FROM `" + table + "` WHERE CONCAT_WS('|', " + concat + ") LIKE ? LIMIT 1000";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, "%" + safe + "%");
                try (ResultSet rs = ps.executeQuery()) {
                    DefaultTableModel model = buildTableModel(rs);
                    programmaticUpdate = true;
                    resultTable.setModel(model);
                    programmaticUpdate = false;
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Search failed: " + e.getMessage());
        }
    }

    private String getConcatStringForAllCols(String table) throws SQLException {
        StringBuilder sb = new StringBuilder();
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM `" + table + "` LIMIT 1")) {
            ResultSetMetaData md = rs.getMetaData();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                if (i > 1) sb.append(", ");
                sb.append("`").append(md.getColumnName(i)).append("`");
            }
        }
        return sb.toString();
    }

    private void exportTableToCSV() {
        String table = (String) tableListBox.getSelectedItem();
        if (table == null) { JOptionPane.showMessageDialog(this, "Select table."); return; }
        JFileChooser fc = new JFileChooser();
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        java.io.File f = fc.getSelectedFile();
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM `" + table + "`");
             PrintWriter pw = new PrintWriter(f)) {
            ResultSetMetaData md = rs.getMetaData();
            int cols = md.getColumnCount();
            for (int i = 1; i <= cols; i++) {
                if (i > 1) pw.print(",");
                pw.print(md.getColumnName(i));
            }
            pw.println();
            while (rs.next()) {
                for (int i = 1; i <= cols; i++) {
                    if (i > 1) pw.print(",");
                    Object v = rs.getObject(i);
                    pw.print(v == null ? "" : v.toString().replace(",", " "));
                }
                pw.println();
            }
            JOptionPane.showMessageDialog(this, "Exported to " + f.getAbsolutePath());
        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Export failed: " + e.getMessage());
        }
    }

    private void showERDiagram() {
        String[] tryPaths = {"src/er.jpg", "er.jpg"};
        ImageIcon icon = null;
        for (String p : tryPaths) {
            java.io.File f = new java.io.File(p);
            if (f.exists()) {
                icon = new ImageIcon(p);
                break;
            }
        }
        if (icon == null) {
            JOptionPane.showMessageDialog(this, "ER diagram not found (place er.png in src/ or project root).");
            return;
        }
        JLabel pic = new JLabel(icon);
        JScrollPane sp = new JScrollPane(pic);
        sp.setPreferredSize(new Dimension(900, 600));
        JOptionPane.showMessageDialog(this, sp, "ER Diagram", JOptionPane.PLAIN_MESSAGE);
    }

    private void showAbout() {
        String msg = "Research Paper Database System — Final\n\nTeam:\n• Ragini Pawar\n• Nikhil Shah\n• Sachi Dhoka\n• Shaktisingh S\n• Sanat Sanjeev\n\nDB: " + DB_HOST + " / " + DB_NAME;
        JOptionPane.showMessageDialog(this, msg, "About", JOptionPane.INFORMATION_MESSAGE);
    }

    private void populateCommandBox() {
        commandBox.removeAllItems();
        String cat = (String) categoryBox.getSelectedItem();
        if (cat == null) return;
        List<String> items = switch (cat) {
            case "JOIN Queries" -> joinQueries();
            case "AGGREGATE Queries" -> aggregateQueries();
            case "SUBQUERY Queries" -> subQueries();
            default -> List.of();
        };
        for (String s : items) commandBox.addItem(s);
    }

    private List<String> joinQueries() {
        return List.of(
            "INNER JOIN: Papers with Primary Author",
            "INNER JOIN: Papers with Presentation & Conference",
            "LEFT JOIN: Researchers and their Papers (include researchers without papers)",
            "LEFT JOIN: Papers and Reviews (include papers without reviews)",
            "RIGHT JOIN: Reviews with Reviewers (include reviewers without reviews)",
            "SELF JOIN: Researchers who share same institute (self-join)",
            "MULTI TABLE: Paper + Researcher + Conference + Version",
            "NATURAL JOIN (simulated): Papers NATURAL JOIN keywords (if applicable)",
            "CROSS JOIN: All Papers x Conferences (mapping)",
            "JOIN + AGGREGATE: Papers with count of reviews"
        );
    }

    private List<String> aggregateQueries() {
        return List.of(
            "COUNT: Total papers",
            "COUNT per researcher: Papers per Researcher",
            "AVG review score per paper",
            "MAX review score per conference",
            "MIN review score per reviewer",
            "SUM: total citations per paper (if citations table exists)",
            "GROUP BY year: Papers per year",
            "HAVING: Researchers with > 2 papers",
            "Top 5 papers by avg review",
            "Distinct count: distinct keywords used"
        );
    }

    private List<String> subQueries() {
        return List.of(
            "Subquery IN: Papers written by researchers in Institute X",
            "Subquery EXISTS: Papers that have at least one review",
            "Nested: Researchers with max paper count",
            "Correlated: Papers with average review > overall avg",
            "Subquery with NOT IN: Papers without reviews",
            "Subquery select top reviewer (highest avg score)",
            "Subquery date filter: Papers after 2020 with reviews",
            "Subquery to find co-authors (via contributions)",
            "Subquery: Conferences that hosted > 10 papers",
            "Subquery: Papers cited more than average"
        );
    }



    private void runSelectedDropdownQuery() {
        String sel = (String) commandBox.getSelectedItem();
        if (sel == null) { JOptionPane.showMessageDialog(this, "Select a command."); return; }
        String sql = mapCommandToSQL(sel);
        if (sql == null || sql.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No sample SQL available for this command. You can write custom SQL in the editor.");
            return;
        }
        queryArea.setText(sql);
        executeSQLFromQueryArea();
    }

    private String mapCommandToSQL(String commandName) {
        switch (commandName) {
            case "INNER JOIN: Papers with Primary Author":
                return "SELECT p.paper_id, p.title, r.researcher_id, r.name AS primary_author " +
                        "FROM papers p INNER JOIN researchers r ON p.primary_author_id = r.researcher_id LIMIT 200;";
            case "INNER JOIN: Papers with Presentation & Conference":
                return "SELECT p.paper_id, p.title, c.conf_id, c.name AS conference_name, c.year " +
                        "FROM papers p JOIN presentations pr ON p.paper_id = pr.paper_id " +
                        "JOIN conferences c ON pr.conf_id = c.conf_id LIMIT 200;";
            case "LEFT JOIN: Researchers and their Papers (include researchers without papers)":
                return "SELECT r.researcher_id, r.name, p.paper_id, p.title FROM researchers r LEFT JOIN contributions c ON r.researcher_id = c.researcher_id LEFT JOIN papers p ON c.paper_id = p.paper_id LIMIT 300;";
            case "LEFT JOIN: Papers and Reviews (include papers without reviews)":
                return "SELECT p.paper_id, p.title, rv.review_id, rv.score FROM papers p LEFT JOIN reviews rv ON p.paper_id = rv.paper_id LIMIT 500;";
            case "RIGHT JOIN: Reviews with Reviewers (include reviewers without reviews)":
                return "SELECT rv.review_id, rv.score, rw.reviewer_id, rw.name FROM reviews rv RIGHT JOIN reviewers rw ON rv.reviewer_id = rw.reviewer_id LIMIT 300;";
            case "SELF JOIN: Researchers who share same institute (self-join)":
                return "SELECT a.researcher_id AS r1, a.name AS name1, b.researcher_id AS r2, b.name AS name2, a.inst_id FROM researchers a JOIN researchers b ON a.inst_id = b.inst_id AND a.researcher_id <> b.researcher_id LIMIT 200;";
            case "MULTI TABLE: Paper + Researcher + Conference + Version":
                return "SELECT p.paper_id, p.title, r.name AS author, v.version_no, c.name AS conference FROM papers p JOIN versions v ON p.paper_id = v.paper_id JOIN contributions cc ON p.paper_id = cc.paper_id JOIN researchers r ON cc.researcher_id = r.researcher_id JOIN presentations pr ON p.paper_id = pr.paper_id JOIN conferences c ON pr.conf_id = c.conf_id LIMIT 200;";
            case "NATURAL JOIN (simulated): Papers NATURAL JOIN keywords (if applicable)":
                return "SELECT p.paper_id, p.title, k.keyword_name FROM papers p JOIN paper_keywords pk ON p.paper_id = pk.paper_id JOIN keywords k ON pk.keyword_id = k.keyword_id LIMIT 300;";
            case "CROSS JOIN: All Papers x Conferences (mapping)":
                return "SELECT p.paper_id, p.title, c.conf_id, c.name FROM papers p CROSS JOIN conferences c LIMIT 500;";
            case "JOIN + AGGREGATE: Papers with count of reviews":
                return "SELECT p.paper_id, p.title, COUNT(rv.review_id) AS review_count FROM papers p LEFT JOIN reviews rv ON p.paper_id = rv.paper_id GROUP BY p.paper_id, p.title ORDER BY review_count DESC LIMIT 200;";

            case "COUNT: Total papers":
                return "SELECT COUNT(*) AS total_papers FROM papers;";
            case "COUNT per researcher: Papers per Researcher":
                return "SELECT r.researcher_id, r.name, COUNT(c.paper_id) AS papers_count FROM researchers r LEFT JOIN contributions c ON r.researcher_id = c.researcher_id GROUP BY r.researcher_id, r.name ORDER BY papers_count DESC LIMIT 200;";
            case "AVG review score per paper":
                return "SELECT p.paper_id, p.title, AVG(rv.score) AS avg_score FROM papers p JOIN reviews rv ON p.paper_id = rv.paper_id GROUP BY p.paper_id, p.title ORDER BY avg_score DESC LIMIT 200;";
            case "MAX review score per conference":
                return "SELECT c.conf_id, c.name, MAX(rv.score) AS max_score FROM conferences c JOIN presentations pr ON c.conf_id = pr.conf_id JOIN papers p ON pr.paper_id = p.paper_id JOIN reviews rv ON p.paper_id = rv.paper_id GROUP BY c.conf_id, c.name ORDER BY max_score DESC LIMIT 200;";
            case "MIN review score per reviewer":
                return "SELECT rw.reviewer_id, rw.name, MIN(rv.score) AS min_score FROM reviewers rw JOIN reviews rv ON rw.reviewer_id = rv.reviewer_id GROUP BY rw.reviewer_id, rw.name LIMIT 200;";
            case "SUM: total citations per paper (if citations table exists)":
                return "SELECT p.paper_id, p.title, SUM(cit.count) AS total_citations FROM papers p LEFT JOIN citations cit ON p.paper_id = cit.cited_paper_id GROUP BY p.paper_id, p.title ORDER BY total_citations DESC LIMIT 200;";
            case "GROUP BY year: Papers per year":
                return "SELECT p.year, COUNT(*) AS papers FROM papers p GROUP BY p.year ORDER BY p.year DESC;";
            case "HAVING: Researchers with > 2 papers":
                return "SELECT r.researcher_id, r.name, COUNT(c.paper_id) AS pc FROM researchers r JOIN contributions c ON r.researcher_id = c.researcher_id GROUP BY r.researcher_id, r.name HAVING pc > 2;";
            case "Top 5 papers by avg review":
                return "SELECT p.paper_id, p.title, AVG(rv.score) AS avg_score FROM papers p JOIN reviews rv ON p.paper_id = rv.paper_id GROUP BY p.paper_id, p.title ORDER BY avg_score DESC LIMIT 5;";
            case "Distinct count: distinct keywords used":
                return "SELECT COUNT(DISTINCT keyword_id) AS distinct_keywords FROM paper_keywords;";

            case "Subquery IN: Papers written by researchers in Institute X":
                return "SELECT * FROM papers WHERE primary_author_id IN (SELECT researcher_id FROM researchers WHERE inst_id = 1) LIMIT 200;";
            case "Subquery EXISTS: Papers that have at least one review":
                return "SELECT p.* FROM papers p WHERE EXISTS (SELECT 1 FROM reviews rv WHERE rv.paper_id = p.paper_id) LIMIT 200;";
            case "Nested: Researchers with max paper count":
                return "SELECT name FROM researchers WHERE researcher_id IN (SELECT researcher_id FROM contributions GROUP BY researcher_id HAVING COUNT(*) = (SELECT MAX(cnt) FROM (SELECT COUNT(*) AS cnt FROM contributions GROUP BY researcher_id) AS t));";
            case "Correlated: Papers with average review > overall avg":
                return "SELECT p.paper_id, p.title FROM papers p WHERE (SELECT AVG(rv.score) FROM reviews rv WHERE rv.paper_id = p.paper_id) > (SELECT AVG(score) FROM reviews);";
            case "Subquery with NOT IN: Papers without reviews":
                return "SELECT * FROM papers WHERE paper_id NOT IN (SELECT DISTINCT paper_id FROM reviews) LIMIT 200;";
            case "Subquery select top reviewer (highest avg score)":
                return "SELECT reviewer_id, name FROM reviewers WHERE reviewer_id = (SELECT reviewer_id FROM (SELECT reviewer_id, AVG(score) AS avg_s FROM reviews GROUP BY reviewer_id ORDER BY avg_s DESC LIMIT 1) t);";
            case "Subquery date filter: Papers after 2020 with reviews":
                return "SELECT p.* FROM papers p WHERE p.year > 2020 AND EXISTS (SELECT 1 FROM reviews rv WHERE rv.paper_id = p.paper_id) LIMIT 200;";
            case "Subquery to find co-authors (via contributions)":
                return "SELECT DISTINCT r2.researcher_id, r2.name FROM contributions c1 JOIN contributions c2 ON c1.paper_id = c2.paper_id JOIN researchers r2 ON c2.researcher_id = r2.researcher_id WHERE c1.researcher_id = 1 AND c2.researcher_id <> 1;";
            case "Subquery: Conferences that hosted > 10 papers":
                return "SELECT conf_id, name FROM conferences WHERE conf_id IN (SELECT conf_id FROM presentations GROUP BY conf_id HAVING COUNT(*) > 10);";
            case "Subquery: Papers cited more than average":
                return "SELECT p.paper_id, p.title FROM papers p WHERE (SELECT COUNT(*) FROM citations c WHERE c.cited_paper_id = p.paper_id) > (SELECT AVG(cnt) FROM (SELECT COUNT(*) AS cnt FROM citations GROUP BY cited_paper_id) t);";
            default:
                return "";
        }
    }

    private void executeSQLFromQueryArea() {
        String sql = queryArea.getText().trim();
        if (sql.isEmpty()) { JOptionPane.showMessageDialog(this, "Write or select a SQL first."); return; }
        try {
            if (sql.toLowerCase().startsWith("select") || sql.toLowerCase().startsWith("with")) {
                try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
                    DefaultTableModel model = buildTableModel(rs);
                    programmaticUpdate = true;
                    resultTable.setModel(model);
                    programmaticUpdate = false;
                }
            } else {
                try (Statement st = conn.createStatement()) {
                    int rc = st.executeUpdate(sql);
                    JOptionPane.showMessageDialog(this, "Statement executed. Rows affected: " + rc);
                    populateTableList();
                    if (tableListBox.getSelectedItem() != null) loadTable((String) tableListBox.getSelectedItem());
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "SQL Error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(ResearchDBApp::new);
    }
}