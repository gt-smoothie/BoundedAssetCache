package com.cachelab.gui;

import com.cachelab.core.*;
import com.cachelab.simulation.*;

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class CacheLabGUI extends JFrame {

    // Bảng màu lấy theo mockup
    private static final Color HEADER_BG   = new Color(18, 59, 79);
    private static final Color PANEL_BG    = new Color(234, 240, 246);
    private static final Color CARD_BORDER = new Color(213, 222, 232);
    private static final Color TEAL        = new Color(14, 107, 112);
    private static final Color BLOCK_IDLE  = new Color(242, 244, 246);
    private static final Color BLOCK_RES   = new Color(205, 234, 226);
    private static final Color BLOCK_HIT   = new Color(246, 214, 142);
    private static final Color BLOCK_MISS  = new Color(240, 168, 96);
    private static final Color BLOCK_EVICT = new Color(229, 131, 131);

    private static final int ASSETS = 200, ANIM_REQ = 2000, CMP_REQ = 10000;

    private final JLabel[] blocks = new JLabel[ASSETS];
    private JProgressBar occupancy;
    private JLabel occLabel;
    private JLabel hitVal, hitSub, evictVal, evictSub, timeVal, timeSub, bytesVal, bytesSub;
    private JTextArea traceLog;
    private JSpinner capSpinner;
    private JComboBox<String> traceBox, policyBox, popBox;
    private JButton runBtn, resetBtn, cmpBtn;
    private TimelinePanel timeline;
    private volatile boolean cancelled = false;
    private SwingWorker<Void, Void> currentWorker;
    private volatile boolean paused = false;
    private volatile int delayMs = 30;  // mặc định 30ms, slider sẽ thay đổi
    private volatile boolean stepMode = false;  // khi true: chạy từng request rồi dừng
    private final Object pauseLock = new Object();  // để đồng bộ pause/resume

    public CacheLabGUI() {
        setTitle("B05 - Cache Eviction Lab");
        setSize(1280, 860);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        buildUI();
    }

    private void buildUI() {
        setLayout(new BorderLayout());

        // ===== HEADER =====
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(HEADER_BG);
        header.setBorder(new EmptyBorder(10, 14, 10, 14));
        JLabel title = new JLabel("\u25CF \u25CF \u25CF   CACHE EVICTION LAB");
        title.setForeground(Color.WHITE);
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 15));
        JLabel demo = new JLabel("INTERACTIVE DEMO");
        demo.setForeground(Color.WHITE);
        demo.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        header.add(title, BorderLayout.WEST);
        header.add(demo, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // ===== BODY 3 CỘT =====
        JPanel body = new JPanel(new BorderLayout());
        body.add(buildControls(), BorderLayout.WEST);
        body.add(buildWorkspace(), BorderLayout.CENTER);
        body.add(buildEvidence(), BorderLayout.EAST);
        add(body, BorderLayout.CENTER);
    }

    // ---------------- CONTROLS ----------------
    private JPanel buildControls() {
        JPanel p = new JPanel();
        p.setBackground(PANEL_BG);
        p.setPreferredSize(new Dimension(250, 0));
        p.setBorder(new EmptyBorder(12, 12, 12, 12));
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));

        JLabel t = new JLabel("CONTROLS / INPUTS");
        t.setForeground(TEAL);
        t.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(t);
        p.add(Box.createVerticalStrut(10));

        capSpinner = new JSpinner(new SpinnerNumberModel(16, 1, 64, 1));
        p.add(controlRow("Capacity (MB):", capSpinner));
        traceBox = new JComboBox<>(new String[]{"SEQUENTIAL", "FAVORITES", "SCENE_CHANGE"});
        p.add(controlRow("Trace:", traceBox));
        policyBox = new JComboBox<>(new String[]{"A - Size-Aware LRU", "B - Size-Aware LFU"});
        p.add(controlRow("Policy A / B:", policyBox));
        popBox = new JComboBox<>(new String[]{"0.8", "0.6", "0.4", "0.2"});
        p.add(controlRow("Change popularity:", popBox));

        p.add(Box.createVerticalStrut(14));

