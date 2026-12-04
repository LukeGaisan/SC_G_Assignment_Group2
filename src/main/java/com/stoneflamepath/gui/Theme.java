package com.stoneflamepath.gui;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListCellRenderer;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.table.TableCellRenderer;
import java.awt.Color;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.Collections;

/**
 * The look of the application: colours, spacing and small helpers that keep
 * every screen consistent. Uses the FlatLaf look and feel.
 */
public final class Theme {

    /** Flame orange, used for primary buttons and highlights. The header is stone grey. */
    public static final Color PRIMARY = Color.decode("#E8590C");
    /** Colour for error messages. */
    public static final Color ERROR = Color.decode("#C62828");
    /** Colour for warnings and notes. */
    public static final Color WARNING = Color.decode("#9A6700");
    /** Colour for success messages. */
    public static final Color OK = Color.decode("#2E7D32");
    /** Colour for neutral progress messages. */
    public static final Color INFO = Color.DARK_GRAY;
    /** Space between components, in pixels. */
    public static final int GAP = 8;
    /** Space around the edge of a screen, in pixels. */
    public static final int PADDING = 16;

    private static final Color STONE = Color.decode("#3B3F44");
    private static final Color HEADER_SUBTITLE = Color.decode("#F5C6A5");
    private static final int CELL_PADDING = 4;
    private static final int UNLIMITED_HEIGHT = Short.MAX_VALUE;
    private static final int CORNER_ARC = 12;
    private static final int ROW_GAP = 4;
    private static final int LIST_PADDING_V = 6;
    private static final int LIST_PADDING_H = 8;
    private static final int BASE_FONT_SIZE = 14;
    private static final float TITLE_FONT_SIZE = 22f;
    private static final String BUTTON_STYLE = "background: #E8590C; hoverBackground: #F26B1D; "
            + "pressedBackground: #C94A07; foreground: #FFFFFF; font: bold; margin: 6,18,6,18";

    private Theme() {
    }

    /** Installs the look and feel. Call once, before any window is created. */
    public static void install() {
        FlatLaf.setGlobalExtraDefaults(Collections.singletonMap("@accentColor", "#E8590C"));
        FlatLightLaf.setup();
        UIManager.put("Button.arc", CORNER_ARC);
        UIManager.put("Component.arc", CORNER_ARC);
        UIManager.put("TextComponent.arc", CORNER_ARC);
        UIManager.put("defaultFont", new Font(Font.SANS_SERIF, Font.PLAIN, BASE_FONT_SIZE));
    }

    /**
     * Gives a button the filled primary style.
     *
     * @param button the button to style
     */
    public static void primaryButton(JButton button) {
        button.putClientProperty("FlatLaf.style", BUTTON_STYLE);
    }

    /** @return an empty border to put around a whole screen */
    public static Border padding() {
        return BorderFactory.createEmptyBorder(PADDING, PADDING, PADDING, PADDING);
    }

    /** @return an empty form that lines up labels and fields in two columns */
    public static JPanel newForm() {
        return new JPanel(new GridBagLayout());
    }

    /**
     * Adds a label and its field as one row of a form.
     *
     * @param form  the form made by {@link #newForm()}
     * @param row   the row number, starting at 0
     * @param label the label text, or an empty string
     * @param field the component to place next to the label
     */
    public static void addRow(JPanel form, int row, String label, JComponent field) {
        GridBagConstraints labelCell = new GridBagConstraints();
        labelCell.gridx = 0;
        labelCell.gridy = row;
        labelCell.anchor = GridBagConstraints.WEST;
        labelCell.insets = new Insets(ROW_GAP, 0, ROW_GAP, PADDING);
        form.add(new JLabel(label), labelCell);
        GridBagConstraints fieldCell = new GridBagConstraints();
        fieldCell.gridx = 1;
        fieldCell.gridy = row;
        fieldCell.weightx = 1;
        fieldCell.fill = GridBagConstraints.HORIZONTAL;
        fieldCell.insets = new Insets(ROW_GAP, 0, ROW_GAP, 0);
        form.add(field, fieldCell);
    }

    /**
     * Wraps a component so it keeps its natural size, left aligned.
     *
     * @param component the component to wrap
     * @return a panel holding the component
     */
    public static JPanel leftAligned(JComponent component) {
        JPanel wrapper = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        wrapper.add(component);
        return wrapper;
    }

