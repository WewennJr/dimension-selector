# Dimension Selector

Fabric 1.21.1 mod that adds a server-authoritative dimension adventure mode: operators select a Start and Goal dimension, launch a run that resets and teleports all players, tracks winners, and can regenerate the world with a new seed.

## Compatibility

| Component | Version |
| --- | --- |
| Minecraft | 1.21.1 |
| Fabric Loader | `>= 0.20.1` |
| Fabric API | `0.116.19+1.21.1` |
| Java | 21 |
| Environment | client + server (`*`) |

## Project Structure

```text
src/main/java/fr/wewennjr/dimensionselector/
├── DimensionSelector.java              # common entrypoint
├── adventure/
│   ├── AdventureManager.java           # run state, spawn, teleport, win tracking
│   └── WorldResetManager.java          # reset markers, world swap, resume
├── network/
│   ├── ModNetworking.java              # payload registration, validation, routing
│   ├── *Payload.java                   # C2S/S2C payload codecs
│   ├── DimensionRole.java              # START / GOAL
│   └── SelectorState.java              # shared selector snapshot
└── util/DimensionUtil.java             # display names, priority, helpers

src/client/java/fr/wewennjr/dimensionselector/
├── client/DimensionSelectorClient.java # keybind and client payload receivers
└── client/gui/                         # selector, reset confirmation, widgets, previews

src/main/resources/
├── fabric.mod.json
└── assets/dimension-selector/lang/en_us.json
```

## Build and Development

```bash
./gradlew build
./gradlew runServer
./gradlew runClient
```

- Java 21 is required.
- Release jar: `build/libs/dimension-selector-1.0.0.jar`.
- Loom split source sets are configured: common/server code in `src/main`, client-only code in `src/client`.
- CI workflow: `.github/workflows/build.yml` builds with Java 21 and uploads `build/libs/dimension-selector-*.jar`.

## Architecture

### Server

`DimensionSelector` registers:

1. Payload types (`ModNetworking.registerPayloads`) and server receivers (`registerServerReceivers`).
2. `AdventureManager` tick/join/respawn listeners.
3. `WorldResetManager` server lifecycle listeners.

All gameplay state is static and server-side. Clients only render a snapshot sent by the server. Every mutating request is validated server-side against `player.hasPermissions(2)` and current state.

### Client

`DimensionSelectorClient`:

- Binds the selector key to `K` and sends `RequestOpenPayload`.
- Opens `DimensionSelectorScreen` from `OpenSelectorPayload`.
- Updates an open screen from `SelectorStatePayload`.
- Displays `ServerNoticePayload` messages.
- Enforces hold-to-confirm interactions for Start and Stop.

### Protocol

| Payload ID | Direction | Fields | Purpose |
| --- | --- | --- | --- |
| `request_open` | C2S | none | Request selector state |
| `open_selector` | S2C | `SelectorState` | Open selector with current state |
| `select_role` | C2S | `dimension`, `role` | Set Start or Goal dimension |
| `state` | S2C | `SelectorState` | Broadcast state updates to operators |
| `launch` | C2S | `regenerateWorld` | Launch run or schedule reset |
| `stop_run` | C2S | none | Stop active run |
| `notice` | S2C | `messageKey` | Localized server notice |

`SelectorState` wire format: dimension list, nullable Start, nullable Goal, active flag, run ID, winner names. Dimension and winner counts are capped at 65536 during decode; winner names are length-limited to 64.

Outgoing custom packets are sent only when `ServerPlayNetworking.canSend(player, TYPE)` is true, so vanilla clients and unmodded operators never receive custom payloads from broadcasts.

### Adventure Behavior

- `AdventureManager.launch`:
  - Validates Start != Goal and both dimensions exist.
  - Computes the Start spawn, sets the Overworld default spawn if Start is the Overworld, resets all online players, teleports them to Start, and sets their respawn point.
  - Resets player inventory, armor/offhand, effects, health, absorption, fire, air, hunger, XP, velocity, fall distance.
  - Increments `runId`; clients close stale selector screens when `runId` changes.
