package com.worldtraveler.rwslopes.mixin;

import com.worldtraveler.rwslopes.SlopeConfig;
import com.worldtraveler.rwslopes.plan.FillStamp;
import net.minecraft.world.level.ChunkPos;
import net.shiroha233.roadweaver.worldgen.road.RoadDensityStamp;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * FILL. RoadWeaver shapes the terrain around each road while the chunk's noise is
 * generated: through the beardifier (the density layer vanilla uses to bury structures)
 * it adds solid ground under the road and carves the space above it. Its fill tapers
 * from 0.5 to nothing over 7 blocks, so on a cliff it leaves a 7-block shelf hanging
 * over air.
 *
 * <p>In FILL mode the fill keeps its full strength all the way down to
 * {@code fillMaxDepth}. Below the natural ground the terrain is already solid, so in
 * practice this fills the air under the road down to the ground. Being terrain, the
 * fill gets the biome's surface blocks like any other ground. Columns RoadWeaver does not
 * stamp, such as bridges, are not touched.
 *
 * <p>In WIDE_FILL the fill is the embankment {@code RoadChunkPlanCompilerMixin} worked
 * out for each column instead: as wide as the road directly under it, and one block
 * wider on each side per block down.
 *
 * <p>Both modes stop at the natural ground ({@code RoadWorldgenPlanCacheMixin} samples it
 * per chunk). Below it they add nothing, so caves under the ground are not filled by
 * this addon. RoadWeaver's own fill (a few blocks under the road) is left as it is.
 */
@Mixin(value = RoadDensityStamp.class, remap = false)
public abstract class RoadDensityStampMixin implements FillStamp {
    /**
     * Density added at full strength. Vanilla-style final density bottoms out near -0.46
     * in open air, so this keeps the core of the fill solid with room to spare; the
     * stamp's own sideways falloff still rounds off the edges.
     */
    @Unique
    private static final double RWSLOPES_FILL_STRENGTH = 1.5;

    @Shadow @Final private ChunkPos chunkPos;
    @Shadow @Final private int[] fillTargetY;
    @Shadow @Final private float[] fillLateral;
    @Shadow @Final private int[] carveTargetY;
    @Shadow @Final private float[] carveLateral;

    /** WIDE_FILL embankment per column; null when the chunk has none. */
    @Unique
    private int[] rwslopes$wideTopY;
    @Unique
    private int[] rwslopes$wideRoadY;

    /** Natural ground per column; null if not sampled (fill then goes to fillMaxDepth). */
    @Unique
    private int[] rwslopes$surfaceY;

    @Override
    public void rwslopes$setSurface(int[] surfaceY) {
        rwslopes$surfaceY = surfaceY;
    }

    @Override
    public boolean rwslopes$hasFill(boolean wide) {
        if (wide) {
            return rwslopes$wideTopY != null;
        }
        for (int i = 0; i < 256; i++) {
            if (fillTargetY[i] != Integer.MIN_VALUE && fillLateral[i] > 0.0F) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void rwslopes$setWideFill(int[] topY, int[] roadY) {
        rwslopes$wideRoadY = roadY;
        rwslopes$wideTopY = topY;
    }

    /** A chunk next to a road may get an embankment but nothing else from RoadWeaver. */
    @Inject(method = "isEmpty", at = @At("HEAD"), cancellable = true)
    private void rwslopes$notEmptyWithEmbankment(CallbackInfoReturnable<Boolean> cir) {
        if (rwslopes$wideTopY != null) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "density", at = @At("HEAD"), cancellable = true)
    private void rwslopes$fillToGround(int x, int y, int z, CallbackInfoReturnable<Double> cir) {
        SlopeConfig.Snapshot cfg = SlopeConfig.current();
        if (!cfg.fillBelow()) {
            return;
        }
        int lx = x - chunkPos.getMinBlockX();
        int lz = z - chunkPos.getMinBlockZ();
        if ((lx | lz) < 0 || lx >= 16 || lz >= 16) {
            return;
        }
        int column = lx | (lz << 4);
        int[] surface = rwslopes$surfaceY;
        if (surface != null && y < surface[column]) {
            // Natural ground (or a cave in it): none of our fill. RoadWeaver's own shaping
            // still applies here, including its few blocks of fill under the road.
            return;
        }
        if (cfg.wideFill()) {
            rwslopes$wideFill(column, y, cfg.fillMaxDepth(), cir);
            return;
        }
        int target = fillTargetY[column];
        if (target == Integer.MIN_VALUE || y >= target || target - 1 - y >= cfg.fillMaxDepth()) {
            return;
        }
        float lateral = fillLateral[column];
        if (lateral > 0.0F) {
            cir.setReturnValue(lateral * RWSLOPES_FILL_STRENGTH);
        }
    }

    @Unique
    private void rwslopes$wideFill(int column, int y, int maxDepth, CallbackInfoReturnable<Double> cir) {
        int[] topY = rwslopes$wideTopY;
        if (topY == null) {
            return;
        }
        int top = topY[column];
        if (top == Integer.MIN_VALUE || y >= top || rwslopes$wideRoadY[column] - 1 - y >= maxDepth) {
            return;
        }
        // Never bury another road: leave the space RoadWeaver carves above a road alone.
        int carve = carveTargetY[column];
        if (carve != Integer.MIN_VALUE && carveLateral[column] > 0.0F && y >= carve) {
            return;
        }
        cir.setReturnValue(RWSLOPES_FILL_STRENGTH);
    }
}
