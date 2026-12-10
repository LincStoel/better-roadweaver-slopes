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
 *
 * <p>The slope spreads at most {@code maxSpread} blocks past the road's edge. Past that
 * the column gets no embankment, so the last column of the slope is a straight wall down
 * to the ground: width and depth are limited separately.
 *
 * <p>Given the natural ground, the slope is kept only where it lands. Looking outward from
 * a column along the slope, it lands if the slope runs into the ground somewhere before
 * the spread limit, or if the fill of its last column still reaches the ground within
 * {@code maxDepth}. Where it does not (a road along a mountainside, the downhill side of
 * a ridge), the column gets no slope and the embankment there is a straight wall under
 * the road's edge, down to the ground or to {@code maxDepth}, instead of a slab hanging
 * over the drop.
 *
 * <p>With {@code gradient}, a column the slope above would leave out (over water with
 * {@code avoidWater}, or not landing with {@code landOnDrops}) is not cut off. The ray from
 * the road is followed out to the furthest column {@code J} (within the spread limit) up to
 * which every column is usable ground: dry, and with {@code landOnDrops} no deeper than
 * {@code maxDepth} below the road. The slope there is the straight line from the road's
 * edge down to that ground, {@code (roadY - ground(J)) / J} blocks down per block out
 * (never shallower than 1), so a steep drop or a shore gets a steeper ramp instead of a
 * hard cliff. Columns past {@code J} still get nothing.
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
     * @param maxSpread    blocks past the road's edge the slope may reach
     * @param ground       the natural ground around the chunk, to keep the slope only where
     *                     it lands; null keeps it everywhere
     * @param landOnDrops  keep the slope only where it lands ({@code cliffOverDrops})
     * @param avoidWater   no slope over water or lava ({@code cliffOverWater})
     * @param gradient     steepen the slope to meet the furthest usable ground instead of
     *                     leaving it out ({@code cliffGradient})
     * @return false if no column gets an embankment
     */
    public static boolean compute(ChunkPos chunk, Collection<RoadData> roads, boolean stampBridges,
                                  int maxDepth, int maxSpread, FillSurface.Area ground,
                                  boolean landOnDrops, boolean avoidWater, boolean gradient,
                                  int[] topY, int[] roadY) {
        int lastK = Math.min(maxSpread, maxDepth - 1);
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
            int reach = halfWidth + Math.min(maxSpread, maxDepth);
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
                    // Past the spread limit, or so deep the fill would stop above it anyway.
                    if (k > maxSpread || k >= maxDepth) {
                        continue;
                    }
                    int y = (int) Math.round(line.y0 + t * (line.y1 - line.y0));
                    int top = y - k;
                    if (top <= bestTop) {
                        // A steepened slope is never higher than the plain one either.
                        continue;
                    }
                    if (k > 0 && ground != null) {
                        double px = x - ox;
                        double pz = z - oz;
                        double ux = ox / dist;
                        double uz = oz / dist;
                        boolean plain = (!landOnDrops
                                || lands(ground, px, pz, ux, uz, line.halfWidth, y, k, lastK, maxDepth))
                                && (!avoidWater || !wetAt(ground, px, pz, ux, uz, line.halfWidth, k));
                        if (!plain) {
                            if (!gradient) {
                                continue;
                            }
                            top = steepenedTop(ground, px, pz, ux, uz, line.halfWidth, y, k, maxSpread, maxDepth,
                                    landOnDrops, avoidWater);
                            if (top <= bestTop) {
                                continue;
                            }
                        }
                    }
                    bestTop = top;
                    bestRoad = y;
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

    /** Whether the column {@code j} blocks past the road's edge, along the ray, has fluid on its ground. */
    private static boolean wetAt(FillSurface.Area ground, double px, double pz, double ux, double uz,
                                 int halfWidth, int j) {
        double r = halfWidth + j;
        return ground.wetAt(Mth.floor(px + ux * r + 0.5), Mth.floor(pz + uz * r + 0.5));
    }

    /**
     * The top of the steepened slope at {@code k} blocks past the road's edge, or
     * {@link Integer#MIN_VALUE} if {@code k} lies past the furthest usable ground. Usable
     * ground: known, dry with {@code avoidWater}, and no deeper than {@code maxDepth} below
     * the road with {@code landOnDrops}; the ray stops at the first column that is not.
     * The slope is the straight line from the road's edge down to the ground at the
     * furthest usable column, and never shallower than one block down per block out.
     */
    private static int steepenedTop(FillSurface.Area ground, double px, double pz, double ux, double uz,
                                    int halfWidth, int roadY, int k, int maxSpread, int maxDepth,
                                    boolean landOnDrops, boolean avoidWater) {
        int furthest = 0;
        int furthestGround = roadY;
        for (int j = 1; j <= maxSpread; j++) {
            double r = halfWidth + j;
            int gx = Mth.floor(px + ux * r + 0.5);
            int gz = Mth.floor(pz + uz * r + 0.5);
            int g = ground.groundAt(gx, gz);
            if (g == Integer.MIN_VALUE
                    || (avoidWater && ground.wetAt(gx, gz))
                    || (landOnDrops && g < roadY - maxDepth)) {
                break;
            }
            furthest = j;
            furthestGround = g;
        }
        if (k > furthest) {
            return Integer.MIN_VALUE;
        }
        double perBlock = Math.max(1.0, (roadY - furthestGround) / (double) furthest);
        return roadY - (int) Math.round(k * perBlock);
    }

    /**
     * Whether the slope, followed outward from {@code fromK} blocks past the road's edge,
     * lands: runs into the ground before {@code lastK}, or has its last column's fill
     * reach the ground within {@code maxDepth}. Unknown ground counts as landing, so a
     * failed sample keeps the plain embankment.
     *
     * @param px     the nearest point on the road's centre line
     * @param ux     the unit direction outward from it
     * @param roadY  the road's height there
     */
    private static boolean lands(FillSurface.Area ground, double px, double pz, double ux, double uz,
                                 int halfWidth, int roadY, int fromK, int lastK, int maxDepth) {
        for (int j = fromK; j <= lastK; j++) {
            double r = halfWidth + j;
            int g = ground.groundAt(Mth.floor(px + ux * r + 0.5), Mth.floor(pz + uz * r + 0.5));
            if (g == Integer.MIN_VALUE || g >= roadY - j) {
                return true;
            }
            if (j == lastK && g >= roadY - maxDepth) {
                return true;
            }
        }
        return false;
    }
}
