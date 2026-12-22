package com.cachelab.gui;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Random;

public class ThumbnailGenerator {
    private static final int WIDTH = 60;
    private static final int HEIGHT = 60;
    private static final String ASSET_DIR = "assets/";

    public static void generateThumbnails(int totalAssets) {
        File dir = new File(ASSET_DIR);
        if (!dir.exists()) dir.mkdirs();

        Random random = new Random(42);
        for (int i = 0; i < totalAssets; i++) {
            BufferedImage img = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
            Graphics2D g2d = img.createGraphics();

            // Tạo màu ngẫu nhiên
            Color color = new Color(random.nextInt(256), random.nextInt(256), random.nextInt(256));
            g2d.setColor(color);
            g2d.fillRect(0, 0, WIDTH, HEIGHT);

            // Vẽ ID asset
            g2d.setColor(Color.WHITE);
            g2d.setFont(new Font("Arial", Font.BOLD, 14));
            String idStr = String.valueOf(i);
            FontMetrics fm = g2d.getFontMetrics();
            int x = (WIDTH - fm.stringWidth(idStr)) / 2;
            int y = (HEIGHT + fm.getAscent()) / 2;
            g2d.drawString(idStr, x, y);
            g2d.dispose();

            try {
                ImageIO.write(img, "png", new File(ASSET_DIR + "asset_" + i + ".png"));
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        System.out.println("Đã sinh " + totalAssets + " thumbnails trong thư mục 'assets/'.");
    }
    public static void main(String[] args){
        ThumbnailGenerator.generateThumbnails(200);
    }
}