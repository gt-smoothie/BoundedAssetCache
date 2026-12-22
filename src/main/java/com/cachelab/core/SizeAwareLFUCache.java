package com.cachelab.core;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;

/**
 * LFU Cache có tính đến kích thước asset (size-aware)
 * Đạt O(1) cho cả get và put
 *
 * Cấu trúc dữ liệu:
 * - HashMap<assetId, Node> : tìm node trong O(1)
 * - HashMap<freq, LinkedHashSet<Node>>: bucket theo tần số
 * - minFreq: theo dõi bucket có tần số nhỏ nhất
 */
public class SizeAwareLFUCache implements CachePolicy {

    private static class Node {
        Asset asset;
        int freq;

        Node(Asset asset) {
            this.asset = asset;
            this.freq = 1;
        }
    }

    private final long capacityBytes;
    private final Map<Integer, Node> map;
    private final Map<Integer, LinkedHashSet<Node>> freqMap;
    private int minFreq;
    private long currentSizeBytes;
    private int evictionCount;
    private final java.util.List<Integer> lastEvicted;

    public SizeAwareLFUCache(long capacityBytes) {
        this.capacityBytes = capacityBytes;
        this.map = new HashMap<>();
        this.freqMap = new HashMap<>();
        this.minFreq = 0;
        this.currentSizeBytes = 0;
        this.evictionCount = 0;
        this.lastEvicted = new java.util.ArrayList<>();
    }

    @Override
    public boolean access(Asset asset) {
        lastEvicted.clear();

        // Nếu asset đã có trong cache → HIT, tăng freq
        if (map.containsKey(asset.getId())) {
            Node node = map.get(asset.getId());
            increaseFreq(node);
            return true;
        }

        // Nếu asset quá lớn → từ chối
        if (asset.getSizeBytes() > capacityBytes) {
            return false;
        }

        // MISS: evict cho đến khi đủ chỗ
        while (currentSizeBytes + asset.getSizeBytes() > capacityBytes) {
            evictLFU();
            // Safety check: nếu không còn gì để evict → break (tránh infinite loop)
            if (map.isEmpty()) break;
        }

        // Thêm asset mới với freq = 1
        Node newNode = new Node(asset);
        map.put(asset.getId(), newNode);
        freqMap.computeIfAbsent(1, k -> new LinkedHashSet<>()).add(newNode);
        minFreq = 1;
        currentSizeBytes += asset.getSizeBytes();

        return false;
    }

    private void increaseFreq(Node node) {
        int oldFreq = node.freq;
        int newFreq = oldFreq + 1;
        node.freq = newFreq;

        // Xóa khỏi bucket cũ
        LinkedHashSet<Node> oldSet = freqMap.get(oldFreq);
        oldSet.remove(node);
        if (oldSet.isEmpty()) {
            freqMap.remove(oldFreq);
            if (minFreq == oldFreq) minFreq = newFreq;
        }

        // Thêm vào bucket mới
        freqMap.computeIfAbsent(newFreq, k -> new LinkedHashSet<>()).add(node);
    }

    private void evictLFU() {
        // FIX: Tự động tìm minFreq mới nếu bucket hiện tại empty
        while (!freqMap.containsKey(minFreq) || freqMap.get(minFreq).isEmpty()) {
            minFreq++;
            if (minFreq > 1000000) return; // Safety break
        }

        LinkedHashSet<Node> minFreqSet = freqMap.get(minFreq);
        if (minFreqSet.isEmpty()) return;

        // Lấy phần tử đầu tiên (LRU trong bucket LFU)
        Node lfuNode = minFreqSet.iterator().next();
        minFreqSet.remove(lfuNode);
        if (minFreqSet.isEmpty()) {
            freqMap.remove(minFreq);
        }

        map.remove(lfuNode.asset.getId());
        currentSizeBytes -= lfuNode.asset.getSizeBytes();
        evictionCount++;
        lastEvicted.add(lfuNode.asset.getId());
    }

    @Override
    public String getName() { return "Size-Aware LFU"; }

    @Override
    public long getCurrentSizeBytes() { return currentSizeBytes; }

    @Override
    public int getAssetCount() { return map.size(); }

    @Override
    public int getEvictionCount() { return evictionCount; }

    @Override
    public java.util.Set<Integer> getResidentIds() {
        return new java.util.HashSet<>(map.keySet());
    }

    @Override
    public java.util.List<Integer> getLastEvictedIds() {
        return lastEvicted;
    }

    @Override
    public void clear() {
        map.clear();
        freqMap.clear();
        minFreq = 0;
        currentSizeBytes = 0;
        evictionCount = 0;
        lastEvicted.clear();
    }
}