    /**
     * Pins a form to the top of a padded panel so it keeps its natural height.
     *
     * @param form the form to place
     * @return a panel holding the form
     */
    public static JPanel topAligned(JPanel form) {
        JPanel wrapper = new JPanel(new java.awt.BorderLayout());
        wrapper.setBorder(padding());
        wrapper.add(form, java.awt.BorderLayout.NORTH);
        return wrapper;
    }

    /** @return a bold label for messages under a form */
    public static JLabel newStatusLabel() {
        JLabel label = new JLabel(" ");
        label.setFont(label.getFont().deriveFont(Font.BOLD));
        return label;
    }

    /**
     * Shows a message on a status label.
     *
     * @param label   the label made by {@link #newStatusLabel()}
     * @param message the text to show
     * @param colour  the text colour
     */
    public static void showStatus(JLabel label, String message, Color colour) {
        label.setForeground(colour);
        label.setText(message);
    }

    /**
     * Picks the colour for a message.
     *
     * @param failed true if the action did not go through
     * @return the error colour if failed, otherwise the success colour
     */
    public static Color colourFor(boolean failed) {
        return failed ? ERROR : OK;
    }

    /** @return a list renderer that adds space around each line */
    public static ListCellRenderer<Object> paddedRenderer() {
        return new DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value,
                                                                   int index, boolean selected, boolean focused) {
                JLabel cell = (JLabel) super.getListCellRendererComponent(
                        list, value, index, selected, focused);
                cell.setBorder(BorderFactory.createEmptyBorder(
                        LIST_PADDING_V, LIST_PADDING_H, LIST_PADDING_V, LIST_PADDING_H));
                return cell;
            }
        };
    }

    /**
     * Builds the coloured banner at the top of the window.
     *
     * @param title    the large title text
     * @param subtitle the smaller line under the title
     * @return the banner panel
     */
    public static JPanel headerPanel(String title, String subtitle) {
        JPanel header = new JPanel(new GridLayout(0, 1));
        header.setBackground(STONE);
        header.setBorder(BorderFactory.createEmptyBorder(GAP, PADDING, GAP, PADDING));
        JLabel titleLabel = new JLabel(title);
        titleLabel.setForeground(Color.WHITE);
        titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, TITLE_FONT_SIZE));
        JLabel subtitleLabel = new JLabel(subtitle);
        subtitleLabel.setForeground(HEADER_SUBTITLE);
        header.add(titleLabel);
        header.add(subtitleLabel);
        return header;
    }

    /**
     * Makes the chosen table columns wrap long text onto several lines instead of
     * cutting it off with "...". Call {@link #fitRowHeights(JTable)} after changing rows.
     *
     * @param table   the table to change
     * @param columns the column numbers that should wrap
     */
    public static void wrapColumns(JTable table, int... columns) {
        for (int column : columns) {
            table.getColumnModel().getColumn(column).setCellRenderer(new WrappingRenderer());
        }
        table.addComponentListener(new ComponentAdapter() {
            private int lastWidth;

            @Override
            public void componentResized(ComponentEvent event) {
                if (table.getWidth() != lastWidth) {
                    lastWidth = table.getWidth();
                    fitRowHeights(table);
                }
            }
        });
    }

    /**
     * Gives every row the height its wrapped text needs.
     *
     * @param table the table to adjust
     */
    public static void fitRowHeights(JTable table) {
        for (int row = 0; row < table.getRowCount(); row++) {
            int height = table.getRowHeight();
            for (int column = 0; column < table.getColumnCount(); column++) {
                java.awt.Component cell = table.prepareRenderer(table.getCellRenderer(row, column), row, column);
                height = Math.max(height, cell.getPreferredSize().height);
            }
            table.setRowHeight(row, height);
        }
    }

    /** A table cell that wraps its text over several lines. */
    private static final class WrappingRenderer extends JTextArea implements TableCellRenderer {

        WrappingRenderer() {
            setLineWrap(true);
            setWrapStyleWord(true);
            setOpaque(true);
            setBorder(BorderFactory.createEmptyBorder(CELL_PADDING, CELL_PADDING, CELL_PADDING, CELL_PADDING));
        }

        @Override
        public java.awt.Component getTableCellRendererComponent(JTable table, Object value,
                                                                boolean selected, boolean focused, int row, int column) {
            setText(value == null ? "" : value.toString());
            setFont(table.getFont());
            setBackground(selected ? table.getSelectionBackground() : table.getBackground());
            setForeground(selected ? table.getSelectionForeground() : table.getForeground());
            setSize(table.getColumnModel().getColumn(column).getWidth(), UNLIMITED_HEIGHT);
            return this;
        }
    }
}