package com.worldtraveler.rwslopes;

import com.mojang.logging.LogUtils;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;

/**
 * The addon's COMMON config ({@code config/better_roadweaver_slopes-common.toml}).
 *
 * <p>Worldgen threads never read the spec directly. They read {@link #current()}, an
 * immutable snapshot taken at world load (server about to start), so one world's
 * roads are all planned and generated with the same settings even if the file changes
 * mid-session.
 */
public final class SlopeConfig {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.EnumValue<Mode> MODE;
    private static final ModConfigSpec.IntValue FILL_MAX_DEPTH;
    private static final ModConfigSpec.BooleanValue DISABLE_BRIDGES;
    private static final ModConfigSpec.BooleanValue CLIFF_OVER_WATER;
    private static final ModConfigSpec.IntValue WIDE_FILL_MAX_SPREAD;
    private static final ModConfigSpec.BooleanValue CLIFF_OVER_DROPS;
    private static final ModConfigSpec.BooleanValue CLIFF_GRADIENT;
    private static final ModConfigSpec.BooleanValue INTEGRATED_API_COMPAT;

    /** Which one behaviour is active. Exactly one, so settings cannot contradict each other. */
    public enum Mode { NONE, FILL, WIDE_FILL }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MODE = b
                .comment("How roads meet slopes. Changes only affect roads planned after the next world load:",
                         "RoadWeaver caches its plans, and roads already placed are never rewritten.",
                         "  NONE:   RoadWeaver's own generation, unchanged. RoadWeaver already shapes",
                         "          the terrain a few blocks under and above each road.",
                         "  FILL:   extend the terrain RoadWeaver builds under a road all the way down to the ground",
                         "          (and no further: this addon leaves caves under the ground alone).",
                         "  WIDE_FILL: like FILL, but each layer down is one block wider on each side, so the road",
                         "          sits on a sloped embankment (a trapezoid) instead of a straight-sided wall,",
                         "          like Create's mechanical roller in Wide Fill mode (default).")
                .defineEnum("mode", Mode.WIDE_FILL);
        DISABLE_BRIDGES = b
                .comment("Build no bridges at all, whatever the mode. Where RoadWeaver would bridge water",
                         "(or mark it with buoys), the road stops at the shore and picks back up on the",
                         "far side: no deck, piers, buoys or road over the water.")
                .define("disableBridges", false);
        INTEGRATED_API_COMPAT = b
                .comment("Integrated API compatibility. Integrated API replaces the terrain shaping hook RoadWeaver",
                         "uses, so with it installed roads get no cut or fill at all (and nothing for FILL or",
                         "WIDE_FILL to work on). On: put RoadWeaver's road shaping back. Does nothing without",
                         "Integrated API. Turn off only to rule this addon out when looking into a problem.")
                .define("integratedApiCompat", true);
        b.push("fill");
        FILL_MAX_DEPTH = b
                .comment("Deepest the fill under a road may go, in blocks. The natural ground stops it",
                         "sooner, so this addon does not fill caves under the ground. In WIDE_FILL the slope",
                         "is one block out per block down, so it cannot spread further than this either.")
                .defineInRange("fillMaxDepth", 32, 1, 256);
        CLIFF_OVER_WATER = b
                .comment("WIDE_FILL only. Where the embankment's slope would spread out over water (or lava),",
                         "leave it out, so the embankment ends in a straight cliff at the shore instead of a",
                         "sloped shelf hanging over the water. The ground directly under the road is still filled.")
                .define("cliffOverWater", true);
        WIDE_FILL_MAX_SPREAD = b
                .comment("WIDE_FILL only. How far the embankment's slope may spread past the road's edge,",
                         "in blocks. Where it would spread further, it stops and the embankment's edge",
                         "goes straight down to the ground instead (still no deeper than fillMaxDepth).",
                         "0 gives straight walls like FILL.")
                .defineInRange("wideFillMaxSpread", 16, 0, 256);
        CLIFF_OVER_DROPS = b
                .comment("WIDE_FILL only. Keep the embankment's slope only where it reaches the ground: where",
                         "the ground falls away too fast for the slope to meet it within fillMaxDepth (a road",
                         "along a mountainside, over a ravine), that side of the road drops straight down at",
                         "its edge instead. Off: the slope is built everywhere, and where it hangs over a drop",
                         "its underside is rounded off instead of cut flat at fillMaxDepth.")
                .define("cliffOverDrops", true);
        CLIFF_GRADIENT = b
                .comment("WIDE_FILL only. Where cliffOverWater or cliffOverDrops would cut the slope off in a",
                         "straight cliff, steepen it instead: follow the ground out to the furthest dry ground",
                         "(cliffOverWater) within fillMaxDepth of the road (cliffOverDrops), up to",
                         "wideFillMaxSpread, and slope straight down to it. A smooth, steeper ramp instead of a",
                         "hard cutoff. Where there is no such ground at all, the cliff stays.")
                .define("cliffGradient", true);
        b.pop();
        SPEC = b.build();
    }

    /** Immutable settings for one world. */
    public record Snapshot(
            Mode mode,
            int fillMaxDepth,
            boolean disableBridges,
            boolean cliffOverWater,
            int wideFillMaxSpread,
            boolean cliffOverDrops,
            boolean cliffGradient,
            boolean integratedApiCompat) {

        static final Snapshot ALL_OFF = new Snapshot(Mode.NONE, 64, false, false, 32, true, false, true);

        public boolean fillBelow() {
            return mode == Mode.FILL || mode == Mode.WIDE_FILL;
        }

        /** The fill spreads one block sideways per block down (a 45-degree embankment). */
        public boolean wideFill() {
            return mode == Mode.WIDE_FILL;
        }

        /** Steepen the slope over water instead of cutting it (needs the ground while planning). */
        public boolean gradientOverWater() {
            return cliffGradient && cliffOverWater;
        }
    }

    /** The raw values as the config file holds them, for the in-game editor. */
    public record Stored(
            Mode mode,
            int fillMaxDepth,
            boolean disableBridges,
            boolean cliffOverWater,
            int wideFillMaxSpread,
            boolean cliffOverDrops,
            boolean cliffGradient,
            boolean integratedApiCompat) {

        public static final Stored DEFAULTS = new Stored(Mode.WIDE_FILL, 32, false, true, 16, true, true, true);
    }

    /** The file's current values, or the defaults if it is not loaded yet. */
    public static Stored stored() {
        if (!SPEC.isLoaded()) {
            return Stored.DEFAULTS;
        }
        return new Stored(
                MODE.get(),
                FILL_MAX_DEPTH.get(),
                DISABLE_BRIDGES.get(),
                CLIFF_OVER_WATER.get(),
                WIDE_FILL_MAX_SPREAD.get(),
                CLIFF_OVER_DROPS.get(),
                CLIFF_GRADIENT.get(),
                INTEGRATED_API_COMPAT.get());
    }

    /**
     * Writes new values to the config file. They take effect at the next world load
     * (see {@link #snapshot()}), so a world created right after this uses them.
     */
    public static void store(Stored s) {
        if (!SPEC.isLoaded()) {
            LOGGER.warn("[{}] config not loaded; cannot save settings from the config screen", RoadweaverSlopes.MOD_ID);
            return;
        }
        MODE.set(s.mode());
        FILL_MAX_DEPTH.set(s.fillMaxDepth());
        DISABLE_BRIDGES.set(s.disableBridges());
        CLIFF_OVER_WATER.set(s.cliffOverWater());
        WIDE_FILL_MAX_SPREAD.set(s.wideFillMaxSpread());
        CLIFF_OVER_DROPS.set(s.cliffOverDrops());
        CLIFF_GRADIENT.set(s.cliffGradient());
        INTEGRATED_API_COMPAT.set(s.integratedApiCompat());
        SPEC.save();
        LOGGER.info("[{}] settings saved from the config screen: {}", RoadweaverSlopes.MOD_ID, s);
    }

    private static volatile Snapshot current = Snapshot.ALL_OFF;

    private SlopeConfig() {
    }

    public static Snapshot current() {
        return current;
    }

    /** Called at world load. */
    static void snapshot() {
        if (!SPEC.isLoaded()) {
            LOGGER.warn("[{}] config not loaded at world load; every option stays off", RoadweaverSlopes.MOD_ID);
            current = Snapshot.ALL_OFF;
            return;
        }
        Snapshot s = new Snapshot(
                MODE.get(),
                FILL_MAX_DEPTH.get(),
                DISABLE_BRIDGES.get(),
                CLIFF_OVER_WATER.get(),
                WIDE_FILL_MAX_SPREAD.get(),
                CLIFF_OVER_DROPS.get(),
                CLIFF_GRADIENT.get(),
                INTEGRATED_API_COMPAT.get());
        current = s;
        LOGGER.info("[{}] settings for this world: {}", RoadweaverSlopes.MOD_ID, s);
    }
}
