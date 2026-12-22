package com.cachelab;

import com.cachelab.core.CachePolicy;
import com.cachelab.core.SizeAwareLRUCache;
import com.cachelab.core.SizeAwareLFUCache;
import com.cachelab.simulation.AssetPool;
import com.cachelab.simulation.Simulator;
import com.cachelab.simulation.TraceGenerator;
import com.cachelab.simulation.TraceGenerator.WorkloadType;
import com.cachelab.core.Asset;

import java.util.Collections;
import java.util.List;

public class SimulationRunner {

    private static final long CACHE_CAPACITY_MB = 16;
    private static final long CACHE_CAPACITY_BYTES = CACHE_CAPACITY_MB * 1024 * 1024;
    private static final int TOTAL_ASSETS = 200;
    private static final int TOTAL_REQUESTS = 10000;

    public static void main(String[] args) {
        AssetPool pool = new AssetPool(TOTAL_ASSETS, 123L);

        WorkloadType[] workloads = {WorkloadType.SEQUENTIAL, WorkloadType.FAVORITES, WorkloadType.SCENE_CHANGE};

        System.out.println("====================================================================");
        System.out.printf("%-15s | %-10s | %-8s | %-10s | %-10s | %-10s%n",
                "Workload", "Policy", "Hit Rate", "Evictions", "Fetch Cost", "p95 Delay(ns)");
        System.out.println("====================================================================");

        for (WorkloadType workload : workloads) {
            List<Asset> trace = TraceGenerator.generateTrace(pool, workload, TOTAL_REQUESTS);

            // Chạy LRU
            CachePolicy lru = new SizeAwareLRUCache(CACHE_CAPACITY_BYTES);
            Simulator.SimulationResult lruResult = Simulator.run(lru, trace);
            printRow(workload, lru.getName(), lruResult);

            // Chạy LFU
            CachePolicy lfu = new SizeAwareLFUCache(CACHE_CAPACITY_BYTES);
            Simulator.SimulationResult lfuResult = Simulator.run(lfu, trace);
            printRow(workload, lfu.getName(), lfuResult);
        }
        System.out.println("====================================================================");
    }

    private static void printRow(WorkloadType workload, String policyName, Simulator.SimulationResult result) {
        double hitRate = (double) result.hits / result.totalRequests * 100;
        long p95 = calculateP95(result.latencies);

        System.out.printf("%-15s | %-10s | %7.2f%% | %-10d | %-10d | %-10d%n",
                workload, policyName, hitRate, result.evictions, result.totalFetchCostMs, p95);
    }

    private static long calculateP95(List<Long> latencies) {
        Collections.sort(latencies);
        int index = (int) Math.ceil(0.95 * latencies.size()) - 1;
        return latencies.get(index);
    }
}