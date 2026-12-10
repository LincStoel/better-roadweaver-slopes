# RoadWeaver Slope Addon — Spec

**Written:** 2026-12-09 · **Deliverable:** a small standalone NeoForge 1.21.1 mod that adds to RoadWeaver · **Status:** redesigned 2026-12-09 (see section 3); in testing

RoadWeaver roads crossing slopes leave gaps of air under the road on the downhill side. They also
cut into the hill on the uphill side (example: `screenshots/2026-12-09_09.04.59.png`, a badlands
ledge near 33, 125, 80). This mod fills the ground under such roads (FILL), and can turn off bridges. One config setting,
`mode`, picks the slope behaviour (NONE, FILL or WIDE_FILL; CANCEL and ADHERE were dropped on 2026-12-09).

This document describes behaviour only. The implementing session owns the mixin design. It must
also re-verify every bytecode fact below before relying on it.

---

## 1. Target

| | |
|---|---|
| Minecraft / loader | 1.21.1, NeoForge |
| RoadWeaver | `roadweaver-neoforge-2.3.1-1.21.1.jar` (package `net.shiroha233.roadweaver`) |
| Dependency | Hard dependency on RoadWeaver. Pin to 2.3.x in `neoforge.mods.toml`, because mixins into its internals will break on refactors. |
| Side | Server / worldgen only. No client code is needed. |

## 2. What's already known (javap on the 2.3.1 jar, 2026-12-09)

1. **Road blocks are one block thick, with nothing underneath.**
   `features.path.pathlogic.surface.RoadBlockPlacer.placeRoadBlock(WorldGenLevel, BlockState, BlockPos, List<BlockState>, RandomSource, ModConfig)`
   sets a random material at `pos.below()`, clears the column above (`AboveColumnClearer`), and turns
   grass at `pos.below(2)` into dirt. It never fills downward. The same method exists under
   `features.path.decoration.system.RoadBlockPlacer`, and `SurfacePlacementUtil.placeOnSurface`
   delegates to it. Find out which one the live paver path uses, or hook both.
2. **Road height comes from the centre line, not from each column.**
   `features.path.pathlogic.core.SegmentPaver.paveSegment(...)` gets each column's Y from
   `RoadHeightInterpolator.batchInterpolate(...)`. That projects the column onto the centre line and
   interpolates the centre-line height profile. On a slope that runs across the road, the outer
   columns therefore sit at the centre's height. This is where the gaps come from.
3. **The height profile is smoothed and slope-clamped at plan time.**
   `features.path.pathlogic.core.Road.computeTargetY(ServerLevel, List<RoadSegmentPlacement>, List<RoadSpan>, TerrainSamplingCache, RoadGenerationConfig)`
   reads `slopeLimitEnabled` and `maxSlopeStepPerTwoSegments`, clamped to 0..8. The clamping appears
   to be a forward/backward pass that limits the rise per two segments. It rewrites the target Y
   rather than rejecting the road. `HeightProfileService.build(...)` reads the same two values at
   placement time.
4. **Placement runs per chunk from a cached plan.** `PathFeature.place` gets a `RoadChunkPlan` from
   `worldgen.road.RoadWorldgenPlanCache` and paves only the slice that falls in the current chunk.
   Any per-road decision, such as cancelling a road, has to be made in the plan. If it is made at
   placement time, roads come out half-built across chunk borders.
5. **Bridges have their own placement path.** It runs through `BridgeSegmentPlanner` /
   `BridgeSegmentPlannerNew` and is decided by `BridgeRangeCalculator`. Every mode must
   leave bridge spans alone.
6. **Current pack config** (`config/roadweaver/roadweaver.json`): `slopeLimitEnabled: true`,
   `maxSlopeStepPerTwoSegments: 3`, `roadWidth: 3`, `averagingRadius: 2`, `elevationWeight: 150`,
   `stabilityWeight: 35`. The last three were tuned on 2026-12-09 to reduce slope roads. The
   original file is backed up in `dev/roadweaver-backups/`.

**Not yet confirmed. Resolve these before implementing:**

- How many blocks one "segment" covers. `aStarStep: 8` is a candidate. This decides what the limit
  means in blocks.
- Whether `computeTargetY` is the only place the limit applies, or whether the pathfinder cost also
  uses it.
- What `Road.generateRoad` (or its caller) does with an empty or null result. This is needed for
  Option A.

