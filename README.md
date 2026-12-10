# Better RoadWeaver Slopes

A small NeoForge 1.21.1 addon for RoadWeaver that fixes roads on slopes.
On a slope, RoadWeaver leaves a thin shelf of road hanging over the air. This mod builds the ground up under it.

## Features

- **Fill Below**: fills the ground straight down from the road to the terrain below.
- **Wide Fill**: fills the ground as a sloped embankment that gets one block wider on each side per block down, like Create's mechanical roller.
- Both fill modes stop at the natural ground, so they don't fill caves.
- **Disable Bridges**: optionally build no bridges. Roads stop at the shore and continue on the far side.

All options are off by default.

## Requirements

- Minecraft 1.21.1, NeoForge
- RoadWeaver 2.3.x

## Configuration

Edit `config/better_roadweaver_slopes-common.toml`, or use the "Path Fill Type" tab in RoadWeaver's config screen.
Changes only affect roads generated in new chunks after the next world load.

## License

[GPL-3.0-or-later](LICENSE): GNU General Public License, version 3 or (at your option) any later version.
