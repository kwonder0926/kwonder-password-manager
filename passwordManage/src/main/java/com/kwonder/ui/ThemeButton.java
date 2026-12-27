package com.kwonder.ui;

import javax.swing.*;

public final class ThemeButton extends JButton {
    public static final String ROLE_PROPERTY = "btnRole";
    public static final String PRIMARY = "primary";
    public static final String DANGER = "danger";
    public static final String STANDARD = "standard";

    public ThemeButton(String text) {
        this(text, STANDARD);
    }

    public ThemeButton(String text, String role) {
        super(text);
        setRole(role);
        FontManager.applyFont(this, FontManager.Role.BODY);
    }

    public void setRole(String role) {
        putClientProperty(ROLE_PROPERTY,
                role == null || role.isBlank() ? STANDARD : role);
        repaint();
    }

    @Override
    public void updateUI() {
        setUI(new ThemeButtonUI());
    }
}
