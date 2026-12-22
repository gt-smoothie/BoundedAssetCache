package com.cachelab.core;

import java.util.HashMap;
import java.util.Map;

/**
 * LRU Cache có tính đến kích thước asset (size-aware)
 * Đạt O(1) cho cả get và put
 *
 * Cấu trúc dữ liệu:
 * - HashMap<assetId, Node> : tìm node trong O(1)
 * - Doubly Linked List: duy trì thứ tự LRU, di chuyển node trong O(1)
 * - currentSizeBytes: theo dõi dung lượng đang dùng
 */
public class SizeAwareLRUCache implements CachePolicy {

    private static class Node {
        Asset asset;
        Node prev, next;

        Node(Asset asset) {
            this.asset = asset;
        }
    }

    private final long capacityBytes;
    private final Map<Integer, Node> map;
    private final Node head, tail;  // Dummy nodes
    private long currentSizeBytes;
    private int evictionCount = 0;
    private final java.util.List<Integer> lastEvicted = new java.util.ArrayList<>();

    public SizeAwareLRUCache(long capacityBytes) {
        this.capacityBytes = capacityBytes;
        this.map = new HashMap<>();
        this.head = new Node(null);
        this.tail = new Node(null);
        head.next = tail;
        tail.prev = head;
        this.currentSizeBytes = 0;
    }

    @Override
    public boolean access(Asset asset) {
        lastEvicted.clear();
        // Nếu asset đã có trong cache → HIT, di chuyển lên đầu
        if (map.containsKey(asset.getId())) {
            Node node = map.get(asset.getId());
            moveToHead(node);
            return true;
        }

        // Nếu asset quá lớn → từ chối (không thể cache)
        if (asset.getSizeBytes() > capacityBytes) {
            return false;
        }

        // MISS: evict cho đến khi đủ chỗ
        while (currentSizeBytes + asset.getSizeBytes() > capacityBytes) {
            evictLRU();
        }

        // Thêm asset mới
        Node newNode = new Node(asset);
        map.put(asset.getId(), newNode);
        addToHead(newNode);
        currentSizeBytes += asset.getSizeBytes();

        return false;
    }

    private void evictLRU() {
        if (tail.prev == head) return;  // Cache rỗng

        Node lru = tail.prev;
        removeFromList(lru);
        lastEvicted.add(lru.asset.getId());
        map.remove(lru.asset.getId());
        currentSizeBytes -= lru.asset.getSizeBytes();
        evictionCount++;
    }

    private void addToHead(Node node) {
        node.next = head.next;
        node.prev = head;
        head.next.prev = node;
        head.next = node;
    }

    private void removeFromList(Node node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }

    private void moveToHead(Node node) {
        removeFromList(node);
        addToHead(node);
    }

    @Override
    public String getName() { return "Size-Aware LRU"; }

    @Override
    public long getCurrentSizeBytes() { return currentSizeBytes; }

    @Override
    public int getAssetCount() { return map.size(); }

    @Override
    public void clear() {
        map.clear();
        head.next = tail;
        tail.prev = head;
        currentSizeBytes = 0;
    }
    @Override
    public int getEvictionCount() { return evictionCount; }
    @Override public java.util.Set<Integer> getResidentIds() { return new java.util.HashSet<>(map.keySet()); }
    @Override public java.util.List<Integer> getLastEvictedIds() { return lastEvicted; }
}