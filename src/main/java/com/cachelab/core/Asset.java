package com.cachelab.core;

public class Asset {
    private final int id;
    private final long sizeBytes;
    private final int fetchCostMs;

    public Asset(int id, long sizeBytes, int fetchCostMs) {
        this.id = id;
        this.sizeBytes = sizeBytes;
        this.fetchCostMs = fetchCostMs;
    }

    public int getId() { return id; }
    public long getSizeBytes() { return sizeBytes; }
    public int getFetchCostMs() { return fetchCostMs; }

    @Override
    public String toString() {
        return String.format("Asset{id=%d, size=%dMB, cost=%dms}",
                id, sizeBytes / (1024 * 1024), fetchCostMs);
    }
}