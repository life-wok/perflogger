# Perf Logger

A small **Fabric mod for Minecraft 26.2** that records how well your game is running. You send the log to an AI, and it tells you what's slowing the game down and how to get more FPS.

> Tested with Claude and Gemini. Only supports Minecraft 26.2 on Fabric (Java 25).

> if you got fabric already go to the HOW TO USE 

---

## How to use

### 1. Install
1. Install **Fabric Loader** and **Fabric API** for Minecraft 26.2.
2. Download the mod from the **[Actions tab](../../actions)**:
   1. Click the latest run called **Build mod** (it needs a green checkmark).
   2. Scroll down to **Artifacts** and click **perflogger-jar**.
   3. Unzip the download. The `.jar` inside is the mod.
   
   You need to be logged in to GitHub to download from the Actions tab. If a [Release](../../releases) is available, you can download the `.jar` from there without logging in.
3. Put the `.jar` in your `.minecraft/mods` folder.

### 2. Record a log
1. Start Minecraft with the Fabric profile.
2. Play for **20 to 30 minutes straight**, with as few other programs open as possible.
3. Quit the game. Your log is in `.minecraft/logs/perflogger/`. The newest file is from your last session.

Tips: play in the places that lag, and do one session with shaders on and one with them off.

### 3. Get advice from an AI
1. Open [ANALYZE.md](ANALYZE.md) and copy the prompt.
2. At the top, fill in your **monitor's refresh rate**. Adding your **CPU, GPU and RAM** gives better results.
3. Paste the prompt into your AI and attach your log. If it won't take a `.log` file, rename it to `.txt`.
4. You'll get suggestions for settings and mods that could raise your FPS. Check any mod it recommends yourself, because AIs can make mistakes.

---

## How it works

Every 5 seconds the mod takes a **sample**: a snapshot of how the game is doing. It writes each snapshot as one line in a text file. Nothing is sent over the internet, and it doesn't change how the game runs.

### What each sample measures

| Field | What it means |
|---|---|
| `mode` | Where you are: `menu`, `singleplayer` or `multiplayer` |
| `fps` | Frames drawn per second, averaged over the 5 seconds |
| `worstFrame` | The longest single frame in that window. A big number means a stutter |
| `avgTick` / `worstTick` | How long the game's logic takes on your side. Minecraft runs 20 ticks a second, so each tick has 50 ms |
| `srvTick` | Same, but for the built-in world server in singleplayer. High means the world itself is lagging, not the graphics |
| `ping` | Delay to a multiplayer server, in ms |
| `mem` | Memory in use out of the RAM given to Minecraft |
| `gc` | Garbage collection: how often and how long Java spent cleaning up memory |
| `entities`, `chunks` | How many mobs/items and loaded chunks are around you. More means more work |
| `renderDist`, `simDist` | Your render distance and simulation distance |
| `shaders` | `on`, `off`, or `noiris` if Iris isn't installed |

### What else is in the log
- **System info** at the top: Minecraft version, Java, CPU threads, RAM, JVM arguments and your full mod list. This tells the AI which performance mods you already have.
- **`EVENT` lines** when you join or leave a world, or switch shaders on or off.
- **`ISSUE` lines**, rough automatic warnings such as low FPS, big stutters, slow ticks, high ping, high memory use or too little RAM. Each type is shown at most once every 30 seconds. They're only hints, so the AI checks them against the samples.

### How it measures things (in simple terms)
- **FPS:** the mod counts how many times the screen is drawn.
- **Stutters:** it times the gap between frames and keeps the longest one.
- **Ticks:** it starts a stopwatch at the start of each game tick and stops it at the end.
- **Memory and GC:** it reads Java's own counters.
- **Singleplayer vs multiplayer:** it checks whether a built-in server is running. The server address is **hidden by default**. Set `logServerAddress=true` in `config/perflogger.properties` to include it.
- **Shaders:** it asks Iris if a shader pack is active, and reads the pack name from Iris's config file.

### Why an AI?
The log is a lot of numbers. The AI compares them against your monitor's refresh rate and your mod list, works out what's limiting your FPS (graphics, game logic, memory or network), and ranks changes to try.

---

## Privacy

The log contains your mod list and system info. The multiplayer server address is not written unless you turn it on. Nothing is uploaded; the mod only writes a local file.

## Limitations
- Frames are counted through the HUD, so hiding the HUD (F1) pauses the FPS counter.
- With ZGC or Shenandoah (common in launchers), a nearly full memory bar and long "gc" times are normal. The mod only warns about GC if frames actually stuttered.
- Warning thresholds are rules of thumb, not hard limits.
- The AI's advice isn't guaranteed. Test one change at a time.

## Build from source

Needs JDK 25 and Gradle 9.5.1.

```
gradle wrapper --gradle-version 9.5.1
./gradlew build
```

The jar is written to `build/libs/`. Pushing a tag like `v1.3.0` makes GitHub build it and attach it to a Release.

## License

MIT, see [LICENSE](LICENSE).
