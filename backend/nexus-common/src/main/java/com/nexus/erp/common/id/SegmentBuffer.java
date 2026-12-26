package com.nexus.erp.common.id;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class SegmentBuffer {

    private final String bizTag;
    private final Segment[] segments = new Segment[2];
    private volatile int currentPos = 0;
    private volatile boolean nextReady = false;
    private volatile boolean initOk = false;
    private final AtomicBoolean threadRunning = new AtomicBoolean(false);
    private final ReadWriteLock lock = new ReentrantReadWriteLock();

    public SegmentBuffer(String bizTag) {
        this.bizTag = bizTag;
    }

    public String getBizTag() {
        return bizTag;
    }

    public Segment getCurrent() {
        return segments[currentPos];
    }

    public void setCurrent(Segment segment) {
        segments[currentPos] = segment;
    }

    public int nextPos() {
        return (currentPos + 1) % 2;
    }

    public void setNext(Segment segment) {
        segments[nextPos()] = segment;
    }

    public void switchPos() {
        currentPos = nextPos();
        nextReady = false;
    }

    public boolean isNextReady() {
        return nextReady;
    }

    public void setNextReady(boolean nextReady) {
        this.nextReady = nextReady;
    }

    public boolean isInitOk() {
        return initOk;
    }

    public void setInitOk(boolean initOk) {
        this.initOk = initOk;
    }

    public AtomicBoolean getThreadRunning() {
        return threadRunning;
    }

    public Lock rLock() {
        return lock.readLock();
    }

    public Lock wLock() {
        return lock.writeLock();
    }
}
