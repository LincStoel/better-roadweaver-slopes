package com.worldtraveler.rwslopes.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.worldtraveler.rwslopes.plan.CutContext;
import com.worldtraveler.rwslopes.plan.RoadPlanAdjuster;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.shiroha233.roadweaver.config.sub.RoadGenerationConfig;
import net.shiroha233.roadweaver.core.model.RoadData;
import net.shiroha233.roadweaver.core.model.RoadSegmentPlacement;
import net.shiroha233.roadweaver.core.model.RoadSpan;
import net.shiroha233.roadweaver.core.model.StructureConnection;
import net.shiroha233.roadweaver.features.path.pathlogic.core.Road;
import net.shiroha233.roadweaver.pathfinding.cache.TerrainSamplingCache;
import net.shiroha233.roadweaver.pathfinding.terrain.PathTerrainField;
import net.shiroha233.roadweaver.planning.path.PlannedPathCache;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Disabled bridges, at plan time. {@code generateRoad} computes the road's height
 * profile after its spans (bridges, tunnels) are known, then stores the road and
 * precomputes its roadside structures and villages. Everything that later builds the
 * road in a chunk reads what is stored, so a decision made here is the same in every
 * chunk the road crosses.
 */
@Mixin(value = Road.class, remap = false)
public abstract class RoadMixin {
    private static final String PRECOMPUTE_ARGS =
            "(Lnet/minecraft/server/level/ServerLevel;Ljava/util/List;Ljava/util/List;I"
                    + "Lnet/shiroha233/roadweaver/pathfinding/cache/TerrainSamplingCache;"
                    + "Lnet/shiroha233/roadweaver/pathfinding/terrain/PathTerrainField;"
                    + "Lnet/minecraft/util/RandomSource;Ljava/util/List;)I";

    @Shadow @Final private ServerLevel level;
    @Shadow @Final private StructureConnection connection;

    /** Disabled bridges: drop the bridge spans before RoadWeaver plans heights with them. */
    @WrapOperation(
            method = "generateRoad",
            at = @At(value = "INVOKE",
                    target = "Lnet/shiroha233/roadweaver/pathfinding/PathSpanExtractor;extractSpans(Ljava/util/List;Lnet/minecraft/server/level/ServerLevel;Lnet/shiroha233/roadweaver/pathfinding/cache/TerrainSamplingCache;Lnet/shiroha233/roadweaver/pathfinding/terrain/PathTerrainField;I)Ljava/util/List;"))
    private List<RoadSpan> rwslopes$removeBridges(
            List<RoadSegmentPlacement> segments, ServerLevel level, TerrainSamplingCache cache,
            PathTerrainField terrain, int minWaterDepth, Operation<List<RoadSpan>> original) {
        List<RoadSpan> spans = original.call(segments, level, cache, terrain, minWaterDepth);
        return RoadPlanAdjuster.removeBridges(segments, spans);
    }

    /** Leave out the segments of removed bridges. */
    @WrapOperation(
            method = "generateRoad",
            at = @At(value = "INVOKE",
                    target = "Lnet/shiroha233/roadweaver/features/path/pathlogic/core/Road;computeTargetY(Lnet/minecraft/server/level/ServerLevel;Ljava/util/List;Ljava/util/List;Lnet/shiroha233/roadweaver/pathfinding/cache/TerrainSamplingCache;Lnet/shiroha233/roadweaver/config/sub/RoadGenerationConfig;)Ljava/util/List;"))
    private List<Integer> rwslopes$adjustPlan(
            ServerLevel level, List<RoadSegmentPlacement> segments, List<RoadSpan> spans,
            TerrainSamplingCache cache, RoadGenerationConfig cfg, Operation<List<Integer>> original) {
        List<Integer> targetY = original.call(level, segments, spans, cache, cfg);
        return RoadPlanAdjuster.adjust(segments, targetY);
    }

    /** Store the road with its cut stretches emptied. */
    @WrapOperation(
            method = "generateRoad",
            at = @At(value = "INVOKE",
                    target = "Lnet/shiroha233/roadweaver/persistence/sharded/RoadShardStorage;addRoad(Lnet/minecraft/server/level/ServerLevel;Lnet/shiroha233/roadweaver/core/model/RoadData;)V"))
    private void rwslopes$storeCutRoad(ServerLevel level, RoadData road, Operation<Void> original) {
        original.call(level, CutContext.apply(road));
    }

    /** Roadside structures only beside the stretches that are built. */
    @WrapOperation(
            method = "generateRoad",
            at = @At(value = "INVOKE",
                    target = "Lnet/shiroha233/roadweaver/structures/precompute/RoadsideStructurePrecomputer;precomputeStructures" + PRECOMPUTE_ARGS))
    private int rwslopes$structuresOnKeptStretches(
            ServerLevel level, List<RoadSegmentPlacement> segments, List<RoadSpan> spans, int width,
            TerrainSamplingCache cache, PathTerrainField terrain, RandomSource random, List<Integer> targetY,
            Operation<Integer> original) {
        return perKeptStretch(level, segments, spans, width, cache, terrain, random, targetY, original);
    }

    /** Roadside villages only beside the stretches that are built. */
    @WrapOperation(
            method = "generateRoad",
            at = @At(value = "INVOKE",
                    target = "Lnet/shiroha233/roadweaver/structures/precompute/RoadsideVillagePrecomputer;precomputeVillages" + PRECOMPUTE_ARGS))
    private int rwslopes$villagesOnKeptStretches(
            ServerLevel level, List<RoadSegmentPlacement> segments, List<RoadSpan> spans, int width,
            TerrainSamplingCache cache, PathTerrainField terrain, RandomSource random, List<Integer> targetY,
            Operation<Integer> original) {
        return perKeptStretch(level, segments, spans, width, cache, terrain, random, targetY, original);
    }

    private static int perKeptStretch(
            ServerLevel level, List<RoadSegmentPlacement> segments, List<RoadSpan> spans, int width,
            TerrainSamplingCache cache, PathTerrainField terrain, RandomSource random, List<Integer> targetY,
            Operation<Integer> original) {
        if (segments == null || targetY == null || targetY.size() != segments.size()) {
            return original.call(level, segments, spans, width, cache, terrain, random, targetY);
        }
        return CutContext.forEachKeptStretch(segments.size(), (from, to) -> {
            if (from == 0 && to == segments.size()) {
                return original.call(level, segments, spans, width, cache, terrain, random, targetY);
            }
            return original.call(level, new ArrayList<>(segments.subList(from, to)), spans, width, cache, terrain,
                    random, new ArrayList<>(targetY.subList(from, to)));
        });
    }

    /**
     * Returns null for a road with nothing left to build, which RoadWeaver already treats
     * as a failed connection that is not retried. Throwing out of {@code generateRoad}
     * rather than returning from the middle of it lets its {@code finally} block still
     * dispose the terrain field and clear the sampling cache.
     */
    @WrapMethod(method = "generateRoad")
    private RoadData rwslopes$handleCancelled(int maxSteps, Operation<RoadData> original) {
        try {
            return original.call(maxSteps);
        } catch (RoadPlanAdjuster.Cancelled cancelled) {
            // generateRoad discards the planned path only on success; do it here too so a
            // cancelled road does not leave its path cached for the rest of the session.
            PlannedPathCache.discard(this.level, this.connection);
            return null;
        } finally {
            CutContext.clear();
        }
    }
}
