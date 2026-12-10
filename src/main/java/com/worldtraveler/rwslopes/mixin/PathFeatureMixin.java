package com.worldtraveler.rwslopes.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.worldtraveler.rwslopes.plan.CutContext;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.shiroha233.roadweaver.config.ModConfig;
import net.shiroha233.roadweaver.core.model.RoadSegmentPlacement;
import net.shiroha233.roadweaver.features.path.PathFeature;
import net.shiroha233.roadweaver.features.path.decoration.system.DecorationPlanner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Disabled bridges: no lamps, signs or other decorations on the stretches left out of a road.
 * RoadWeaver plans those per segment from its centre point, which a left-out segment
 * still has.
 */
@Mixin(value = PathFeature.class, remap = false)
public abstract class PathFeatureMixin {
    @WrapOperation(
            method = "processRoadSlice",
            at = @At(value = "INVOKE",
                    target = "Lnet/shiroha233/roadweaver/features/path/decoration/system/DecorationPlanner;addDecoration(Lnet/minecraft/world/level/WorldGenLevel;Ljava/util/Set;Lnet/minecraft/core/BlockPos;ILnet/minecraft/core/BlockPos;Lnet/minecraft/core/BlockPos;Ljava/util/List;ILnet/minecraft/util/RandomSource;Lnet/shiroha233/roadweaver/config/ModConfig;Lnet/shiroha233/roadweaver/features/path/decoration/system/DecorationPlanner$Mode;)V"))
    private static void rwslopes$noDecorationsOnCutStretches(
            WorldGenLevel world, Set<?> planned, BlockPos pos, int a, BlockPos b, BlockPos c, List<?> list, int d,
            RandomSource random, ModConfig cfg, DecorationPlanner.Mode mode, Operation<Void> original,
            @Local RoadSegmentPlacement segment) {
        if (CutContext.isLeftOut(segment)) {
            return;
        }
        original.call(world, planned, pos, a, b, c, list, d, random, cfg, mode);
    }
}
