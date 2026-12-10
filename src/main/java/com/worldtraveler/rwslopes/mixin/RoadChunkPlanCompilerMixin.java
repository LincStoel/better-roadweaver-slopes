package com.worldtraveler.rwslopes.mixin;

import com.worldtraveler.rwslopes.SlopeConfig;
import com.worldtraveler.rwslopes.plan.WideFill;
import com.worldtraveler.rwslopes.plan.FillStamp;
import java.util.Collection;
import net.minecraft.world.level.ChunkPos;
import net.shiroha233.roadweaver.core.model.RoadData;
import net.shiroha233.roadweaver.worldgen.road.RoadChunkPlan;
import net.shiroha233.roadweaver.worldgen.road.RoadChunkPlanCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * WIDE_FILL. When RoadWeaver compiles a chunk's road plan, works out the embankment for
 * every column of the chunk and hands it to the chunk's density stamp. The embankment
 * reaches past where RoadWeaver stamps anything, so chunks next to a road (and the roads
 * near them, see {@link RoadWorldgenPlanCacheMixin}) are included.
 *
 * <p>This first pass has no world to sample, so it keeps the slope everywhere. When the
 * plan is compiled for worldgen, {@link RoadWorldgenPlanCacheMixin} works it out again
 * with the natural ground, keeping the slope only where it lands.
 */
@Mixin(value = RoadChunkPlanCompiler.class, remap = false)
public abstract class RoadChunkPlanCompilerMixin {
    @Inject(method = "compile", at = @At("RETURN"))
    private static void rwslopes$addWideFill(ChunkPos chunkPos, Collection<RoadData> roads, boolean stampBridges,
                                             int clearHeight, long revision,
                                             CallbackInfoReturnable<RoadChunkPlan> cir) {
        SlopeConfig.Snapshot cfg = SlopeConfig.current();
        if (!cfg.wideFill()) {
            return;
        }
        RoadChunkPlan plan = cir.getReturnValue();
        if (plan == null || plan.densityStamp() == null) {
            return;
        }
        int[] topY = new int[256];
        int[] roadY = new int[256];
        if (WideFill.compute(chunkPos, roads, stampBridges, cfg.fillMaxDepth(), cfg.wideFillMaxSpread(), null,
                false, false, false, topY, roadY)) {
            ((FillStamp) (Object) plan.densityStamp()).rwslopes$setWideFill(topY, roadY);
        }
    }
}
