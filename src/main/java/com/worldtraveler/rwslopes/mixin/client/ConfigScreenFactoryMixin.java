package com.worldtraveler.rwslopes.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.logging.LogUtils;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.worldtraveler.rwslopes.client.PathFillTab;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.shiroha233.roadweaver.client.neoforge.ConfigScreenFactoryImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * RoadWeaver's config screen (opened from its button on the Create World screen, and from
 * the mod list) is a Cloth Config screen whose categories are added one after another and
 * then built. Adding ours just before {@code build()} puts the tab at the far right.
 */
@Mixin(value = ConfigScreenFactoryImpl.class, remap = false)
public abstract class ConfigScreenFactoryMixin {
    @WrapOperation(
            method = "createConfigScreen",
            at = @At(value = "INVOKE",
                     target = "Lme/shedaniel/clothconfig2/api/ConfigBuilder;build()Lnet/minecraft/client/gui/screens/Screen;"))
    private static Screen better_roadweaver_slopes$addPathFillTab(ConfigBuilder builder, Operation<Screen> original) {
        try {
            PathFillTab.addTo(builder);
        } catch (RuntimeException | LinkageError e) {
            // Never let the addon's tab stop RoadWeaver's own settings from opening.
            LogUtils.getLogger().error("[better_roadweaver_slopes] could not add the Path Fill Type tab", e);
        }
        return original.call(builder);
    }
}
