package com.worldtraveler.rwslopes.plan;

import com.mojang.logging.LogUtils;
import com.worldtraveler.rwslopes.RoadweaverSlopes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.shiroha233.roadweaver.pathfinding.cache.AccurateHeightChunk;
import net.shiroha233.roadweaver.pathfinding.cache.AccurateHeightSampler;
import org.slf4j.Logger;

/**
 * The natural ground height of a chunk, so the fill can stop on it. Uses RoadWeaver's
 * own sampler: it runs the terrain noise with no beardifier (so without RoadWeaver's
 * road shaping), caches per chunk, and has usually sampled these chunks already while
 * planning the road. Water is ignored (ocean-floor heightmap), so roads across water
 * are still filled up from the bed, as before. Columns with water (or lava) above the
 * ground are marked, for WIDE_FILL's {@code cliffOverWater}.
 */
public final class FillSurface {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile boolean warned;

    private FillSurface() {
    }

    /**
     * One chunk's natural ground, per column ({@code x | z << 4}).
     *
     * @param groundY the Y just above the highest solid block
     * @param wet     true where fluid sits on that ground (the world surface is above it)
     */
    public record Sample(int[] groundY, boolean[] wet) {
    }

    /** The chunk's ground, or null if the sampler failed. */
    public static Sample sample(ServerLevel level, ChunkPos chunk) {
        try {
            long key = chunk.toLong();
            Map<Long, AccurateHeightChunk> sampled = AccurateHeightSampler.create(level).sampleChunks(List.of(key));
            AccurateHeightChunk heights = sampled == null ? null : sampled.get(key);
            if (heights == null) {
                warnOnce(chunk, null);
                return null;
            }
            int[] surface = new int[256];
            boolean[] wet = new boolean[256];
            for (int i = 0; i < 256; i++) {
                surface[i] = heights.oceanFloorWgAt(i);
                wet[i] = heights.worldSurfaceWgAt(i) > surface[i];
            }
            return new Sample(surface, wet);
        } catch (RuntimeException e) {
            warnOnce(chunk, e);
            return null;
        }
    }

    /**
     * The natural ground around one chunk being compiled, sampled a chunk at a time as it
     * is asked for. Not thread-safe: one per compile.
     */
    public static final class Area {
        private final ServerLevel level;
        private final Map<Long, Sample> chunks = new HashMap<>();
        private long lastKey = Long.MIN_VALUE;
        private Sample last;

        public Area(ServerLevel level) {
            this.level = level;
        }

        /** The chunk's ground, or null if the sampler failed. */
        public Sample chunk(ChunkPos pos) {
            long key = pos.toLong();
            if (key == lastKey) {
                return last;
            }
            Sample s = chunks.computeIfAbsent(key, k -> {
                Sample sampled = sample(level, pos);
                return sampled == null ? FAILED : sampled;
            });
            lastKey = key;
            last = s == FAILED ? null : s;
            return last;
        }

        /** The Y just above the highest solid block at x, z; {@link Integer#MIN_VALUE} if unknown. */
        public int groundAt(int x, int z) {
            Sample s = chunk(new ChunkPos(x >> 4, z >> 4));
            return s == null ? Integer.MIN_VALUE : s.groundY()[(x & 15) | ((z & 15) << 4)];
        }

        /** True if fluid sits on the ground at x, z; false if unknown. */
        public boolean wetAt(int x, int z) {
            Sample s = chunk(new ChunkPos(x >> 4, z >> 4));
            return s != null && s.wet()[(x & 15) | ((z & 15) << 4)];
        }

        private static final Sample FAILED = new Sample(new int[0], new boolean[0]);
    }

    private static void warnOnce(ChunkPos chunk, Throwable e) {
        if (!warned) {
            warned = true;
            LOGGER.warn("[{}] could not sample the ground under roads in chunk {}; there (and wherever this "
                    + "happens again) the fill goes down to fillMaxDepth, caves included", RoadweaverSlopes.MOD_ID, chunk, e);
        }
    }
}
