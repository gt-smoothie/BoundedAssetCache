package com.cachelab.simulation;

import com.cachelab.core.Asset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class AssetPool {
    private final List<Asset> assets;
    private final Random random;

    public AssetPool(int totalAssets, long seed) {
        this.assets = new ArrayList<>();
        this.random = new Random(seed);

        // Phân phối kích thước: 40% 1MB, 30% 2MB, 20% 4MB, 10% 8MB
        long[] sizes = {1 * 1024 * 1024, 2 * 1024 * 1024, 4 * 1024 * 1024, 8 * 1024 * 1024};
        double[] probabilities = {0.4, 0.7, 0.9, 1.0}; // Cumulative probability

        for (int i = 0; i < totalAssets; i++) {
            double r = random.nextDouble();
            long size = sizes[0];
            for (int j = 0; j < probabilities.length; j++) {
                if (r <= probabilities[j]) {
                    size = sizes[j];
                    break;
                }
            }
            // Fetch cost tỷ lệ thuận với kích thước (giả lập)
            int fetchCost = (int) (size / (1024 * 1024) * 10);
            assets.add(new Asset(i, size, fetchCost));
        }
    }

    public Asset getAsset(int id) {
        return assets.get(id);
    }

    public int size() {
        return assets.size();
    }
}