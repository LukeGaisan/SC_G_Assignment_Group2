package com.stoneflamepath.gui;

import com.stoneflamepath.alerts.DelayObserver;
import com.stoneflamepath.model.Disruption;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * View: the delay log for transport planners. It is an Observer of every route,
 * so each delay that staff log appears here straight away.
 */
public class DelayLogPanel extends JPanel implements DelayObserver {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
    private static final int ROW_HEIGHT = 28;
    private static final int REASON_COLUMN = 3;
    private static final String[] COLUMNS = {"Time", "Route", "Delay (min)", "Reason"};

    private final PlannerController controller;
    private final DefaultTableModel tableModel = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(tableModel);
    private final JLabel summaryLabel = Theme.newStatusLabel();

    /**
     * Creates the screen.
     *
     * @param controller the controller that holds the delay log
     */
    public DelayLogPanel(PlannerController controller) {
        super(new BorderLayout(Theme.GAP, Theme.GAP));
        this.controller = controller;
        table.setRowHeight(ROW_HEIGHT);
        Theme.wrapColumns(table, REASON_COLUMN);
        table.setFillsViewportHeight(true);
        setBorder(Theme.padding());
        add(summaryLabel, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        reload();
    }

    @Override
    public void onDelay(Disruption disruption) {
        SwingUtilities.invokeLater(this::reload);
    }

    private void reload() {
        List<Disruption> log = controller.getDelayLog();
        tableModel.setRowCount(0);
        for (int i = log.size() - 1; i >= 0; i--) {
            tableModel.addRow(toRow(log.get(i)));
        }
        Theme.fitRowHeights(table);
        Theme.showStatus(summaryLabel, log.size() + " delay(s) logged, "
                + controller.getTotalDelayMinutes() + " minutes in total.", Theme.INFO);
    }

    private Object[] toRow(Disruption delay) {
        return new Object[] {
                delay.getReportedAt().format(TIME_FORMAT),
                delay.getRoute().getName(),
                delay.getDelayMinutes(),
                delay.getReason()
        };
    }
}
