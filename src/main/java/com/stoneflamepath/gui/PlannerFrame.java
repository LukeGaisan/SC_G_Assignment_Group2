package com.stoneflamepath.gui;

import com.stoneflamepath.planning.JourneyRankingStrategy;

import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;

/**
 * The main window. It shows a banner and holds the screens as tabs.
 */
public class PlannerFrame extends JFrame {

    private static final int WIDTH = 900;
    private static final int HEIGHT = 580;
    private static final int MIN_WIDTH = 700;
    private static final int MIN_HEIGHT = 450;

    /**
     * Creates the window.
     *
     * @param controller the controller shared by all screens
     * @param strategies the ranking rules offered on the journey screen
     */
    public PlannerFrame(PlannerController controller, List<JourneyRankingStrategy> strategies) {
        super("StoneFlamePath - Petaling Jaya Journey Planner");
        setLayout(new BorderLayout());
        add(Theme.headerPanel("StoneFlamePath", "Journey planner for Petaling Jaya"), BorderLayout.NORTH);
        add(buildTabs(controller, strategies), BorderLayout.CENTER);
        setSize(WIDTH, HEIGHT);
        setMinimumSize(new Dimension(MIN_WIDTH, MIN_HEIGHT));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
    }

    private JTabbedPane buildTabs(PlannerController controller, List<JourneyRankingStrategy> strategies) {
        JourneyPanel journey = new JourneyPanel(controller, strategies);
        AlertsPanel alerts = new AlertsPanel(controller);
        DelayLogPanel delayLog = new DelayLogPanel(controller);
        StaffPanel staff = new StaffPanel(controller);
        controller.subscribeToAllRoutes(delayLog);
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Plan Journey", journey);
        tabs.addTab("Delay Alerts", alerts);
        tabs.addTab("Delay Log", delayLog);
        tabs.addTab("Staff Panel", staff);
        tabs.addChangeListener(event -> {
            alerts.refreshRoutes();
            staff.refreshRoutes();
            journey.refreshStops();
        });
        return tabs;
    }
}
