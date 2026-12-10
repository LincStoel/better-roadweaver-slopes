package com.worldtraveler.rwslopes.plan;

import com.mojang.logging.LogUtils;
import com.worldtraveler.rwslopes.RoadweaverSlopes;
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
 * are still filled up from the bed, as before.
 */
public final class FillSurface {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static volatile boolean warned;

    private FillSurface() {
    }

    /** Per column ({@code x | z << 4}), or null if the sampler failed. */
    public static int[] sample(ServerLevel level, ChunkPos chunk) {
        try {
            long key = chunk.toLong();
            Map<Long, AccurateHeightChunk> sampled = AccurateHeightSampler.create(level).sampleChunks(List.of(key));
            AccurateHeightChunk heights = sampled == null ? null : sampled.get(key);
            if (heights == null) {
                warnOnce(chunk, null);
                return null;
            }
            int[] surface = new int[256];
            for (int i = 0; i < 256; i++) {
                surface[i] = heights.oceanFloorWgAt(i);
            }
            return surface;
        } catch (RuntimeException e) {
            warnOnce(chunk, e);
            return null;
        }
    }

    private static void warnOnce(ChunkPos chunk, Throwable e) {
        if (!warned) {
            warned = true;
            LOGGER.warn("[{}] could not sample the ground under roads in chunk {}; there (and wherever this "
                    + "happens again) the fill goes down to fillMaxDepth, caves included", RoadweaverSlopes.MOD_ID, chunk, e);
        }
    }
}
