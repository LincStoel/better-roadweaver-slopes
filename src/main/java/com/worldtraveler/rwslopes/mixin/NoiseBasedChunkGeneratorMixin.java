package com.worldtraveler.rwslopes.mixin;

import com.worldtraveler.rwslopes.SlopeConfig;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.shiroha233.roadweaver.beardifier.RoadBeardifierAccess;
import net.shiroha233.roadweaver.config.ConfigService;
import net.shiroha233.roadweaver.config.ModConfig;
import net.shiroha233.roadweaver.worldgen.road.RoadChunkPlan;
import net.shiroha233.roadweaver.worldgen.road.RoadWorldgenPlanCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.slf4j.Logger;

/**
 * Makes sure the chunk's road plan reaches the beardifier, whatever other mods do to it.
 *
 * <p>RoadWeaver attaches each chunk's road plan to the {@link Beardifier} at the end of
 * {@code Beardifier.forStructuresInChunk}. Integrated API hooks the same point, builds a
 * new {@code Beardifier} (copying only vanilla's structure pieces and junctions) and
 * cancels the hook chain. So with it installed, RoadWeaver's hook either never runs or
 * its plan goes onto the object that is thrown away. Then no road shapes the terrain:
 * no cut, no fill, and nothing for FILL or WIDE_FILL to work on.
 *
 * <p>This runs at the one call site, in {@code createNoiseChunk}, after every hook inside
 * {@code forStructuresInChunk} has finished. If the beardifier that comes out has no road
 * plan, it fetches one the same way RoadWeaver does (overworld only, from
 * {@link RoadWorldgenPlanCache}) and attaches it. When nothing interferes, RoadWeaver's
 * plan is already there and this does nothing. Off when {@code integratedApiCompat} is off.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorMixin {
    @Unique
    private static final Logger rwslopes$LOGGER = LogUtils.getLogger();
    @Unique
    private static boolean rwslopes$warned;

    @ModifyExpressionValue(
            method = "createNoiseChunk",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/Beardifier;forStructuresInChunk(Lnet/minecraft/world/level/StructureManager;Lnet/minecraft/world/level/ChunkPos;)Lnet/minecraft/world/level/levelgen/Beardifier;"))
    private Beardifier rwslopes$restoreRoadPlan(Beardifier beardifier, @Local(argsOnly = true) ChunkAccess chunk,
                                               @Local(argsOnly = true) StructureManager structureManager) {
        if (!SlopeConfig.current().integratedApiCompat()) {
            return beardifier;
        }
        try {
            RoadBeardifierAccess access = (RoadBeardifierAccess) beardifier;
            if (access.roadweaver$getRoadChunkPlan() != null) {
                return beardifier;
            }
            ModConfig config = ConfigService.get();
            if (config == null) {
                return beardifier;
            }
            ServerLevel level = rwslopes$serverLevel(((StructureManagerAccessor) structureManager).rwslopes$getLevel());
            if (level == null || !Level.OVERWORLD.equals(level.dimension())) {
                return beardifier;
            }
            ChunkPos pos = chunk.getPos();
            RoadChunkPlan plan = RoadWorldgenPlanCache.get(level, pos, config);
            if (plan != null) {
                access.roadweaver$setRoadChunkPlan(plan);
            }
        } catch (Exception e) {
            if (!rwslopes$warned) {
                rwslopes$warned = true;
                rwslopes$LOGGER.warn("Could not restore RoadWeaver's road plan on the beardifier", e);
            }
        }
        return beardifier;
    }

    @Unique
    private static ServerLevel rwslopes$serverLevel(LevelAccessor level) {
        if (level instanceof ServerLevel server) {
            return server;
        }
        if (level instanceof WorldGenRegion region) {
            return region.getLevel();
        }
        return null;
    }
}
