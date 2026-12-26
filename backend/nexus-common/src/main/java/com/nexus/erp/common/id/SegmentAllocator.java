package com.nexus.erp.common.id;

@FunctionalInterface
public interface SegmentAllocator {

    /**
     * Atomically allocates the next ID segment [min, max] for the given bizTag.
     */
    Segment allocate(String bizTag);
}
