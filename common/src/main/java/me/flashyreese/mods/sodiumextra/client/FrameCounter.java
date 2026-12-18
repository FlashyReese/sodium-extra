package me.flashyreese.mods.sodiumextra.client;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongHeapPriorityQueue;

public class FrameCounter {
    private static final FrameCounter INSTANCE = new FrameCounter();
    // frame start times; the one at firstFrame only marks the start of the oldest frame in the window
    private final LongArrayList frameTimes = new LongArrayList();
    private final LongHeapPriorityQueue slowestFrames = new LongHeapPriorityQueue();
    private final long smoothWindow = 500_000_000L; // 0.5 seconds in nanoseconds
    private final long windowNanos = 5_000_000_000L;    // 5 seconds in nanoseconds
    private final long updateIntervalNanos = 500_000_000L; // 0.5 seconds in nanoseconds
    // readers poll at least once per client tick, so this only elapses once nothing displays the stats
    private final long idleTimeoutNanos = 1_000_000_000L; // 1 second in nanoseconds
    private int firstFrame;
    private boolean queried;
    private long lastQueryTime;
    private long lastUpdateTime = 0;
    private double cachedSmoothFps = 0;
    private double cachedAverageFps = 0;
    private double cachedOnePercentLowFps = 0;
    private double cachedPointOnePercentLowFps = 0;

    public static FrameCounter getInstance() {
        return FrameCounter.INSTANCE;
    }

    public synchronized void onFrame() {
        if (!this.queried && this.frameTimes.isEmpty()) return;

        long now = System.nanoTime();
        if (this.queried) {
            this.queried = false;
            this.lastQueryTime = now;
        } else if (now - this.lastQueryTime > this.idleTimeoutNanos) {
            this.frameTimes.clear();
            this.firstFrame = 0;
            return;
        }

        this.frameTimes.add(now);
        int lastFrame = this.frameTimes.size() - 1;

        // Trim old samples
        while (this.firstFrame < lastFrame && now - this.frameTimes.getLong(this.firstFrame + 1) > this.windowNanos) {
            this.firstFrame++;
        }
        // compacting only once half the list has expired keeps the copying amortized O(1) per frame
        if (this.firstFrame > lastFrame / 2) {
            this.frameTimes.removeElements(0, this.firstFrame);
            lastFrame -= this.firstFrame;
            this.firstFrame = 0;
        }

        // Throttle stat computation
        if (lastFrame > this.firstFrame && now - this.lastUpdateTime >= this.updateIntervalNanos) {
            this.lastUpdateTime = now;
            this.updateStats(now, lastFrame);
        }
    }

    private void updateStats(long now, int lastFrame) {
        long[] times = this.frameTimes.elements();
        int frameCount = lastFrame - this.firstFrame;
        this.cachedAverageFps = frameCount * 1_000_000_000.0 / (times[lastFrame] - times[this.firstFrame]);

        int smoothStart = lastFrame - 1;
        while (smoothStart > this.firstFrame && now - times[smoothStart] <= this.smoothWindow) {
            smoothStart--;
        }
        this.cachedSmoothFps = (lastFrame - smoothStart) * 1_000_000_000.0 / (times[lastFrame] - times[smoothStart]);

        int onePercentCount = lowFrameCount(frameCount, 1.0);
        int pointOnePercentCount = lowFrameCount(frameCount, 0.1);
        this.slowestFrames.clear();
        for (int i = this.firstFrame + 1; i <= lastFrame; i++) {
            long frameTime = times[i] - times[i - 1];
            if (this.slowestFrames.size() < onePercentCount) {
                this.slowestFrames.enqueue(frameTime);
            } else if (frameTime > this.slowestFrames.firstLong()) {
                this.slowestFrames.dequeueLong();
                this.slowestFrames.enqueue(frameTime);
            }
        }

        // the queue yields the fastest of the slowest frames first, leaving the slowest 0.1% for last
        long onePercentSum = 0;
        long pointOnePercentSum = 0;
        for (int remaining = onePercentCount; remaining > 0; remaining--) {
            long frameTime = this.slowestFrames.dequeueLong();
            onePercentSum += frameTime;
            if (remaining <= pointOnePercentCount) pointOnePercentSum += frameTime;
        }
        this.cachedOnePercentLowFps = onePercentCount * 1_000_000_000.0 / onePercentSum;
        this.cachedPointOnePercentLowFps = pointOnePercentCount * 1_000_000_000.0 / pointOnePercentSum;
    }

    private static int lowFrameCount(int frameCount, double percent) {
        return Math.max(1, (int) Math.ceil(frameCount * (percent / 100.0)));
    }

    public synchronized int getSmoothFps() {
        this.queried = true;
        return (int) Math.round(this.cachedSmoothFps);
    }

    public synchronized int getAverageFps() {
        this.queried = true;
        return (int) Math.round(this.cachedAverageFps);
    }

    public synchronized int getOnePercentLowFps() {
        this.queried = true;
        return (int) Math.round(this.cachedOnePercentLowFps);
    }

    public synchronized int getPointOnePercentLowFps() {
        this.queried = true;
        return (int) Math.round(this.cachedPointOnePercentLowFps);
    }
}
