package com.jme3.gde.templates.initializer;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.SwingConstants;
import javax.swing.Timer;

/** Keep the loading indicator inside the dark viewport while WebKit starts. */
final class InitializerLoading extends JLabel implements Icon {
    private int angle;
    private final Timer animation = new Timer(50, event -> {
        angle = (angle + 15) % 360;
        repaint();
    });

    InitializerLoading() {
        super("Loading jMonkeyEngine Initializer…", SwingConstants.CENTER);
        setForeground(new Color(0xe4e4ea));
        setIcon(this);
        setIconTextGap(12);
        addHierarchyListener(event -> {
            if (isShowing()) {
                animation.start();
            } else {
                animation.stop();
            }
        });
    }

    @Override public int getIconWidth() { return 24; }
    @Override public int getIconHeight() { return 24; }

    @Override public void paintIcon(Component component, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setStroke(new java.awt.BasicStroke(2.5f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            g.setColor(new Color(0x42424c));
            g.drawOval(x + 2, y + 2, 20, 20);
            g.setColor(new Color(0x78baff));
            g.drawArc(x + 2, y + 2, 20, 20, -angle, 105);
        } finally {
            g.dispose();
        }
    }
}
