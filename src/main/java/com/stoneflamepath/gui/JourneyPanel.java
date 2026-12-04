package com.stoneflamepath.gui;

import com.stoneflamepath.model.Journey;
import com.stoneflamepath.planning.JourneyRankingStrategy;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * View: the "Plan Journey" screen. It shows what the controller returns and
 * never talks to the model or the map service itself.
 */
public class JourneyPanel extends JPanel {

    private static final int ROW_HEIGHT = 28;
    private static final int JOURNEY_COLUMN = 1;
    private static final int DELAYS_COLUMN = 7;
    private static final int JOURNEY_COLUMN_WIDTH = 420;
    private static final int FARE_DECIMALS = 2;
    private static final String LEG_SEPARATOR = "\n";
    private static final String UNEXPECTED_ERROR = "Something went wrong. Please try again.";
    private static final String[] COLUMNS = {"#", "Journey", "Minutes", "Distance (km)", "Fare (RM)", "Transfers", "Step-free", "Delays"};

    private final PlannerController controller;
    private final Map<String, JourneyRankingStrategy> strategies = new LinkedHashMap<>();
    private final PlaceInput fromInput;
    private final PlaceInput toInput;
    private final JComboBox<String> strategyBox;
    private final JButton planButton = new JButton("Plan journey");
    private final JButton swapButton = new JButton("Swap");
    private final DefaultTableModel tableModel = new DefaultTableModel(COLUMNS, 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable resultTable = new JTable(tableModel);
    private final JLabel matchLabel = new JLabel(" ");
    private final JLabel statusLabel = Theme.newStatusLabel();

    /**
     * Creates the screen.
     *
     * @param controller the controller that does the work
     * @param options    the ranking rules the user can pick from
     */
    public JourneyPanel(PlannerController controller, List<JourneyRankingStrategy> options) {
        super(new BorderLayout(Theme.GAP, Theme.GAP));
        this.controller = controller;
        options.forEach(option -> strategies.put(option.getName(), option));
        strategyBox = new JComboBox<>(strategies.keySet().toArray(new String[0]));
        fromInput = new PlaceInput(controller.getStopNames(), "Pick a stop or type a place");
        toInput = new PlaceInput(controller.getStopNames(), "Pick a stop or type a place");
        setBorder(Theme.padding());
        setUpInputs();
        setUpTable();
        add(buildForm(), BorderLayout.NORTH);
        add(buildResults(), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);
    }

    private void setUpInputs() {
        Theme.primaryButton(planButton);
        planButton.addActionListener(event -> startPlanning());
        swapButton.addActionListener(event -> swapPlaces());
    }

    /** Reloads the suggested stop names, so stops added by staff appear. */
    public void refreshStops() {
        fromInput.setNames(controller.getStopNames());
        toInput.setNames(controller.getStopNames());
    }

    private void swapPlaces() {
        String from = fromInput.getText();
        fromInput.setText(toInput.getText());
        toInput.setText(from);
    }

    private void setUpTable() {
        resultTable.setRowHeight(ROW_HEIGHT);
        Theme.wrapColumns(resultTable, JOURNEY_COLUMN, DELAYS_COLUMN);
        resultTable.setFillsViewportHeight(true);
        resultTable.getColumnModel().getColumn(JOURNEY_COLUMN).setPreferredWidth(JOURNEY_COLUMN_WIDTH);
    }

    private JPanel buildResults() {
        JPanel results = new JPanel(new BorderLayout(Theme.GAP, Theme.GAP));
        matchLabel.setForeground(Theme.INFO);
        results.add(matchLabel, BorderLayout.NORTH);
        results.add(new JScrollPane(resultTable), BorderLayout.CENTER);
        return results;
    }

    private JPanel buildForm() {
        JPanel form = Theme.newForm();
        Theme.addRow(form, 0, "From", fromInput);
        Theme.addRow(form, 1, "To", toInput);
        Theme.addRow(form, 2, "Rank by", strategyBox);
        Theme.addRow(form, 3, "", buildButtons());
        Theme.addRow(form, 4, "", hintLabel());
        return form;
    }

    private JPanel buildButtons() {
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, 0));
        buttons.add(planButton);
        buttons.add(swapButton);
        return buttons;
    }

    private JLabel hintLabel() {
        JLabel hint = new JLabel("Pick a stop from the list, or type any place in Petaling Jaya.");
        hint.setForeground(Theme.INFO);
        return hint;
    }

    private void startPlanning() {
        if (!planButton.isEnabled()) {
            return;
        }
        String from = fromInput.getText();
        String to = toInput.getText();
        JourneyRankingStrategy strategy = strategies.get((String) strategyBox.getSelectedItem());
        planButton.setEnabled(false);
        Theme.showStatus(statusLabel, "Searching...", Theme.INFO);
        new SwingWorker<PlanResult, Void>() {
            @Override
            protected PlanResult doInBackground() {
                return controller.planJourney(from, to, strategy);
            }

            @Override
            protected void done() {
                finishPlanning(this);
            }
        }.execute();
    }

    private void finishPlanning(SwingWorker<PlanResult, Void> worker) {
        planButton.setEnabled(true);
        try {
            display(worker.get());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            Theme.showStatus(statusLabel, UNEXPECTED_ERROR, Theme.ERROR);
        } catch (ExecutionException failure) {
            Theme.showStatus(statusLabel, UNEXPECTED_ERROR, Theme.ERROR);
        }
    }

    private void display(PlanResult result) {
        showRows(result.journeys());
        matchLabel.setText(result.matchSummary().isEmpty() ? " " : result.matchSummary());
        if (result.failed()) {
            Theme.showStatus(statusLabel, result.message(), Theme.ERROR);
        } else if (!result.message().isEmpty()) {
            Theme.showStatus(statusLabel, result.message(), Theme.WARNING);
        } else {
            Theme.showStatus(statusLabel,
                    "Showing " + result.journeys().size() + " journey(s), best first.", Theme.OK);
        }
    }

    private void showRows(List<Journey> journeys) {
        tableModel.setRowCount(0);
        IntStream.range(0, journeys.size())
                .forEach(index -> tableModel.addRow(toRow(index + 1, journeys.get(index))));
        Theme.fitRowHeights(resultTable);
    }

    private Object[] toRow(int rank, Journey journey) {
        return new Object[] {
                rank,
                describe(journey),
                journey.getTotalMinutes(),
                km(controller.distanceKmOf(journey)),
                journey.getTotalFare().setScale(FARE_DECIMALS, RoundingMode.HALF_UP).toPlainString(),
                journey.getTransferCount(),
                journey.isStepFree() ? "Yes" : "No",
                delayNote(journey)
        };
    }

    private String km(double distance) {
        return String.format(Locale.ROOT, "%.1f", distance);
    }

    private String delayNote(Journey journey) {
        String note = controller.delayNoteFor(journey);
        return note.isEmpty() ? "None" : note;
    }

    private String describe(Journey journey) {
        return journey.getLegs().stream()
                .map(leg -> leg.getRoute().getName() + ": "
                        + leg.getFrom().getName() + " \u2192 " + leg.getTo().getName()
                        + " (" + km(controller.legDistanceKm(leg)) + " km)")
                .collect(Collectors.joining(LEG_SEPARATOR));
    }
}
