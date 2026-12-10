package com.worldtraveler.rwslopes.plan;

import com.worldtraveler.rwslopes.mixin.RoadChunkPlanCompilerAccessor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.shiroha233.roadweaver.core.model.RoadData;
import net.shiroha233.roadweaver.core.model.RoadSegmentPlacement;

/**
 * WIDE_FILL: the embankment under a road, shaped like the fill of Create's mechanical
 * roller in Wide Fill mode. Directly under the road the fill is as wide as the road; each
 * block further down it is one block wider on each side. Seen in cross-section it is a
 * trapezoid with 45-degree sides.
 *
 * <p>Per column this is the highest of {@code roadY - k} over every road segment nearby,
 * where {@code k} is how many blocks the column lies past that segment's edge. The road
 * line is the same one RoadWeaver stamps (segment centre points, heights from the road's
 * target profile, bridges left out unless RoadWeaver stamps them too), so the embankment
 * meets the road RoadWeaver builds.
 */
public final class WideFill {
    private WideFill() {
    }

    /** A straight piece of road centre line. */
    private record Line(int x0, int z0, int y0, int x1, int z1, int y1, int halfWidth) {
    }

    /**
     * Fills {@code topY} and {@code roadY} (256 columns each) for one chunk.
     *
     * @param stampBridges whether RoadWeaver stamps bridge segments as ground (it does when
     *                     its bridges are turned off)
     * @return false if no column gets an embankment
     */
    public static boolean compute(ChunkPos chunk, Collection<RoadData> roads, boolean stampBridges,
                                  int maxDepth, int[] topY, int[] roadY) {
        Arrays.fill(topY, Integer.MIN_VALUE);
        Arrays.fill(roadY, Integer.MIN_VALUE);
        if (roads == null || roads.isEmpty()) {
            return false;
        }
        int minX = chunk.getMinBlockX();
        int minZ = chunk.getMinBlockZ();
        int maxX = chunk.getMaxBlockX();
        int maxZ = chunk.getMaxBlockZ();

        List<Line> lines = new ArrayList<>();
        for (RoadData road : roads) {
            if (road == null) {
                continue;
            }
            List<RoadSegmentPlacement> segments = road.roadSegmentList();
            if (segments == null || segments.size() < 2) {
                continue;
            }
            boolean[] bridge = RoadChunkPlanCompilerAccessor.rwslopes$buildBridgeMask(segments, road.spans());
            List<Integer> targets = road.targetY();
            int halfWidth = Math.max(1, (road.width() + 1) / 2);
            int reach = halfWidth + maxDepth;
            for (int i = 0; i < segments.size() - 1; i++) {
                RoadSegmentPlacement a = segments.get(i);
                RoadSegmentPlacement b = segments.get(i + 1);
                if (!RoadChunkPlanCompilerAccessor.rwslopes$isRenderable(a)
                        || !RoadChunkPlanCompilerAccessor.rwslopes$isRenderable(b)) {
                    continue;
                }
                boolean isBridge = bridge != null && (bridge[i] || bridge[i + 1]);
                if (isBridge && !stampBridges) {
                    continue;
                }
                BlockPos pa = a.middlePos();
                BlockPos pb = b.middlePos();
                if (Math.max(pa.getX(), pb.getX()) + reach < minX || Math.min(pa.getX(), pb.getX()) - reach > maxX
                        || Math.max(pa.getZ(), pb.getZ()) + reach < minZ || Math.min(pa.getZ(), pb.getZ()) - reach > maxZ) {
                    continue;
                }
                lines.add(new Line(
                        pa.getX(), pa.getZ(), RoadChunkPlanCompilerAccessor.rwslopes$targetAt(targets, i, pa.getY()),
                        pb.getX(), pb.getZ(), RoadChunkPlanCompilerAccessor.rwslopes$targetAt(targets, i + 1, pb.getY()),
                        halfWidth));
            }
        }
        if (lines.isEmpty()) {
            return false;
        }

        boolean any = false;
        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int x = minX + lx;
                int z = minZ + lz;
                int bestTop = Integer.MIN_VALUE;
                int bestRoad = Integer.MIN_VALUE;
                for (Line line : lines) {
                    // Same projection RoadWeaver uses for its stamp.
                    double dx = line.x1 - line.x0;
                    double dz = line.z1 - line.z0;
                    double lenSq = dx * dx + dz * dz;
                    double t = lenSq < 1.0E-9 ? 0.0
                            : Mth.clamp(((x - line.x0) * dx + (z - line.z0) * dz) / lenSq, 0.0, 1.0);
                    double ox = x - (line.x0 + t * dx);
                    double oz = z - (line.z0 + t * dz);
                    double dist = Math.sqrt(ox * ox + oz * oz);
                    // Blocks past the road's edge: one layer down per block out.
                    int k = (int) Math.max(0L, Math.round(dist - line.halfWidth));
                    if (k >= maxDepth) {
                        continue;
                    }
                    int y = (int) Math.round(line.y0 + t * (line.y1 - line.y0));
                    int top = y - k;
                    if (top > bestTop) {
                        bestTop = top;
                        bestRoad = y;
                    }
                }
                if (bestTop != Integer.MIN_VALUE) {
                    int column = lx | (lz << 4);
                    topY[column] = bestTop;
                    roadY[column] = bestRoad;
                    any = true;
                }
            }
        }
        return any;
    }
}
