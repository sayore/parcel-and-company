# Parcel & Company

Parcel & Company is a Minecraft logistics mod for **Minecraft 1.21.1**, **NeoForge 21.1.x** and **Java 21**. Build a neighborhood parcel station, process orders by hand, or run deliveries between post offices.

![Wooden post counter and pixel-art ordering terminal](docs/screenshots/ordering-terminal.png)

## What you can do

- Open a parcel shelter, request customer parcels and manage orders from the station tabs.
- Weigh, label, repair and stamp parcels, then dispatch them from a station or load them onto a parcel cart.
- Place parcels on the ground, sort them on zone-filtered pallets and see their shipping labels, tape and handling marks in the world.
- Buy and sell goods through Parazon. Use the station, desktop terminal or handheld phone to browse the catalog.
- Learn the workflow from the in-game **Parcel Handbook** in English or German. Craft it with one book and one sheet of paper, or pick it up from the creative tab.

## City post

- At a packing desk, choose **Pack for mail**. Weigh the package, repair any damage with packing tape at the repair bench, then apply a shipping manifest at the label machine. Put the labeled package in the stamp press.
- Look at a counter and run `/parcel city <city>` to give it a city address. Assign more counters to the same city to share its mailbox. Existing counters start with their station ID as a city key.
- Hold a manifest and use `/parcel address player <city> <player>` for personal mail or `/parcel address city <city>` to collect your shipment there yourself. With MCA Reborn, look at a resident of the village served by that city's counter and use `/parcel address villager <city>`.
- Put loading floor tiles next to one counter. Aim at the part of a tile where you want the package and click a package with an empty hand to pick it up. A loading area can connect up to 24 tiles, and medium packages can turn to fit.
- Choose **Dispatch** at the counter or dispatch from a parcel cart. When staging more than one destination, look at the counter and run `/parcel send <city>` to send just that city's packages. Station and cart shipments share one in-flight slot per sender.
- Postage for personal cargo is five credits per accepted shipment plus one credit per capacity unit. At arrival, only the addressed player can collect personal mail from a matching counter. MCA mail waits at the city if the resident is unavailable. The original sender can retrieve it there.

## Install

1. Set up a Minecraft 1.21.1 instance with NeoForge and Java 21.
2. Download the mod JAR from [GitHub Releases](https://github.com/sayore/parcel-and-company/releases/latest).
3. Put the JAR in the instance's `mods` directory and move any older Parcel & Company JAR out of that directory. For multiplayer, install the same release on the server and each client.

JEI, EMI and Jade are optional. Jade shows parcel status and handling icons on workstations and cargo, plus capacity and pallet filters. Carry On is optional too. If you use it, add `parcelco:parcel_cart` to `blacklist.forbiddenEntities` in Carry On's `config/carryon-common.toml` to reserve sneak-right-click for unloading. To keep parcel stacks, pallet controls and fixed stations in place, append `parcelco:parcel_pile`, `parcelco:parcel_pallet`, `parcelco:parcel_shelter`, `parcelco:post_office_desk`, `parcelco:repair_station` and `parcelco:label_machine` to `blacklist.forbiddenTiles`.

## Screenshots

| Parcel shelter | Sorting pallets |
| --- | --- |
| ![Timber parcel shelter with a fabric canopy](docs/screenshots/parcel-shelter.png) | ![Labeled parcels arranged on wooden pallets](docs/screenshots/parcel-sorting.png) |

| Workshop | Parcel carts |
| --- | --- |
| ![Stamp press, label machine, packing desk, repair bench and scale in the workshop](docs/screenshots/workshop.png) | ![Loaded wooden parcel carts in front of the post office](docs/screenshots/parcel-carts.png) |

[See the in-game handbook](docs/screenshots/handbook.png).

## Build from source

Use JDK 21. The Gradle Wrapper downloads the pinned version and resolves dependencies from their Maven repositories.

```sh
./gradlew build
```

On Windows use `gradlew.bat build`. The build runs the parcel layout and texture tests and writes the distributable JAR to `build/libs/`. Run `./gradlew runGameTestServer` for the headless placement and cart interaction tests. GitHub Actions runs both.

To generate a fresh demo world, use the `runServerDemoGen` Gradle task. It uses `run-demo-gen/` as its working directory and requires acceptance of the Minecraft server EULA there. Create or edit `run-demo-gen/server.properties` with `level-name=ParcelDemo` and `level-type=minecraft:flat`, then move the generated `ParcelDemo` directory to `run-demo/saves/ParcelDemo`. Use `runClientDemo` to explore it or `runClientAudit` to capture screenshots under `run-demo/screenshots/audit/`.

## License

Parcel & Company is available under the [PolyForm Noncommercial License 1.0.0](LICENSE). It permits use, modification and redistribution for permitted noncommercial purposes under its terms.
