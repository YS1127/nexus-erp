package com.nexus.erp.common.id;

import java.util.concurrent.atomic.AtomicLong;

public class Segment {

    private final AtomicLong value;
    private final long min;
    private final long max;
    private final int step;
    private final long prefetchThreshold;

    public Segment(long min, long max, int step) {
        this.min = min;
        this.max = max;
        this.step = step;
        this.value = new AtomicLong(min);
        // Prefetch next buffer when 80% of the current segment has been consumed
        this.prefetchThreshold = min + (long) (step * 0.8);
    }

    public long getAndIncrement() {
        return value.getAndIncrement();
    }

    public long getMax() {
        return max;
    }

    public long getMin() {
        return min;
    }

    public int getStep() {
        return step;
    }

    public boolean shouldPrefetch(long currentVal) {
        return currentVal >= prefetchThreshold;
    }
}
