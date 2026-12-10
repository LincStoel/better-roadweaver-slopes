# Better RoadWeaver Slopes

A small server side NeoForge 1.21.1 addon for RoadWeaver that fixes roads on slopes.
On a slope, RoadWeaver leaves a thin shelf of road hanging over the air. This mod builds the ground up under it. In vanilla worldgen this is not typically an issue, but in modpacks with more varied elevation in the terrain, floating roads appear more frequently and this makes for a more jarring exploration experience.

## Features

- **Wide Fill** (default): fills the ground as a sloped embankment that gets one block wider on each side per block down, like Create's mechanical roller. By default the slope is not spread out over water: the embankment ends in a straight cliff at the shore (**Cliff Over Water**). **Max Slope Spread** limits how far the slope reaches sideways, separately from how deep the fill goes. Past that, the embankment drops straight down. By default, where the slope could not reach the ground at all (a road along a mountainside, over a ravine), that side of the road drops straight down at its edge instead of leaving a slab hanging over the drop (**Cliff Over Drops**). With it off, the slope is built anyway and its underside is rounded off where it hangs. **Cliff Gradient** (on by default) replaces those cliffs with a steeper slope that runs down to the furthest dry ground it can reach within the spread, for a smooth ramp instead of a hard cutoff.
- **Fill Below**: fills the ground straight down from the road to the terrain below.
- Both fill modes stop at the natural ground, so they don't fill caves.
- **Disable Bridges** (off by default): optionally build no bridges. Roads stop at the shore and continue on the far side.
- **Integrated API Compatibility** (on by default): with Integrated API installed, RoadWeaver roads lose their terrain shaping. This puts it back.

## Requirements

- Minecraft 1.21.1, NeoForge
- RoadWeaver 2.3.x

## Configuration

Edit `config/better_roadweaver_slopes-common.toml`, or use the new "Path Fill Type" tab in RoadWeaver's config screen.
Changes only affect roads generated in new chunks after the next world load.

## License

[GPL-3.0-or-later](LICENSE): GNU General Public License, version 3 or (at your option) any later version.
