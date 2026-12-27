package com.kwonder.ui;

import com.formdev.flatlaf.ui.FlatRootPaneUI;
import com.formdev.flatlaf.ui.FlatTitlePane;

import javax.swing.*;
import javax.swing.plaf.ComponentUI;

public final class ThemeRootPaneUI extends FlatRootPaneUI {
    public static ComponentUI createUI(JComponent component) {
        return new ThemeRootPaneUI();
    }

    @Override
    protected FlatTitlePane createTitlePane() {
        return new ThemeTitlePane(rootPane);
    }
}
