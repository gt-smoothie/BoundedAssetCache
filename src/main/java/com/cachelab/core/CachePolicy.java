package com.cachelab.core;

/**
 * Interface chung cho mọi cache policy
 */
public interface CachePolicy {
    /**
     * Truy cập asset. Trả về true nếu HIT, false nếu MISS
     */
    boolean access(Asset asset);

    /**
     * Tên policy (để hiển thị)
     */
    String getName();

    /**
     * Dung lượng đang dùng (bytes)
     */
    long getCurrentSizeBytes();

    /**
     * Số lượng asset đang cache
     */
    int getAssetCount();

    /**
     * Reset cache về trạng thái rỗng
     */
    void clear();
    int getEvictionCount();
    java.util.Set<Integer> getResidentIds();
    java.util.List<Integer> getLastEvictedIds();
}