## 3. The modes (redesigned 2026-12-09)

**Key finding that drove the redesign:** RoadWeaver shapes terrain itself, during noise generation.
`mixin.neoforge.BeardifierMixin` adds `worldgen.road.RoadDensityStamp.density(x, y, z)` to the
beardifier for every chunk a road crosses. Below the road's target Y it adds solid ground that tapers
from 0.5 to 0 over 7 blocks (`fillDepth[d] = 0.5 * (1 - (d + 0.5) / 7)^2.2`, scaled by a sideways
falloff that reaches 2 blocks past the road edge). Above it, it carves. On a cliff this leaves a
7-block shelf hanging over air, which happens in NONE too. Paving-time fixes cannot reach under that
shelf, so FILL works through the stamp, not the paver.

| Mode | Behaviour |
|---|---|
| `NONE` | RoadWeaver's own generation, unchanged. |
| `FILL` | The ground RoadWeaver builds under a road goes all the way down to the terrain below. |
| `WIDE_FILL` | Like FILL, but as an embankment: each block down is one block wider on each side (a trapezoid with 45° sides), like Create's mechanical roller in Wide Fill mode. |

### FILL — `RoadDensityStampMixin`

At the head of `RoadDensityStamp.density`: for a stamped column (`fillTargetY != MIN_VALUE`, sideways
weight > 0), return `weight * 1.5` for every Y from the road down to `fillMaxDepth` blocks below it.
The fill stops at the natural ground (see "Stopping at the ground" below), so it fills only the air
between the road and the ground. The fill is terrain, so it gets the biome's surface blocks. Columns RoadWeaver does not stamp (bridges) are untouched. The old
`fillMaterial` option (road block / natural / block ID) was dropped: a density fill can only be
terrain.

### WIDE_FILL — `RoadChunkPlanCompilerMixin`, `RoadWorldgenPlanCacheMixin`, `RoadDensityStampMixin`

Added 2026-12-09. Modelled on Create's mechanical roller (Wide Fill): directly under the road the
fill is as wide as the road, and every layer further down is one block wider on each side.

- **Shape.** For each column, `top = max over nearby segments of (roadY − k)`, where `k` is the
  rounded distance in blocks past that segment's edge (`halfWidth = max(1, (width + 1) / 2)`, as
  RoadWeaver computes it). Every Y below `top`, and no more than `fillMaxDepth` below that road, is
  filled at full strength (1.5). So `fillMaxDepth` also caps how far the embankment spreads.
- **Road line.** The same one RoadWeaver stamps: consecutive renderable segment centre points,
  heights from `RoadData.targetY` (via its `targetAt`), bridge segments left out unless RoadWeaver
  stamps them too (its bridges off). The helpers are called through `RoadChunkPlanCompilerAccessor`.
- **Where it is computed.** At the end of `RoadChunkPlanCompiler.compile`, once per chunk, into
  two `int[256]` arrays on the chunk's `RoadDensityStamp` (`WideFillStamp`). `isEmpty()` reports false
  when a stamp has an embankment, so chunks next to a road (which RoadWeaver leaves empty) get it too.
- **Reach.** `RoadWorldgenPlanCache.compile` fetches roads within 32 blocks of the chunk. In
  WIDE_FILL that margin becomes `max(32, fillMaxDepth + 16)`.
- **Other roads.** No fill above another road's carve target where that road carves, so an embankment
  never buries a road below it.
- Replaces FILL's straight fill: in WIDE_FILL the FILL branch of `density` is not used.

### Stopping at the ground (FILL and WIDE_FILL) — `RoadWorldgenPlanCacheMixin`

Added 2026-12-09, so that caves under the ground are not filled. `RoadWorldgenPlanCache.compile`'s
call to `RoadChunkPlanCompiler.compile` is wrapped. If the compiled stamp has anything to fill, the
chunk's natural ground is sampled with RoadWeaver's `AccurateHeightSampler.create(level).sampleChunks`.
That sampler runs the terrain noise with a zero beardifier, so the road's shaping is not included.
It is shared per level, cached in memory and on disk, and has usually sampled the chunk already
while planning. The `OCEAN_FLOOR_WG` height is used, so water is ignored and roads over water are
still filled up from the bed.

