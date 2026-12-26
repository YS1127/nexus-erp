package com.nexus.erp.common.id;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class SegmentIdGeneratorTest {

    @Test
    void concurrentNextIdShouldBeUniqueAcrossMultipleSegments() throws InterruptedException {
        AtomicLong dbMaxId = new AtomicLong(0);
        int step = 500;
        SegmentAllocator inMemoryAllocator = bizTag -> {
            long newMax = dbMaxId.addAndGet(step);
            return new Segment(newMax - step + 1, newMax, step);
        };

        SegmentIdGenerator generator = new SegmentIdGenerator(inMemoryAllocator);
        int threads = 16;
        int perThread = 2000;
        int total = threads * perThread;

        Set<Long> generated = ConcurrentHashMap.newKeySet(total);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    startLatch.await();
                    for (int j = 0; j < perThread; j++) {
                        long id = generator.nextId("test_concurrent");
                        assertThat(generated.add(id)).as("Duplicate ID detected: " + id).isTrue();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        doneLatch.await();
        pool.shutdownNow();
        generator.shutdown();

        assertThat(generated).hasSize(total);
        assertThat(dbMaxId.get()).isGreaterThanOrEqualTo(total);
    }

    @Test
    void nextCodeShouldFormatWithPrefixAndDate() {
        AtomicLong dbMaxId = new AtomicLong(0);
        SegmentIdGenerator generator = new SegmentIdGenerator(bizTag -> {
            long newMax = dbMaxId.addAndGet(100);
            return new Segment(newMax - 99, newMax, 100);
        });

        String code1 = generator.nextCode("so_no", "SO");
        String code2 = generator.nextCode("so_no", "SO");
        generator.shutdown();

        assertThat(code1).startsWith("SO").hasSize(16).endsWith("000001");
        assertThat(code2).startsWith("SO").hasSize(16).endsWith("000002");
    }
}