- Join/respawn handling:
  - `ServerPlayConnectionEvents.JOIN` schedules the Start teleport for 2 ticks later.
  - `ServerPlayerEvents.AFTER_RESPAWN` schedules it for 1 tick later.
  - Deferring avoids teleporting mid-`PlayerManager.onPlayerConnect`, which would make vanilla continue with the old Overworld level.
- Win tracking runs every 5 server ticks for players whose current dimension equals the Goal.
- `stopRun` clears active state and winners; the GUI requires a 3 second hold to send it.

### Spawn Selection

- **Overworld**: uses the shared world spawn position.
- **The Nether**: searches around `0,0` from Y=120 down to Y=32 for safe standing; falls back to a stone platform at Y=72.
- **The End**: uses `ServerLevel.END_SPAWN_POINT` and ensures the obsidian platform exists.
- **Other dimensions**: searches around `0,0` using the motion-blocking heightmap and falls back to a generated platform.
- Safe standing requires air at feet/head, a motion-blocking non-fluid floor, and excludes magma/cactus.

## World Regeneration

A full world/seed replacement is destructive and cannot be performed on a live server. The reset is split across server lifecycle events:

1. `launch(regenerateWorld=true)` writes `world/dimension-selector/reset.properties` (`seed`, `start`, `goal`).
2. The server is stopped asynchronously with `server.execute(() -> server.halt(false))`.
3. On `SERVER_STOPPED`:
   - Dedicated server: snapshot and update `level-seed` in `server.properties`.
   - Integrated server: read `world/level.dat`, update `Data.WorldGenSettings.seed`, write a prepared `level.dat`.
   - Move the existing world directory to a sibling backup: `.<world-name>.dimension-selector-old-<uuid>`.
   - Create a fresh world directory, preserve `world/datapacks`, and write `world/dimension-selector/resume.properties`.
   - Delete the backup; if deletion fails it is retried on the next start.
   - On any failure, restore the previous world directory and `server.properties`, then log the error.
4. On the next `SERVER_STARTED`:
   - Remove leftover backup directories.
   - Read and delete `resume.properties`, then resume the adventure in the newly generated world.
   - Delete stale `reset.properties` if a reset marker survived a forced shutdown.

For a dedicated server, the new world is created by vanilla on the next start from the updated `level-seed`. The server process is not relaunched by the mod; use the hosting panel or a service manager (for example systemd `Restart=always`) for automatic restart.

### State Files

| Path | Purpose |
| --- | --- |
| `world/dimension-selector/reset.properties` | Pending reset request |
| `world/dimension-selector/resume.properties` | Adventure to restore after fresh world generation |
| `<world-parent>/.<world-name>.dimension-selector-old-<uuid>` | Temporary backup during reset; removed after swap or next startup |

## Manual Dedicated Reset Test

1. Start a dedicated server and wait for `Done (...)`.
2. Create `world/dimension-selector/reset.properties`:
   ```properties
   seed=24680
   start=minecraft:the_nether
   goal=minecraft:the_end
   ```
3. Run `stop` and wait for process exit.
4. Verify `server.properties` has `level-seed=24680` and the log contains `Fresh world prepared with seed 24680`.
5. Start the server again; verify `No existing world data, creating new world` and `Adventure resumed in regenerated world`.

## Known Constraints

- The reset requires the server to stop and load a fresh world.
- Only `datapacks` and the mod's marker directory are intentionally preserved across a reset.
- The mod lists dimensions returned by `server.getAllLevels()`; dimensions must be registered before server startup to appear.
- Custom dimension spawn placement assumes a heightmap is available; otherwise it falls back to a platform near `0,0`.

## License

CC0-1.0. See [LICENSE](LICENSE).
