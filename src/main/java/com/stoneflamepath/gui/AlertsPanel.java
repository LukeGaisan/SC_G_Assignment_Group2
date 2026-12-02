package com.stoneflamepath.gui;

import com.stoneflamepath.alerts.DelayObserver;
import com.stoneflamepath.model.Disruption;
import com.stoneflamepath.model.Route;

import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.Set;

/**
 * View: the "Delay Alerts" screen. It is also an Observer: once a passenger
 * subscribes to a route, every delay logged on that route appears in the list.
 */
public class AlertsPanel extends JPanel implements DelayObserver {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final PlannerController controller;
    private final JComboBox<Route> routeBox;
    private final JButton subscribeButton = new JButton("Subscribe");
    private final DefaultListModel<String> alerts = new DefaultListModel<>();
    private final Set<String> subscribedRouteIds = new HashSet<>();
    private final JLabel statusLabel = Theme.newStatusLabel();

    /**
     * Creates the screen.
     *
     * @param controller the controller that signs the passenger up
     */
    public AlertsPanel(PlannerController controller) {
        super(new BorderLayout(Theme.GAP, Theme.GAP));
        this.controller = controller;
        routeBox = new JComboBox<>(controller.getRoutes().toArray(new Route[0]));
        setBorder(Theme.padding());
        Theme.primaryButton(subscribeButton);
        subscribeButton.addActionListener(event -> subscribe());
        JList<String> alertList = new JList<>(alerts);
        alertList.setCellRenderer(Theme.paddedRenderer());
        add(buildTopBar(), BorderLayout.NORTH);
        add(new JScrollPane(alertList), BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);
    }

    @Override
    public void onDelay(Disruption disruption) {
        String line = disruption.getReportedAt().format(TIME_FORMAT) + "   "
                + disruption.getRoute().getName() + " is running "
                + disruption.getDelayMinutes() + " min late: " + disruption.getReason();
        SwingUtilities.invokeLater(() -> alerts.add(0, line));
    }

    /** Reloads the route list, so routes added by staff appear. */
    public void refreshRoutes() {
        Route selected = (Route) routeBox.getSelectedItem();
        routeBox.setModel(new DefaultComboBoxModel<>(controller.getRoutes().toArray(new Route[0])));
        routeBox.setSelectedItem(selected);
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, Theme.GAP, Theme.GAP));
        bar.add(new JLabel("Follow route"));
        bar.add(routeBox);
        bar.add(subscribeButton);
        return bar;
    }

    private void subscribe() {
        Route route = (Route) routeBox.getSelectedItem();
        if (route != null && !subscribedRouteIds.add(route.getRouteId())) {
            Theme.showStatus(statusLabel, "You are already subscribed to " + route.getName() + ".",
                    Theme.WARNING);
            return;
        }
        Feedback feedback = controller.subscribe(route, this);
        Theme.showStatus(statusLabel, feedback.message(), Theme.colourFor(feedback.failed()));
    }
}
