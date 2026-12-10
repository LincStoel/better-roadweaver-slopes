package com.worldtraveler.rwslopes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.worldtraveler.rwslopes.SlopeConfig;
import com.worldtraveler.rwslopes.plan.FillStamp;
import com.worldtraveler.rwslopes.plan.FillSurface;
import com.worldtraveler.rwslopes.plan.WideFill;
import java.util.Collection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.shiroha233.roadweaver.core.model.RoadData;
import net.shiroha233.roadweaver.worldgen.road.RoadChunkPlan;
import net.shiroha233.roadweaver.worldgen.road.RoadWorldgenPlanCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * The chunk plan RoadWeaver compiles (once per chunk, then cached) for the beardifier.
 *
 * <ul>
 * <li>WIDE_FILL: RoadWeaver compiles a chunk's plan from the roads within 32 blocks of
 *     it ({@code QUERY_MARGIN_BLOCKS}). An embankment can spread up to
 *     {@code min(fillMaxDepth, wideFillMaxSpread)} blocks past a road's edge, so roads that far away are fetched
 *     too. RoadWeaver's own stamp still only uses the segments that reach the chunk.</li>
 * <li>Both fill modes: when the chunk has anything to fill, its natural ground height
 *     is sampled, so the fill stops at the ground instead of filling caves under it.</li>
 * <li>WIDE_FILL with {@code cliffOverDrops}: the embankment is worked out again with the natural ground around the
 *     chunk (sampled as far out as the slope can reach), so each part of the slope is
 *     kept only where it lands; elsewhere the road's edge drops straight down. With
 *     {@code cliffGradient} (and for it, {@code cliffOverWater} too) the slope is instead
 *     steepened to meet the furthest usable ground.</li>
 * </ul>
 */
@Mixin(value = RoadWorldgenPlanCache.class, remap = false)
public abstract class RoadWorldgenPlanCacheMixin {
    @ModifyConstant(method = "compile", constant = @Constant(intValue = 32), require = 4)
    private static int rwslopes$widenQuery(int margin) {
        SlopeConfig.Snapshot cfg = SlopeConfig.current();
        if (!cfg.wideFill()) {
            return margin;
        }
        // Road half-widths are small; 16 covers any sane roadWidth.
        return Math.max(margin, Math.min(cfg.fillMaxDepth(), cfg.wideFillMaxSpread()) + 16);
    }

    @WrapOperation(
            method = "compile",
            at = @At(value = "INVOKE",
                    target = "Lnet/shiroha233/roadweaver/worldgen/road/RoadChunkPlanCompiler;compile(Lnet/minecraft/world/level/ChunkPos;Ljava/util/Collection;ZIJ)Lnet/shiroha233/roadweaver/worldgen/road/RoadChunkPlan;"))
    private static RoadChunkPlan rwslopes$sampleSurface(ChunkPos chunkPos, Collection<RoadData> roads, boolean stampBridges,
                                                        int clearHeight, long revision, Operation<RoadChunkPlan> original,
                                                        @Local(argsOnly = true) ServerLevel level) {
        RoadChunkPlan plan = original.call(chunkPos, roads, stampBridges, clearHeight, revision);
        SlopeConfig.Snapshot cfg = SlopeConfig.current();
        if (!cfg.fillBelow() || plan == null || plan.densityStamp() == null) {
            return plan;
        }
        FillStamp stamp = (FillStamp) (Object) plan.densityStamp();
        if (!stamp.rwslopes$hasFill(cfg.wideFill())) {
            return plan;
        }
        FillSurface.Area area = new FillSurface.Area(level);
        if (cfg.wideFill() && (cfg.cliffOverDrops() || cfg.gradientOverWater())) {
            // Again, now with the ground: the slope is kept only where it lands (or steepened to land).
            int[] topY = new int[256];
            int[] roadY = new int[256];
            if (WideFill.compute(chunkPos, roads, stampBridges, cfg.fillMaxDepth(), cfg.wideFillMaxSpread(),
                    area, cfg.cliffOverDrops(), cfg.gradientOverWater(), cfg.cliffGradient(), topY, roadY)) {
                stamp.rwslopes$setWideFill(topY, roadY);
            } else {
                stamp.rwslopes$setWideFill(null, null);
                return plan;
            }
        }
        FillSurface.Sample surface = area.chunk(chunkPos);
        if (surface != null) {
            stamp.rwslopes$setSurface(surface.groundY(), surface.wet());
        }
        return plan;
    }
}
