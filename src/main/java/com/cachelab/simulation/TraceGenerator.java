package com.cachelab.simulation;

import com.cachelab.core.Asset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class TraceGenerator {

    public enum WorkloadType { SEQUENTIAL, FAVORITES, SCENE_CHANGE }

    public static List<Asset> generateTrace(AssetPool pool, WorkloadType type, int totalRequests) {
        return generateTrace(pool, type, totalRequests, 0.8);
    }

    public static List<Asset> generateTrace(AssetPool pool, WorkloadType type, int totalRequests, double hotRatio) {
        List<Asset> trace = new ArrayList<>(totalRequests);
        Random random = new Random(42); // seed cố định → trace giống hệt nhau giữa A và B
        int poolSize = pool.size();

        if (type == WorkloadType.SEQUENTIAL) {
            for (int i = 0; i < totalRequests; i++) trace.add(pool.getAsset(i % poolSize));
        } else if (type == WorkloadType.FAVORITES) {
            int hotZoneSize = Math.max(1, (int) (poolSize * 0.2));
            for (int i = 0; i < totalRequests; i++) {
                if (random.nextDouble() < hotRatio) trace.add(pool.getAsset(random.nextInt(hotZoneSize)));
                else trace.add(pool.getAsset(random.nextInt(poolSize)));
            }
        } else {
            int mid = poolSize / 2;
            for (int i = 0; i < totalRequests; i++) {
                if (i < totalRequests / 2) trace.add(pool.getAsset(random.nextInt(mid)));
                else trace.add(pool.getAsset(mid + random.nextInt(poolSize - mid)));
            }
        }
        return trace;
    }
}