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

    /** Which one behaviour is active. Exactly one, so settings cannot contradict each other. */
    public enum Mode { NONE, FILL, WIDE_FILL }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        MODE = b
                .comment("How roads meet slopes. Changes only affect roads planned after the next world load:",
                         "RoadWeaver caches its plans, and roads already placed are never rewritten.",
                         "  NONE:   RoadWeaver's own generation, unchanged (default). RoadWeaver already shapes",
                         "          the terrain a few blocks under and above each road.",
                         "  FILL:   extend the terrain RoadWeaver builds under a road all the way down to the ground",
                         "          (and no further: this addon leaves caves under the ground alone).",
                         "  WIDE_FILL: like FILL, but each layer down is one block wider on each side, so the road",
                         "          sits on a sloped embankment (a trapezoid) instead of a straight-sided wall,",
                         "          like Create's mechanical roller in Wide Fill mode.")
                .defineEnum("mode", Mode.NONE);
        DISABLE_BRIDGES = b
                .comment("Build no bridges at all, whatever the mode. Where RoadWeaver would bridge water",
                         "(or mark it with buoys), the road stops at the shore and picks back up on the",
                         "far side: no deck, piers, buoys or road over the water.")
                .define("disableBridges", false);
        b.push("fill");
        FILL_MAX_DEPTH = b
                .comment("Deepest the fill under a road may go, in blocks. The natural ground stops it",
                         "sooner, so this addon does not fill caves under the ground. In WIDE_FILL the embankment",
                         "also spreads at most this far past the road's edge.")
                .defineInRange("fillMaxDepth", 64, 1, 256);
        b.pop();
        SPEC = b.build();
    }

    /** Immutable settings for one world. */
    public record Snapshot(
            Mode mode,
            int fillMaxDepth,
            boolean disableBridges) {

        static final Snapshot ALL_OFF = new Snapshot(Mode.NONE, 64, false);

        public boolean fillBelow() {
            return mode == Mode.FILL || mode == Mode.WIDE_FILL;
        }

        /** The fill spreads one block sideways per block down (a 45-degree embankment). */
        public boolean wideFill() {
            return mode == Mode.WIDE_FILL;
        }
    }

    /** The raw values as the config file holds them, for the in-game editor. */
    public record Stored(
            Mode mode,
            int fillMaxDepth,
            boolean disableBridges) {

        public static final Stored DEFAULTS = new Stored(Mode.NONE, 64, false);
    }

    /** The file's current values, or the defaults if it is not loaded yet. */
    public static Stored stored() {
        if (!SPEC.isLoaded()) {
            return Stored.DEFAULTS;
        }
        return new Stored(
                MODE.get(),
                FILL_MAX_DEPTH.get(),
                DISABLE_BRIDGES.get());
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
                DISABLE_BRIDGES.get());
        current = s;
        LOGGER.info("[{}] settings for this world: {}", RoadweaverSlopes.MOD_ID, s);
    }
}
