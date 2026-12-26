package com.nexus.erp.common.id;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Leaf-Segment Dual-Buffer ID Generator.
 * Allocates segments atomically from MySQL (step = 10000), serves IDs in-memory via AtomicLong,
 * and asynchronously prefetches the next buffer when 80% of the current segment is consumed.
 */
@Slf4j
@Service
public class SegmentIdGenerator {

    public static final String GLOBAL_ID_TAG = "global_id";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final SegmentAllocator allocator;
    private final ConcurrentHashMap<String, SegmentBuffer> cache = new ConcurrentHashMap<>();
    private final ExecutorService prefetchExecutor;

    public SegmentIdGenerator(SegmentAllocator allocator) {
        this.allocator = allocator;
        AtomicInteger threadIndex = new AtomicInteger(1);
        ThreadFactory factory = r -> {
            Thread t = new Thread(r, "leaf-segment-prefetch-" + threadIndex.getAndIncrement());
            t.setDaemon(true);
            return t;
        };
        this.prefetchExecutor = Executors.newFixedThreadPool(2, factory);
    }

    public long nextId() {
        return nextId(GLOBAL_ID_TAG);
    }

    public long nextId(String bizTag) {
        SegmentBuffer buffer = cache.computeIfAbsent(bizTag, SegmentBuffer::new);
        if (!buffer.isInitOk()) {
            synchronized (buffer) {
                if (!buffer.isInitOk()) {
                    Segment first = allocator.allocate(bizTag);
                    buffer.setCurrent(first);
                    buffer.setInitOk(true);
                    log.debug("Initialized Leaf-Segment [{}]: [{}, {}]", bizTag, first.getMin(), first.getMax());
                }
            }
        }
        return getIdFromBuffer(buffer);
    }

    /**
     * Generates a formatted business document number, e.g. SO20261226000001.
     */
    public String nextCode(String bizTag, String prefix) {
        long seq = nextId(bizTag);
        String date = LocalDate.now().format(DATE_FMT);
        return String.format("%s%s%06d", prefix, date, seq % 1_000_000L);
    }

    private long getIdFromBuffer(SegmentBuffer buffer) {
        while (true) {
            buffer.rLock().lock();
            try {
                Segment segment = buffer.getCurrent();
                long value = segment.getAndIncrement();
                if (value <= segment.getMax()) {
                    if (!buffer.isNextReady()
                            && segment.shouldPrefetch(value)
                            && buffer.getThreadRunning().compareAndSet(false, true)) {
                        prefetchExecutor.execute(() -> prefetchNextSegment(buffer));
                    }
                    return value;
                }
            } finally {
                buffer.rLock().unlock();
            }

            waitAndSleepIfPrefetching(buffer);

            buffer.wLock().lock();
            try {
                Segment segment = buffer.getCurrent();
                long value = segment.getAndIncrement();
                if (value <= segment.getMax()) {
                    return value;
                }
                if (buffer.isNextReady()) {
                    buffer.switchPos();
                } else {
                    Segment fresh = allocator.allocate(buffer.getBizTag());
                    buffer.setCurrent(fresh);
                    log.debug("Synchronously allocated Leaf-Segment [{}]: [{}, {}]",
                            buffer.getBizTag(), fresh.getMin(), fresh.getMax());
                }
            } finally {
                buffer.wLock().unlock();
            }
        }
    }

    private void prefetchNextSegment(SegmentBuffer buffer) {
        try {
            Segment next = allocator.allocate(buffer.getBizTag());
            buffer.wLock().lock();
            try {
                buffer.setNext(next);
                buffer.setNextReady(true);
            } finally {
                buffer.wLock().unlock();
            }
            log.debug("Prefetched next Leaf-Segment [{}]: [{}, {}]",
                    buffer.getBizTag(), next.getMin(), next.getMax());
        } catch (Exception ex) {
            log.error("Failed to prefetch next Leaf-Segment for bizTag={}", buffer.getBizTag(), ex);
        } finally {
            buffer.getThreadRunning().set(false);
        }
    }

    private void waitAndSleepIfPrefetching(SegmentBuffer buffer) {
        int roll = 0;
        while (buffer.getThreadRunning().get()) {
            roll++;
            if (roll > 100) {
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            if (roll > 200) {
                break;
            }
        }
    }

    @PreDestroy
    public void shutdown() {
        prefetchExecutor.shutdownNow();
    }
}
