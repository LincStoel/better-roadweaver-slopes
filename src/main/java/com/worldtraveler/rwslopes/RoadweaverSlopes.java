package com.worldtraveler.rwslopes;

import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import org.slf4j.Logger;

@Mod(RoadweaverSlopes.MOD_ID)
public final class RoadweaverSlopes {
    public static final String MOD_ID = "better_roadweaver_slopes";
    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Every RoadWeaver class this mod mixes into. Mixins only apply when a class is
     * loaded, and these load lazily, deep inside worldgen. Loading them at setup makes
     * a mixin that no longer fits (say, after a RoadWeaver update) crash the game at
     * startup instead of failing halfway through generating a world.
     */
    private static final String[] MIXIN_TARGETS = {
            "net.shiroha233.roadweaver.features.path.PathFeature",
            "net.shiroha233.roadweaver.features.path.pathlogic.core.Road",
            "net.shiroha233.roadweaver.worldgen.road.RoadDensityStamp",
            "net.shiroha233.roadweaver.worldgen.road.RoadChunkPlanCompiler",
            "net.shiroha233.roadweaver.worldgen.road.RoadWorldgenPlanCache",
    };

    /** Client-only targets: the config screen the "Path Fill Type" tab is added to. */
    private static final String[] CLIENT_MIXIN_TARGETS = {
            "net.shiroha233.roadweaver.client.neoforge.ConfigScreenFactoryImpl",
    };

    public RoadweaverSlopes(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SlopeConfig.SPEC);
        modBus.addListener(RoadweaverSlopes::onCommonSetup);
        NeoForge.EVENT_BUS.addListener(RoadweaverSlopes::onServerAboutToStart);
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        int count = preload(MIXIN_TARGETS);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            count += preload(CLIENT_MIXIN_TARGETS);
        }
        LOGGER.info("[{}] mixins applied to {} RoadWeaver classes", MOD_ID, count);
    }

    private static int preload(String[] targets) {
        ClassLoader loader = RoadweaverSlopes.class.getClassLoader();
        for (String target : targets) {
            try {
                Class.forName(target, false, loader);
            } catch (ClassNotFoundException e) {
                throw new IllegalStateException("[" + MOD_ID + "] RoadWeaver class " + target
                        + " is missing; this addon only supports RoadWeaver 2.3.x", e);
            }
        }
        return targets.length;
    }

    private static void onServerAboutToStart(ServerAboutToStartEvent event) {
        SlopeConfig.snapshot();
    }
}
