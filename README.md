# Perf Logger

A small **client-side Fabric mod** that records how well Minecraft is running and writes it to a plain text log. Use it to find out what's slowing your game down, to compare settings (shaders on/off, render distance, JVM flags), or to send a log to someone helping you.

Built for **Minecraft 26.2** (Fabric, Java 25).

## What it logs

A new file is created each launch at `.minecraft/logs/perflogger/perf-<date>.log`.

- **System info** at the top: Minecraft version, OS, Java, CPU threads, RAM allocated, JVM arguments, garbage collectors and your full mod list.
- **A `SAMPLE` line every 5 seconds:** FPS, worst frame time, client tick time, integrated-server tick time (singleplayer), ping (multiplayer), memory use, GC time, entities, loaded chunks, render and simulation distance.
- **`mode=`** on every line: `menu`, `singleplayer` or `multiplayer`.
- **`shaders=`** on every sample: `on`, `off` or `noiris`. It's detected through [Iris](https://irisshaders.dev/) if installed, and an `EVENT ... SHADERS` line (with the pack name) appears whenever you switch.
- **`EVENT` lines** when you join or leave a world.
- **`ISSUE` lines** when something looks wrong (low FPS, frame spikes, slow ticks, high ping, memory pressure, too many entities, too little or too much RAM). Each type is limited to once per 30 seconds.

Example:

```
SAMPLE 20:25:11 mode=singleplayer fps=881.2 worstFrame=7ms avgTick=0.6ms worstTick=2ms srvTick=3.1ms/9ms ping=-1ms mem=1252/4096MB(31%) gc=4(94ms) entities=147 chunks=637 renderDist=12 simDist=6
ISSUE [HIGH_PING] [multiplayer] Ping is 285 ms. This is network or server lag, not your PC.
```

## Install

1. Install Fabric Loader and Fabric API for Minecraft 26.2.
2. Download `perflogger-<version>.jar` from the [Releases](../../releases) page and put it in your `mods` folder.
3. Play, then open `.minecraft/logs/perflogger/`.

## Privacy

Logs contain your mod list and system info. The multiplayer **server address is not logged by default**. To include it, set `logServerAddress=true` in `config/perflogger.properties`. Nothing is sent anywhere; the mod only writes a local file.

## Notes and limitations

- Only tested on Minecraft 26.2 with Fabric. Other versions and loaders are not supported.
- Frames are counted through the HUD, so hiding the HUD (F1) pauses the FPS counter.
- With ZGC or Shenandoah, "GC time" includes background work. The mod only reports GC pressure with those collectors when frames actually hitched.
- Thresholds for `ISSUE` lines are rules of thumb, not hard limits.

## Build from source

Needs JDK 25 and Gradle 9.5.1.

```
gradle wrapper --gradle-version 9.5.1
./gradlew build
```

The jar is written to `build/libs/`. Pushing a tag like `v1.3.0` makes GitHub Actions build the jar and attach it to a Release automatically.

## License

MIT, see [LICENSE](LICENSE).
