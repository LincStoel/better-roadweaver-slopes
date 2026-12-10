package com.worldtraveler.rwslopes.plan;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.shiroha233.roadweaver.core.model.RoadData;
import net.shiroha233.roadweaver.core.model.RoadSegmentPlacement;

/**
 * The segments left out of the road being planned (removed bridges) on this thread, from the
 * moment its heights are computed until {@code Road.generateRoad} returns. Thread-local
 * because RoadWeaver plans roads on several worker threads at once.
 *
 * <p>A left-out segment stays in the road with its centre point, so every index into
 * the road still lines up, but with no block positions. RoadWeaver then skips it
 * everywhere: the paver returns early, the terrain stamp only joins two consecutive
 * segments that both have positions, and the decoration mixin skips it too.
 */
public final class CutContext {
    private static final ThreadLocal<boolean[]> CURRENT = new ThreadLocal<>();
    /** Segments inside the bridge spans taken out of the road when bridges are disabled. */
    private static final ThreadLocal<boolean[]> REMOVED_BRIDGES = new ThreadLocal<>();

    private CutContext() {
    }

    static void set(boolean[] cut) {
        CURRENT.set(cut);
    }

    public static void clear() {
        CURRENT.remove();
        REMOVED_BRIDGES.remove();
    }

    /** Records the segments of the bridge spans removed from the road being planned. */
    static void setRemovedBridges(boolean[] mask) {
        REMOVED_BRIDGES.set(mask);
    }

    /** The segments of removed bridge spans, or null if none were removed. */
    static boolean[] removedBridges() {
        return REMOVED_BRIDGES.get();
    }

    /** {@code road} with the left-out segments emptied, or {@code road} itself if nothing is cut. */
    public static RoadData apply(RoadData road) {
        boolean[] cut = CURRENT.get();
        List<RoadSegmentPlacement> segments = road.roadSegmentList();
        if (cut == null || segments == null || segments.size() != cut.length) {
            return road;
        }
        List<RoadSegmentPlacement> out = new ArrayList<>(segments.size());
        for (int i = 0; i < segments.size(); i++) {
            RoadSegmentPlacement s = segments.get(i);
            out.add(cut[i] && s != null ? new RoadSegmentPlacement(s.middlePos(), List.<BlockPos>of()) : s);
        }
        return new RoadData(road.width(), road.roadType(), road.materials(), road.slabMaterials(), out,
                road.spans(), road.targetY(), road.ownerA2dKey(), road.ownerB2dKey());
    }

    /**
     * Runs {@code part} once per kept stretch of the road, given its start (inclusive) and
     * end (exclusive) segment index, and sums the results. Without a cut, runs it once
     * over the whole road of {@code size} segments.
     */
    public static int forEachKeptStretch(int size, IntBinaryOperator part) {
        boolean[] cut = CURRENT.get();
        if (cut == null || cut.length != size) {
            return part.applyAsInt(0, size);
        }
        int total = 0;
        int i = 0;
        while (i < size) {
            if (cut[i]) {
                i++;
                continue;
            }
            int end = i;
            while (end < size && !cut[end]) {
                end++;
            }
            total += part.applyAsInt(i, end);
            i = end;
        }
        return total;
    }

    /** True if a segment was left out of its road (see {@link #apply}). */
    public static boolean isLeftOut(RoadSegmentPlacement segment) {
        return segment != null && segment.positions() != null && segment.positions().isEmpty();
    }
}
