package com.stoneflamepath.gui;

import com.stoneflamepath.model.Route;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;

/**
 * View: the control room screen. Staff log delays and record new stops and routes.
 */
public class StaffPanel extends JPanel {

    private static final int FIELD_COLUMNS = 24;

    private final PlannerController controller;
    private final JLabel statusLabel = Theme.newStatusLabel();
    private final JComboBox<Route> routeBox;
    private final JTextField minutesField = new JTextField(FIELD_COLUMNS);
    private final JTextField reasonField = new JTextField(FIELD_COLUMNS);
    private final JTextField stopNameField = new JTextField(FIELD_COLUMNS);
    private final JTextField latitudeField = new JTextField(FIELD_COLUMNS);
    private final JTextField longitudeField = new JTextField(FIELD_COLUMNS);
    private final JCheckBox stopStepFreeBox = new JCheckBox("Step-free access", true);
    private final JTextField routeNameField = new JTextField(FIELD_COLUMNS);
    private final JTextField routeStopsField = new JTextField(FIELD_COLUMNS);
    private final JTextField routeMinutesField = new JTextField(FIELD_COLUMNS);
    private final JTextField routeFareField = new JTextField(FIELD_COLUMNS);
    private final JCheckBox routeStepFreeBox = new JCheckBox("Step-free vehicles", true);

    /**
     * Creates the screen.
     *
     * @param controller the controller that records delays, stops and routes
     */
    public StaffPanel(PlannerController controller) {
        super(new BorderLayout(Theme.GAP, Theme.GAP));
        this.controller = controller;
        routeBox = new JComboBox<>(controller.getRoutes().toArray(new Route[0]));
        setBorder(Theme.padding());
        JTabbedPane forms = new JTabbedPane();
        forms.addTab("Log delay", Theme.topAligned(delayForm()));
        forms.addTab("Add stop", Theme.topAligned(stopForm()));
        forms.addTab("Add route", Theme.topAligned(routeForm()));
        add(forms, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);
    }

    /** Reloads the route list, so routes added here appear straight away. */
    public void refreshRoutes() {
        Route selected = (Route) routeBox.getSelectedItem();
        routeBox.setModel(new DefaultComboBoxModel<>(controller.getRoutes().toArray(new Route[0])));
        routeBox.setSelectedItem(selected);
    }

    private JPanel delayForm() {
        minutesField.putClientProperty("JTextField.placeholderText", "e.g. 10");
        reasonField.putClientProperty("JTextField.placeholderText", "e.g. Breakdown");
        JButton button = primaryButton("Log delay", this::logDelay);
        reasonField.addActionListener(event -> logDelay());
        JPanel form = Theme.newForm();
        Theme.addRow(form, 0, "Route", routeBox);
        Theme.addRow(form, 1, "Delay (minutes)", minutesField);
        Theme.addRow(form, 2, "Reason", reasonField);
        Theme.addRow(form, 3, "", Theme.leftAligned(button));
        return form;
    }

    private JPanel stopForm() {
        stopNameField.putClientProperty("JTextField.placeholderText", "e.g. Taman Medan");
        latitudeField.putClientProperty("JTextField.placeholderText", "e.g. 3.1073");
        longitudeField.putClientProperty("JTextField.placeholderText", "e.g. 101.6067");
        JPanel form = Theme.newForm();
        Theme.addRow(form, 0, "Stop name", stopNameField);
        Theme.addRow(form, 1, "Latitude", latitudeField);
        Theme.addRow(form, 2, "Longitude", longitudeField);
        Theme.addRow(form, 3, "", stopStepFreeBox);
        Theme.addRow(form, 4, "", Theme.leftAligned(primaryButton("Add stop", this::addStop)));
        return form;
    }

    private JPanel routeForm() {
        routeNameField.putClientProperty("JTextField.placeholderText", "e.g. Bus 9");
        routeStopsField.putClientProperty("JTextField.placeholderText",
                "Stop names in order, separated by commas");
        routeMinutesField.putClientProperty("JTextField.placeholderText", "e.g. 3");
        routeFareField.putClientProperty("JTextField.placeholderText", "e.g. 1.50");
        JPanel form = Theme.newForm();
        Theme.addRow(form, 0, "Route name", routeNameField);
        Theme.addRow(form, 1, "Stops", routeStopsField);
        Theme.addRow(form, 2, "Minutes between stops", routeMinutesField);
        Theme.addRow(form, 3, "Fare (RM)", routeFareField);
        Theme.addRow(form, 4, "", routeStepFreeBox);
        Theme.addRow(form, 5, "", Theme.leftAligned(primaryButton("Add route", this::addRoute)));
        return form;
    }

    private JButton primaryButton(String text, Runnable action) {
        JButton button = new JButton(text);
        Theme.primaryButton(button);
        button.addActionListener(event -> action.run());
        return button;
    }

    private void logDelay() {
        Feedback feedback = controller.logDelay(
                (Route) routeBox.getSelectedItem(), minutesField.getText(), reasonField.getText());
        show(feedback);
        if (!feedback.failed()) {
            clear(minutesField, reasonField);
        }
    }

    private void addStop() {
        Feedback feedback = controller.addStop(stopNameField.getText(), latitudeField.getText(),
                longitudeField.getText(), stopStepFreeBox.isSelected());
        show(feedback);
        if (!feedback.failed()) {
            clear(stopNameField, latitudeField, longitudeField);
        }
    }

    private void addRoute() {
        Feedback feedback = controller.addRoute(routeNameField.getText(), routeStopsField.getText(),
                routeMinutesField.getText(), routeFareField.getText(), routeStepFreeBox.isSelected());
        show(feedback);
        if (!feedback.failed()) {
            clear(routeNameField, routeStopsField, routeMinutesField, routeFareField);
            refreshRoutes();
        }
    }

    private void show(Feedback feedback) {
        Theme.showStatus(statusLabel, feedback.message(), Theme.colourFor(feedback.failed()));
    }

    private void clear(JTextField... fields) {
        for (JTextField field : fields) {
            field.setText("");
        }
    }
}