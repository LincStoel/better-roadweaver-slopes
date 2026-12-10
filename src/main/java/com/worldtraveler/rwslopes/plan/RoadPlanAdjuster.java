package com.worldtraveler.rwslopes.plan;

import com.mojang.logging.LogUtils;
import com.worldtraveler.rwslopes.SlopeConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.shiroha233.roadweaver.core.model.RoadSegmentPlacement;
import net.shiroha233.roadweaver.core.model.RoadSpan;
import net.shiroha233.roadweaver.core.model.SpanType;
import org.slf4j.Logger;

/**
 * Disabled bridges, applied where RoadWeaver plans a road's height profile. Everything
 * downstream (the terrain stamp under and above the road, paving, slabs, decorations,
 * roadside structures) reads that plan, so changing it here keeps them all consistent
 * and identical across chunk borders.
 */
public final class RoadPlanAdjuster {
    private static final Logger LOGGER = LogUtils.getLogger();

    private RoadPlanAdjuster() {
    }

    /** Thrown out of RoadWeaver's planning to abandon a road with nothing left to build. */
    public static final class Cancelled extends RuntimeException {
        public static final Cancelled INSTANCE = new Cancelled();

        private Cancelled() {
            super("road cancelled: nothing left to build", null, false, false);
        }
    }

    /**
     * Called with the spans RoadWeaver just found, before it plans heights. With bridges
     * disabled, returns them without the bridge spans and records the segments those
     * covered, so {@link #adjust} cuts them. Without a bridge span, RoadWeaver plans no
     * bridge, ramp, pier or buoy there, and the emptied segments get no road either.
     * A bridge span runs from the last point on the near shore to the first on the far
     * shore, so the road stops right at the water.
     */
    public static List<RoadSpan> removeBridges(List<RoadSegmentPlacement> segments, List<RoadSpan> spans) {
        if (!SlopeConfig.current().disableBridges() || spans == null || spans.isEmpty() || segments == null) {
            return spans;
        }
        List<RoadSpan> kept = new ArrayList<>(spans.size());
        List<RoadSpan> bridges = new ArrayList<>();
        for (RoadSpan span : spans) {
            (span.type() == SpanType.BRIDGE ? bridges : kept).add(span);
        }
        if (bridges.isEmpty()) {
            return spans;
        }
        List<BlockPos> centers = new ArrayList<>(segments.size());
        for (RoadSegmentPlacement s : segments) {
            centers.add(s.middlePos());
        }
        CutContext.setRemovedBridges(spanMask(centers, bridges));
        return kept;
    }

    /**
     * Called with the heights RoadWeaver just computed, which it returns unchanged. If
     * bridges were removed from this road, records their segments in {@link CutContext}
     * to be left out, or throws {@link Cancelled} if the road is all bridge.
     */
    public static List<Integer> adjust(List<RoadSegmentPlacement> segments, List<Integer> targetY) {
        boolean[] bridges = CutContext.removedBridges();
        if (bridges == null || segments == null || bridges.length != segments.size()) {
            return targetY;
        }
        int kept = 0;
        for (boolean b : bridges) {
            if (!b) {
                kept++;
            }
        }
        if (kept == 0) {
            LOGGER.debug("Cancelled road: it is all bridge and bridges are disabled");
            throw Cancelled.INSTANCE;
        }
        LOGGER.debug("Left {} of {} blocks of bridge out of a road: bridges are disabled",
                bridges.length - kept, bridges.length);
        CutContext.set(bridges);
        return targetY;
    }

    /** Marks centre-line points inside the given spans, matched the way RoadWeaver matches them. */
    private static boolean[] spanMask(List<BlockPos> centers, List<RoadSpan> spans) {
        int n = centers.size();
        boolean[] mask = new boolean[n];
        Map<Long, Integer> index = new HashMap<>();
        for (int i = 0; i < n; i++) {
            index.put(centers.get(i).asLong(), i);
        }
        for (RoadSpan span : spans) {
            Integer si = index.get(span.start().asLong());
            Integer ei = index.get(span.end().asLong());
            if (si == null || ei == null) {
                continue;
            }
            for (int k = Math.min(si, ei); k <= Math.max(si, ei); k++) {
                mask[k] = true;
            }
        }
        return mask;
    }
}
