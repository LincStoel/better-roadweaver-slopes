package com.worldtraveler.rwslopes.plan;

/**
 * Added to RoadWeaver's {@code RoadDensityStamp} by {@code RoadDensityStampMixin}: what
 * the fill modes need per column, set once while the chunk's plan is compiled.
 */
public interface FillStamp {
    /**
     * WIDE_FILL embankment.
     *
     * @param topY  per column ({@code x | z << 4}), fill every Y below this;
     *              {@link Integer#MIN_VALUE} where there is no embankment
     * @param roadY per column, the target Y of the road the embankment comes from,
     *              which {@code fillMaxDepth} is measured from
     */
    void rwslopes$setWideFill(int[] topY, int[] roadY);

    /** True if any column of this chunk would be filled by the active fill mode. */
    boolean rwslopes$hasFill(boolean wide);

    /**
     * The natural ground per column: the Y just above the highest solid block, with no
     * road shaping. Fill stops here, so caves under the ground are left alone. {@code wet}
     * marks the columns with fluid on that ground.
     */
    void rwslopes$setSurface(int[] surfaceY, boolean[] wet);
}
