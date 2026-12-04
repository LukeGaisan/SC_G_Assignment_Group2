package com.stoneflamepath.gui;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.util.ArrayList;
import java.util.List;

/**
 * A text box that suggests stop names while the user types, so nobody has to
 * remember an exact name. The user can still type any place name.
 */
public class PlaceInput extends JComboBox<String> {

    private final List<String> allNames = new ArrayList<>();
    private final JTextField editor;
    private boolean updating;

    /**
     * Creates the input.
     *
     * @param stopNames the stop names to suggest
     * @param hint      the grey example text shown while the box is empty
     */
    public PlaceInput(List<String> stopNames, String hint) {
        setEditable(true);
        editor = (JTextField) getEditor().getEditorComponent();
        editor.putClientProperty("JTextField.placeholderText", hint);
        allNames.addAll(stopNames);
        showMatches("", false);
        editor.getDocument().addDocumentListener(typingListener());
    }

    private DocumentListener typingListener() {
        return new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                onTyping();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                onTyping();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                onTyping();
            }
        };
    }

    /** @return what the user has typed or picked */
    public String getText() {
        return editor.getText();
    }

    /**
     * Replaces the text in the box.
     *
     * @param text the new text
     */
    public void setText(String text) {
        editor.setText(text);
    }

    /**
     * Replaces the suggested names, for example after staff add a stop.
     *
     * @param stopNames the new list of stop names
     */
    public void setNames(List<String> stopNames) {
        allNames.clear();
        allNames.addAll(stopNames);
        showMatches(editor.getText(), false);
    }

    private void onTyping() {
        String typed = editor.getText();
        if (updating || allNames.contains(typed)) {
            return;
        }
        SwingUtilities.invokeLater(() -> showMatches(typed, editor.hasFocus()));
    }

    private void showMatches(String typed, boolean openPopup) {
        updating = true;
        try {
            String lowerTyped = typed.toLowerCase();
            String[] matches = allNames.stream()
                    .filter(name -> name.toLowerCase().contains(lowerTyped))
                    .toArray(String[]::new);
            DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>(matches);
            model.setSelectedItem(null);
            setModel(model);
            editor.setText(typed);
            setPopupVisible(openPopup && matches.length > 0 && !allNames.contains(typed));
        } finally {
            updating = false;
        }
    }
}