// Hàng nút điều khiển
        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        btnRow.setOpaque(false);
        btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);

        runBtn = new JButton("RUN");
        runBtn.setBackground(new Color(214, 240, 238));
        runBtn.setForeground(TEAL);
        runBtn.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        runBtn.setBorder(new LineBorder(TEAL));

        JButton pauseBtn = new JButton("PAUSE");
        pauseBtn.setBackground(Color.WHITE);
        pauseBtn.setBorder(new LineBorder(CARD_BORDER));

        JButton stepBtn = new JButton("STEP");
        stepBtn.setBackground(Color.WHITE);
        stepBtn.setBorder(new LineBorder(CARD_BORDER));

        resetBtn = new JButton("RESET");
        resetBtn.setBackground(Color.WHITE);
        resetBtn.setBorder(new LineBorder(CARD_BORDER));

        btnRow.add(runBtn);
        btnRow.add(pauseBtn);
        btnRow.add(stepBtn);
        btnRow.add(resetBtn);
        p.add(btnRow);

// Slider tốc độ
        JPanel speedPanel = new JPanel(new BorderLayout(6, 0));
        speedPanel.setOpaque(false);
        speedPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        speedPanel.setMaximumSize(new Dimension(240, 50));
        JLabel speedLabel = new JLabel("Speed: Fast");
        speedLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        JSlider speedSlider = new JSlider(0, 100, 10);  // 0 = rất chậm (1000ms), 100 = nhanh (0ms)
        speedSlider.setMajorTickSpacing(25);
        speedSlider.setPaintTicks(true);
        speedSlider.addChangeListener(e -> {
            int v = speedSlider.getValue();
            delayMs = (100 - v) * 10;  // chuyển đổi: slider 100 → 0ms, slider 0 → 1000ms
            if (v == 100) speedLabel.setText("Speed: Max");
            else if (v >= 75) speedLabel.setText("Speed: Fast");
            else if (v >= 50) speedLabel.setText("Speed: Normal");
            else if (v >= 25) speedLabel.setText("Speed: Slow");
            else speedLabel.setText("Speed: Explain");
        });
        speedPanel.add(speedLabel, BorderLayout.NORTH);
        speedPanel.add(speedSlider, BorderLayout.CENTER);
        p.add(speedPanel);
        p.add(Box.createVerticalStrut(8));

        cmpBtn = new JButton("COMPARE A vs B (10k)");
        cmpBtn.setBackground(Color.WHITE);
        cmpBtn.setForeground(TEAL);
        cmpBtn.setBorder(new LineBorder(TEAL));
        cmpBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(cmpBtn);
        p.add(Box.createVerticalGlue());

            runBtn.addActionListener(e -> startRun());
            resetBtn.addActionListener(e -> resetAll());
            cmpBtn.addActionListener(e -> compareAB());
            pauseBtn.addActionListener(e -> togglePause());
            stepBtn.addActionListener(e -> doStep());
            return p;
    }

    private JPanel controlRow(String label, JComponent field) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setBackground(Color.WHITE);
        row.setBorder(new CompoundBorder(new LineBorder(CARD_BORDER), new EmptyBorder(7, 9, 7, 9)));
        row.setMaximumSize(new Dimension(240, 42));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel lb = new JLabel(label);
        lb.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        row.add(lb, BorderLayout.WEST);
        row.add(field, BorderLayout.CENTER);
        return wrapGap(row);
    }

    private JPanel wrapGap(JPanel row) {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(new EmptyBorder(0, 0, 8, 0));
        wrap.setMaximumSize(new Dimension(240, 50));
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrap.add(row, BorderLayout.CENTER);
        return wrap;
    }

    // ---------------- WORKSPACE ----------------
    private JPanel buildWorkspace() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Color.WHITE);
        p.setBorder(new EmptyBorder(12, 10, 12, 10));

        JLabel t = new JLabel("LIVE WORKSPACE / VISUAL TRACE");
        t.setForeground(TEAL);
        t.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        t.setBorder(new EmptyBorder(0, 4, 8, 4));
        p.add(t, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridLayout(20, 10, 4, 4));
        grid.setBackground(Color.WHITE);
        for (int i = 0; i < ASSETS; i++) {
            JLabel b = new JLabel(String.valueOf(i), SwingConstants.CENTER);
            b.setOpaque(true);
            b.setBackground(BLOCK_IDLE);
            b.setBorder(new LineBorder(CARD_BORDER));
            b.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
            blocks[i] = b;
            grid.add(b);
        }
        JScrollPane sp = new JScrollPane(grid);
        sp.setBorder(new LineBorder(CARD_BORDER));
        p.add(sp, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(8, 4));
        bottom.setBackground(Color.WHITE);
        bottom.setBorder(new EmptyBorder(8, 4, 0, 4));
        occupancy = new JProgressBar(0, 100);
        occupancy.setStringPainted(true);
        occLabel = new JLabel("Cache bytes: 0.0 / 16.0 MB   |   teal = in cache, yellow = HIT, orange = MISS, red = evicted");
        occLabel.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
        occLabel.setForeground(new Color(110, 120, 130));
        bottom.add(occupancy, BorderLayout.CENTER);
        bottom.add(occLabel, BorderLayout.SOUTH);

        timeline = new TimelinePanel(300);
        timeline.setPreferredSize(new Dimension(10, 26));
        JPanel withTimeline = new JPanel(new BorderLayout(0, 4));
        withTimeline.setBackground(Color.WHITE);
        withTimeline.add(bottom, BorderLayout.CENTER);
        withTimeline.add(timeline, BorderLayout.SOUTH);
        p.add(withTimeline, BorderLayout.SOUTH);
        return p;
    }

    // ---------------- EVIDENCE ----------------
    private JPanel buildEvidence() {
        JPanel p = new JPanel();
        p.setBackground(PANEL_BG);
        p.setPreferredSize(new Dimension(270, 0));
        p.setBorder(new EmptyBorder(12, 12, 12, 12));
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));

        JLabel t = new JLabel("VISIBLE EVIDENCE");
        t.setForeground(TEAL);
        t.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(t);
        p.add(Box.createVerticalStrut(10));

        p.add(card("HIT RATE", v -> hitVal = v, s -> hitSub = s));
        p.add(card("EVICTIONS", v -> evictVal = v, s -> evictSub = s));
        p.add(card("TIME", v -> timeVal = v, s -> timeSub = s));
        p.add(card("CACHE BYTES", v -> bytesVal = v, s -> bytesSub = s));

        // INSPECTABLE TRACE
        JPanel c = new JPanel(new BorderLayout());
        c.setBackground(Color.WHITE);
        c.setBorder(new CompoundBorder(new LineBorder(CARD_BORDER), new EmptyBorder(8, 10, 8, 10)));
        c.setMaximumSize(new Dimension(260, 260));
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel ct = new JLabel("INSPECTABLE TRACE");
        ct.setForeground(TEAL);
        ct.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        traceLog = new JTextArea();
        traceLog.setEditable(false);
        traceLog.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 10));
        JScrollPane lsp = new JScrollPane(traceLog);
        c.add(ct, BorderLayout.NORTH);
        c.add(lsp, BorderLayout.CENTER);
        JPanel cwrap = gapWrap(c, 260);
        p.add(cwrap);
        p.add(Box.createVerticalGlue());
        return p;
    }

    private JPanel card(String title, java.util.function.Consumer<JLabel> valSet, java.util.function.Consumer<JLabel> subSet) {
        JPanel c = new JPanel();
        c.setBackground(Color.WHITE);
        c.setBorder(new CompoundBorder(new LineBorder(CARD_BORDER), new EmptyBorder(8, 10, 8, 10)));
        c.setLayout(new BoxLayout(c, BoxLayout.Y_AXIS));
        c.setMaximumSize(new Dimension(260, 78));
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel tt = new JLabel(title);
        tt.setForeground(TEAL);
        tt.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 11));
        JLabel val = new JLabel("-");
        val.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        JLabel sub = new JLabel(" ");
        sub.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
        sub.setForeground(new Color(110, 120, 130));
        c.add(tt); c.add(val); c.add(sub);
        valSet.accept(val);
        subSet.accept(sub);
        return gapWrap(c, 78);
    }

    private JPanel gapWrap(JPanel c, int h) {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(new EmptyBorder(0, 0, 8, 0));
        wrap.setMaximumSize(new Dimension(260, h + 8));
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrap.add(c, BorderLayout.CENTER);
        return wrap;
    }

    // ---------------- RUN ----------------
    private void setButtons(boolean on) {
        runBtn.setEnabled(on); cmpBtn.setEnabled(on); capSpinner.setEnabled(on);
    }

    private void startRun() {
        resetAll();
        setButtons(false);
        cancelled = false;
        final long capBytes = ((Number) capSpinner.getValue()).longValue() * 1024L * 1024L;
        final boolean useLRU = ((String) policyBox.getSelectedItem()).startsWith("A");
        final TraceGenerator.WorkloadType mode =
                TraceGenerator.WorkloadType.valueOf((String) traceBox.getSelectedItem());
        final double hot = Double.parseDouble((String) popBox.getSelectedItem());

        currentWorker = new SwingWorker<Void, Void>() {   // ← GÁN VÀO currentWorker
            @Override protected Void doInBackground() throws Exception {
                AssetPool pool = new AssetPool(ASSETS, 123L);
                List<Asset> trace = TraceGenerator.generateTrace(pool, mode, ANIM_REQ, hot);
                CachePolicy cache = useLRU ? new SizeAwareLRUCache(capBytes) : new SizeAwareLFUCache(capBytes);
                int hits = 0; long fetch = 0;
                long t0 = System.nanoTime();
                for (int i = 0; i < trace.size() && !cancelled; i++) {
                    Asset a = trace.get(i);
                    boolean hit = cache.access(a);
                    if (hit) hits++; else fetch += a.getFetchCostMs();
                    if (i % 5 == 0) {
                        final int req = i + 1, id = a.getId(), ev = cache.getEvictionCount();
                        final boolean h = hit;
                        final double rate = 100.0 * hits / req;
                        final long size = cache.getCurrentSizeBytes(), f = fetch;
                        final long ms = (System.nanoTime() - t0) / 1_000_000;
                        final Set<Integer> res = cache.getResidentIds();
                        final List<Integer> evicted = new ArrayList<>(cache.getLastEvictedIds());
                        SwingUtilities.invokeLater(() ->
                                updateVisuals(req, id, h, ev, rate, size, f, ms, res, evicted, capBytes));
                        if (delayMs > 0) {
                            try { Thread.sleep(delayMs); } catch (InterruptedException ignored) {}
                        }

                        // Chờ nếu đang pause
                        if (paused) {
                            synchronized (pauseLock) {
                                while (paused && !cancelled) {
                                    try { pauseLock.wait(); } catch (InterruptedException ignored) {}
                                }
                            }
                        }

                        // Nếu đang step mode: chạy 1 request rồi tự động pause
                        if (stepMode) {
                            stepMode = false;
                            paused = true;
                        }
                    }
                }
                return null;
            }
            @Override protected void done() { setButtons(true); }
        };
        currentWorker.execute();
    }

    private void updateVisuals(int req, int id, boolean hit, int evictions, double rate,
                               long size, long fetch, long ms,
                               Set<Integer> residents, List<Integer> evicted, long capBytes) {
        for (int i = 0; i < ASSETS; i++) {
            Color c = BLOCK_IDLE;
            if (residents.contains(i)) c = BLOCK_RES;
            if (evicted.contains(i)) c = BLOCK_EVICT;
            if (i == id) c = hit ? BLOCK_HIT : BLOCK_MISS;
            blocks[i].setBackground(c);
        }
        occupancy.setValue((int) (size * 100 / capBytes));
        occLabel.setText(String.format("Cache bytes: %.1f / %.1f MB   |   teal = in cache, yellow = HIT, orange = MISS, red = evicted",
                size / 1048576.0, capBytes / 1048576.0));
        hitVal.setText(String.format("%.2f%%", rate));
        hitSub.setText("hits / " + req + " requests");
        evictVal.setText(String.valueOf(evictions));
        evictSub.setText("counted");
        timeVal.setText(ms + " ms");
        timeSub.setText("slow-store fetch cost: " + fetch + " ms");
        bytesVal.setText(String.format("%.1f MB", size / 1048576.0));
        bytesSub.setText("cap " + (capBytes / 1048576.0) + " MB");
        timeline.add(hit);
        appendLog(String.format("req %05d | asset %03d | %s%s",
                req, id, hit ? "HIT " : "MISS",
                evicted.isEmpty() ? "" : " | evicted " + evicted));
    }

    private void appendLog(String line) {
        traceLog.append(line + "\n");
        if (traceLog.getLineCount() > 250) {
            try {
                int end = traceLog.getLineEndOffset(traceLog.getLineCount() - 251);
                traceLog.replaceRange("", 0, end);
            } catch (Exception ignore) { }
        }
    }

    private void resetAll() {
        // 1. Hủy worker cũ (nếu có)
        if (currentWorker != null && !currentWorker.isDone()) {
            currentWorker.cancel(true);
        }

        // 2. Đánh thức thread đang ngủ trong pauseLock
        cancelled = true;
        paused = false;
        stepMode = false;
        synchronized (pauseLock) {
            pauseLock.notifyAll();   // ← DÒNG QUAN TRỌNG NHẤT
        }

        // 3. Reset UI
        for (JLabel b : blocks) b.setBackground(BLOCK_IDLE);
        occupancy.setValue(0);
        hitVal.setText("-"); hitSub.setText(" ");
        evictVal.setText("-"); evictSub.setText(" ");
        timeVal.setText("-"); timeSub.setText(" ");
        bytesVal.setText("-"); bytesSub.setText(" ");
        traceLog.setText("");
        timeline.reset();

        // 4. Cho phép chạy lại
        cancelled = false;
        setButtons(true);
    }

    // ---------------- COMPARE A vs B ----------------
    private void compareAB() {
        setButtons(false);
        final long capBytes = ((Number) capSpinner.getValue()).longValue() * 1024L * 1024L;
        final TraceGenerator.WorkloadType mode =
                TraceGenerator.WorkloadType.valueOf((String) traceBox.getSelectedItem());
        final double hot = Double.parseDouble((String) popBox.getSelectedItem());

        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() {
                AssetPool pool = new AssetPool(ASSETS, 123L);
                List<Asset> trace = TraceGenerator.generateTrace(pool, mode, CMP_REQ, hot);
                StringBuilder sb = new StringBuilder();
                sb.append(String.format("== COMPARE on identical trace: %s, %d requests ==%n", mode, CMP_REQ));
                sb.append(String.format("%-18s %8s %10s %10s %9s %10s%n",
                        "Policy", "Hit %", "Fetch ms", "Evictions", "Peak MB", "Violations"));
                for (String name : new String[]{"A - Size-Aware LRU", "B - Size-Aware LFU"}) {
                    CachePolicy c = name.startsWith("A")
                            ? new SizeAwareLRUCache(capBytes) : new SizeAwareLFUCache(capBytes);
                    int hits = 0, viol = 0; long cost = 0, peak = 0;
                    for (Asset a : trace) {
                        if (c.access(a)) hits++; else cost += a.getFetchCostMs();
                        long s = c.getCurrentSizeBytes();
                        if (s > peak) peak = s;
                        if (s > capBytes) viol++;
                    }
                    sb.append(String.format("%-18s %7.2f %10d %10d %9.1f %10d%n",
                            name, 100.0 * hits / trace.size(), cost, c.getEvictionCount(),
                            peak / 1048576.0, viol));
                }
                sb.append("Violations = requests exceeding cap (must be 0).\n");
                return sb.toString();
            }
            @Override protected void done() {
                setButtons(true);
                try {
                    String out = get();
                    SwingUtilities.invokeLater(() -> appendLog(out));
                    JTextArea ta = new JTextArea(out);
                    ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
                    JOptionPane.showMessageDialog(CacheLabGUI.this, new JScrollPane(ta),
                            "Comparison on identical trace", JOptionPane.INFORMATION_MESSAGE);
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(CacheLabGUI.this, ex.getMessage());
                }
            }
        }.execute();
    }
    // Gọi khi nhấn PAUSE
    private void togglePause() {
        paused = !paused;
        if (!paused) {
            synchronized (pauseLock) {
                pauseLock.notifyAll();  // đánh thức thread đang chờ
            }
        }
    }

    // Gọi khi nhấn STEP: chạy đúng 1 request rồi dừng
    private void doStep() {
        stepMode = true;
        paused = false;
        synchronized (pauseLock) {
            pauseLock.notifyAll();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new CacheLabGUI().setVisible(true));
    }
}