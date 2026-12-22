package com.cachelab.core;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class CacheTest {

    @Test
    public void testLRUBasic() {
        // Cache 10MB
        SizeAwareLRUCache cache = new SizeAwareLRUCache(10 * 1024 * 1024);

        Asset a1 = new Asset(1, 3 * 1024 * 1024, 100);  // 3MB
        Asset a2 = new Asset(2, 4 * 1024 * 1024, 100);  // 4MB
        Asset a3 = new Asset(3, 5 * 1024 * 1024, 100);  // 5MB

        // Thêm a1, a2 → tổng 7MB, còn chỗ
        assertFalse(cache.access(a1));  // MISS
        assertTrue(cache.access(a1));   // HIT
        assertFalse(cache.access(a2));  // MISS

        assertEquals(7 * 1024 * 1024, cache.getCurrentSizeBytes());

        // Thêm a3 (5MB) → phải evict a1 (LRU) → còn 9MB
        assertFalse(cache.access(a3));  // MISS
        assertFalse(cache.access(a1));  // MISS (đã bị evict)
        assertTrue(cache.access(a3));   // HIT
    }

    @Test
    public void testLFUBasic() {
        SizeAwareLFUCache cache = new SizeAwareLFUCache(10 * 1024 * 1024);

        Asset a1 = new Asset(1, 3 * 1024 * 1024, 100);  // 3MB
        Asset a2 = new Asset(2, 4 * 1024 * 1024, 100);  // 4MB
        Asset a3 = new Asset(3, 5 * 1024 * 1024, 100);  // 5MB

        cache.access(a1);  // freq=1
        cache.access(a1);  // freq=2
        cache.access(a2);  // freq=1, total=7MB

        // Thêm a3 → evict a2 (freq=1, LRU trong bucket freq=1)
        cache.access(a3);  // freq=1, total=8MB

        // Bây giờ: a1 (freq=2, 3MB), a3 (freq=1, 5MB)
        // Access a1 → HIT, freq tăng lên 3
        assertTrue(cache.access(a1));   // ✅ HIT

        // Access a3 → HIT, freq tăng lên 2
        assertTrue(cache.access(a3));   // ✅ HIT (đổi từ line 47 lên đây)

        // Access a2 → MISS (đã bị evict)
        assertFalse(cache.access(a2));  // ✅ MISS (đổi từ line 46 xuống đây)
    }
    @Test
    public void testLFUNoInfiniteLoop() {
        SizeAwareLFUCache cache = new SizeAwareLFUCache(16 * 1024 * 1024); // 16MB

        // Thêm nhiều assets nhỏ để fill cache
        for (int i = 0; i < 20; i++) {
            cache.access(new Asset(i, 1 * 1024 * 1024, 10)); // 1MB each
        }

        // Thêm asset lớn (8MB) → phải evict nhiều assets
        cache.access(new Asset(100, 8 * 1024 * 1024, 80));

        // Verify không bị infinite loop và cache không vượt capacity
        assertTrue(cache.getCurrentSizeBytes() <= 16 * 1024 * 1024);
        assertTrue(cache.getEvictionCount() > 0);
    }
}