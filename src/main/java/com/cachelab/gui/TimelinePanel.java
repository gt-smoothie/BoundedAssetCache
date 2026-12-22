package com.cachelab.gui;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;

public class TimelinePanel extends JPanel {
    private final int[] buf;   // 0=empty, 1=hit, 2=miss
    private int pos = 0, count = 0;

    public TimelinePanel(int capacity) {
        buf = new int[capacity];
        setPreferredSize(new Dimension(10, 60));
        setBackground(Color.BLACK);
    }

    public void add(boolean hit) {
        buf[pos] = hit ? 1 : 2;
        pos = (pos + 1) % buf.length;
        if (count < buf.length) count++;
        repaint();
    }

    public void reset() { Arrays.fill(buf, 0); pos = 0; count = 0; repaint(); }

    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int n = buf.length, w = getWidth(), h = getHeight();
        int start = (count == n) ? pos : 0;
        double bw = (double) w / n;
        for (int i = 0; i < n; i++) {
            int v = buf[(start + i) % n];
            if (v == 0) continue;
            g.setColor(v == 1 ? new Color(0, 200, 80) : new Color(230, 60, 60));
            int x1 = (int)(i * bw), x2 = (int)((i + 1) * bw);
            g.fillRect(x1, 4, Math.max(1, x2 - x1 - 1), h - 8);
        }
    }
}