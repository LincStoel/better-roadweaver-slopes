package com.worldtraveler.rwslopes.mixin;

import com.worldtraveler.rwslopes.SlopeConfig;
import com.craisinlord.integrated_api.world.terrainadaptation.beardifier.EnhancedBeardifierData;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.shiroha233.roadweaver.beardifier.RoadBeardifierAccess;
import net.shiroha233.roadweaver.worldgen.road.RoadChunkPlan;
import net.shiroha233.roadweaver.worldgen.road.RoadDensityStamp;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds RoadWeaver's road shaping back when Integrated API is installed.
 *
 * <p>Both mods hook the end of {@code Beardifier.compute}, and both hooks are cancellable
 * and always set the return value. Setting it cancels the rest of the chain, so only the
 * first hook runs. Integrated API's runs first (priority 100), so RoadWeaver's never adds
 * the road's cut and fill, even when the road plan is attached (see
 * {@code NoiseBasedChunkGeneratorMixin}).
 *
 * <p>Integrated API's hook does its work in {@code EnhancedBeardifierHelper.computeDensity},
 * which nothing else calls. This adds the road density to that method's result. It
 * runs only when Integrated API's hook runs, and then RoadWeaver's did not, so the road
 * is never counted twice. The body matches RoadWeaver's own {@code addRoadDensity}, so
 * FILL and WIDE_FILL (which hook {@code RoadDensityStamp.density}) apply as usual.
 *
 * <p>Off when {@code integratedApiCompat} is off.
 *
 * <p>{@link Pseudo}: without Integrated API the target is missing and this is skipped.
 */
@Pseudo
@Mixin(targets = "com.craisinlord.integrated_api.world.terrainadaptation.beardifier.EnhancedBeardifierHelper", remap = false)
public abstract class IntegratedApiBeardifierMixin {
    @Inject(method = "computeDensity", at = @At("RETURN"), cancellable = true, require = 0)
    private static void rwslopes$addRoadDensity(DensityFunction.FunctionContext context, double base,
                                                EnhancedBeardifierData data, CallbackInfoReturnable<Double> cir) {
        if (!SlopeConfig.current().integratedApiCompat()) {
            return;
        }
        if (!(data instanceof RoadBeardifierAccess access)) {
            return;
        }
        RoadChunkPlan plan = access.roadweaver$getRoadChunkPlan();
        if (plan == null) {
            return;
        }
        RoadDensityStamp stamp = plan.densityStamp();
        if (stamp == null || stamp.isEmpty()) {
            return;
        }
        double road = stamp.density(context.blockX(), context.blockY(), context.blockZ());
        if (road != 0.0) {
            cir.setReturnValue(cir.getReturnValue() + road);
        }
    }
}
