package com.cachelab.simulation;

import com.cachelab.core.Asset;
import com.cachelab.core.CachePolicy;
import java.util.ArrayList;
import java.util.List;

public class Simulator {

    public static class SimulationResult {
        public int totalRequests;
        public int hits;
        public int misses;
        public int evictions;
        public long totalFetchCostMs;
        public long peakCacheBytes;
        public List<Long> latencies = new ArrayList<>(); // Để tính p95
    }

    public static SimulationResult run(CachePolicy cache, List<Asset> trace) {
        SimulationResult result = new SimulationResult();
        result.totalRequests = trace.size();
        long currentPeak = 0;

        for (Asset asset : trace) {
            long startTime = System.nanoTime();

            boolean isHit = cache.access(asset);

            long endTime = System.nanoTime();
            long latencyNs = endTime - startTime;
            // Chuyển sang ms (giữ lại phần thập phân bằng double, nhưng ở đây dùng long cho đơn giản, hoặc nhân 1000)
            // Để đo p95 chính xác, ta lưu latencyNs
            result.latencies.add(latencyNs);

            if (isHit) {
                result.hits++;
            } else {
                result.misses++;
                result.totalFetchCostMs += asset.getFetchCostMs();
            }

            // Theo dõi peak cache
            if (cache.getCurrentSizeBytes() > currentPeak) {
                currentPeak = cache.getCurrentSizeBytes();
            }
        }

        result.peakCacheBytes = currentPeak;
        result.evictions = cache.getEvictionCount();
        return result;
    }
}