package com.worldtraveler.rwslopes.mixin;

import java.util.List;
import net.shiroha233.roadweaver.core.model.RoadSegmentPlacement;
import net.shiroha233.roadweaver.core.model.RoadSpan;
import net.shiroha233.roadweaver.worldgen.road.RoadChunkPlanCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** RoadWeaver's own helpers, so WIDE_FILL reads roads exactly the way its stamp does. */
@Mixin(value = RoadChunkPlanCompiler.class, remap = false)
public interface RoadChunkPlanCompilerAccessor {
    @Invoker("isRenderable")
    static boolean rwslopes$isRenderable(RoadSegmentPlacement segment) {
        throw new AssertionError();
    }

    @Invoker("targetAt")
    static int rwslopes$targetAt(List<Integer> targets, int index, int fallback) {
        throw new AssertionError();
    }

    @Invoker("buildBridgeMask")
    static boolean[] rwslopes$buildBridgeMask(List<RoadSegmentPlacement> segments, List<RoadSpan> spans) {
        throw new AssertionError();
    }
}
