package com.worldtraveler.rwslopes.mixin;

import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.StructureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The level a {@link StructureManager} belongs to, for {@code NoiseBasedChunkGeneratorMixin}. */
@Mixin(StructureManager.class)
public interface StructureManagerAccessor {
    @Accessor("level")
    LevelAccessor rwslopes$getLevel();
}