In `density`, for Y below that height the addon adds no fill and RoadWeaver's own density is used
unchanged. Its 7-block taper under the road stays on, so caves right under a road can still be
partly filled by RoadWeaver itself, but never by this addon. If sampling fails, it is logged once and that chunk fills down to `fillMaxDepth` as before.

### CANCEL — removed 2026-12-09

Leaving steep stretches out of a road (the old CANCEL mode, "Skip Steep Stretches") was dropped
to focus on FILL. In testing it let a road down a ravine near spawn through (seed
60469329748891517, near -136, 50). A trace of the road passing just south of there showed the ground falling
steadily about one block per block, a rise of 2 per two points, under the limit of 3. The scan
compared the natural surface along the centre line only, so steady slopes up to 1.5 blocks per
block were never cut. The stretch itself was not traced before the mode was dropped.

### ADHERE — removed 2026-12-09

Planning roads at the natural ground height (the old ADHERE mode) was dropped as an option.
The old paving-time version is in `dev/backups/src-before-redesign-2026-12-09/`.

### Disable bridges — `RoadMixin` (independent of `mode`)

Added 2026-12-09. Bridges, their ramps and piers, buoys (`useBuoysInstead`, `useBuoysWhenSkipped`)
and skipped-bridge bank signs all come from the `BRIDGE` spans that `PathSpanExtractor.extractSpans`
returns in `generateRoad`: `BridgeRangeCalculator` and `RoadChunkPlanCompiler` find bridges only
through those spans. With `disableBridges`, that call is wrapped to drop the `BRIDGE` spans before
`computeTargetY` (so no ramps either), and the segments they covered are cut. A span runs from the
last point on the near shore to the first on the far shore, so the road stops at the water and
resumes on land. A road that is all bridge is not built (`generateRoad` returns null). Tunnels are unaffected. Every `BRIDGE` span is cut, including
ones too short for RoadWeaver to bridge (`bridgeMinLength`), which it would otherwise pave over.

A cut segment stays in the road with its centre point (so every index still lines up) but with no
block positions. RoadWeaver already skips such segments: `SegmentPaver.paveSegment` returns early,
and `RoadChunkPlanCompiler` only stamps between two consecutive segments that both have positions.
On top of that, `RoadShardStorage.addRoad` is wrapped to store the road with cut segments emptied,
the roadside structure and village precomputers run once per kept stretch, and
`DecorationPlanner.addDecoration` is skipped for cut segments (lamps, signs). RoadWeaver's map
still draws the whole road.

## 4. Config

`config/better_roadweaver_slopes-common.toml`, also editable from the "Path Fill Type" tab of
RoadWeaver's config screen. Read at world load. Changes affect only newly planned roads.

| Key | Type | Default |
|---|---|---|
| `mode` | `NONE` / `FILL` / `WIDE_FILL` | `NONE` |
| `disableBridges` | boolean | false |
| `fill.fillMaxDepth` | int, 1..256 | 64 |

## 5. Testing

Testing needs fresh terrain. RoadWeaver caches its plans, and roads already placed are never
rewritten.

1. Create a new world with each mode.
2. **Badlands slope scene:** Go to badlands or windswept-hills terrain and find roads on slopes that
   run across them. The screenshot scene is the reference. Check:
   - In NONE mode: RoadWeaver's 7-block shelf under the road (the reference).
   - In FILL mode: the ground under the road reaches the terrain below. No overhang.
   - In both fill modes: caves under the ground are not filled beyond RoadWeaver's own few blocks
     under the road.
   - In WIDE_FILL mode: a 45° embankment under the road, widening by one block per layer down,
     reaching the terrain below. It continues into the next chunk without seams.
3. **Bridges:** Bridges and their piers are unchanged in every mode unless `disableBridges` is on.
4. **Chunk borders:** Fly along a road that crosses chunk borders while new chunks generate. There
   must be no height seams, and no seams where a removed bridge starts or ends.
5. **Logs:** Check `logs/latest.log` for mixin apply failures. A failed mixin must make the game
   crash or log loudly. It must not silently do nothing.
6. **Performance:** Chunk generation time in each mode is not noticeably worse than in `NONE`. RoadWeaver's `performance` block can help with profiling.

## 6. Out of scope

- Changing RoadWeaver's pathfinder weights. Those are tuned directly in its config.
- Retrofitting roads that already exist.
- Overworld-only versus Aether behaviour. RoadWeaver only runs where it already runs.
