# Couriers

A NeoForge mod that adds docks and delivery drones. You put a drone in a dock, tell it what to bring where, and it flies the items over by itself.

![The route map with drones on their way](docs/route-map.png)

## Features

- Docks with 18 storage slots, one drone and three upgrade slots.
- Up to 8 routes per dock, each with a filter of 9 items, a batch size and a priority.
- Drones you can see. They take off, fly around hills and buildings, wait in line above a busy dock and drop the cargo off.
- A live route map with every dock and drone you have access to in your dimension. Hover a drone to see what it carries.
- Speed, cargo and range upgrades, which also show on the drone.
- Solar panels to charge the docks. Any other mod's Forge Energy works too.
- Docks belong to the player who placed them. You can add members, and hoppers can't pull anything out unless the owner allows it.
- Deliveries keep going when the chunks between two docks aren't loaded.

![A dock with a drone on it](docs/dock.png)

## Requirements

- Minecraft 26.3
- NeoForge 26.3.0.119 or newer
- Kotlin for Forge 6.6.0 or newer

The mod has to be on the server and on every client.

## Install

Put `couriers-1.0.0.jar` and Kotlin for Forge in the `mods` folder.

## Getting started

1. Place two docks under open sky, up to 280 blocks apart, and give them names at the top of their screen.
2. Put a solar panel next to the first dock and a Courier Drone in its drone slot. A new drone is empty, so it charges first, which takes about a minute.
3. Open the Routes tab, press New route and pick the other dock.
4. Put items in the storage. The drone leaves as soon as a full batch is there and the other dock has room for it.

![The routes of a dock](docs/routes.png)

## Items

| Item | What it does |
| --- | --- |
| Drone Dock | Stores items, charges the drone and starts deliveries |
| Courier Drone | Carries 2 stacks at 8 blocks per second |
| Solar Panel | 20 FE per tick in full daylight, half of that in rain, nothing at night |
| Route Map | Opens the map from anywhere |
| Rotor | Part of the drone and the speed upgrade |
| Speed Upgrade | 50% faster, uses 25% more energy |
| Cargo Upgrade | 2 more stacks |
| Range Upgrade | One more battery, so 300 blocks more reach |

A dock takes three upgrades in any mix. All recipes are in the recipe book.

## Access

There are no commands or permissions. The player who places a dock owns it and can add up to 32 members in the Access tab, they have to be online for that. Members can open the dock and change its routes. Operators can open every dock.

Hoppers can always put items in. Taking items out has to be turned on by the owner.

## Config

`config/couriers-synced.toml`, the server's values count for everyone.

| Key | Default | |
| --- | --- | --- |
| `droneSpeed` | 0.4 | Blocks per tick without upgrades |
| `energyPerBlock` | 40 | FE a drone uses per block |
| `solarOutput` | 20 | FE per tick of a solar panel in full daylight |
| `maxDocksPerPlayer` | 32 | Per dimension |
| `strangersCanShootDrones` | false | If players without access can shoot drones down |

## Good to know

- Drones stay in their own dimension and need open sky above both docks, so they don't work under the Nether roof.
- A drone always needs enough battery for the way there and back, climbing included. That makes almost 300 blocks without upgrades and almost 1,200 with three range upgrades. A lower `energyPerBlock` allows more, up to 2,000.
- The map only draws terrain your client has loaded.
- A drone that runs out of energy still makes it, just slowly.
- If the server crashes hard, the contents of a dock and of a chest next to it can be from slightly different moments.

## Building

Needs Java 25, which Gradle downloads if it is missing.

```
./gradlew build               # jar in build/libs, runs the unit tests
./gradlew runGameTestServer   # tests in a real server world
./gradlew runClient
```

## License

MIT
