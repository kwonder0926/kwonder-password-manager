package com.kwonder.theme;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

public final class DialogScrim {
    private DialogScrim() {
    }

    public static void install(JDialog dialog) {
        Window owner = dialog.getOwner();
        if (!(owner instanceof JFrame frame)) {
            return;
        }
        JComponent scrim = new JComponent() {
            @Override protected void paintComponent(Graphics graphics) {
                graphics.setColor(ThemeManager.currentTheme() == ThemeType.APPLE_LIQUID_GLASS
                        ? new Color(0xF1, 0xF5, 0xF9, 115)
                        : new Color(0, 0, 0, 89));
                graphics.fillRect(0, 0, getWidth(), getHeight());
            }
        };
        scrim.setOpaque(false);
        scrim.setVisible(false);
        frame.getGlassPane().setVisible(false);
        frame.setGlassPane(scrim);
        dialog.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowOpened(java.awt.event.WindowEvent e) {
                scrim.setVisible(true);
            }

            @Override public void windowClosed(java.awt.event.WindowEvent e) {
                scrim.setVisible(false);
            }

            @Override public void windowClosing(java.awt.event.WindowEvent e) {
                scrim.setVisible(false);
            }
        });
        dialog.addComponentListener(new ComponentAdapter() {
            @Override public void componentHidden(ComponentEvent e) {
                scrim.setVisible(false);
            }
        });
    }
}
