# Analyse your log with an AI

Attach your `perf-*.log` file (from `.minecraft/logs/perflogger/`) to Claude, ChatGPT, Gemini or similar, then paste the prompt below. Fill in the two lines at the top first.

- If the assistant won't accept a `.log` file, rename it to `.txt` or paste the text.
- Very long logs may get cut off on free plans. If the answer ignores the end, use a shorter session.
- If the assistant can't search the web, double-check any mod it recommends (name and Minecraft version) yourself.

```
My monitor refresh rate: ___ Hz
My PC (optional, CPU / GPU / RAM): ___

I'm attaching a log from the "Perf Logger" Minecraft mod (Fabric). My goal is to get the MOST FPS and smoothness out of my setup. Please analyse it. Don't ask me questions. Work out the scene from the log (entities, chunks, render/simulation distance, mode, shaders) and state any assumptions you make.

How to read it: the top has system info (Java, RAM, JVM args, garbage collectors, mod list). Then a SAMPLE line every 5 seconds with mode (menu / singleplayer / multiplayer), fps, worstFrame, avgTick/worstTick (client), srvTick (integrated server, singleplayer only), ping, memory, gc, entities, chunks, render/simulation distance and shaders (on / off / noiris). EVENT lines mark joining or leaving worlds and shader changes. ISSUE lines are rough automatic warnings, so check them against the samples before trusting them.

Rules:
- Ignore menu samples and the first samples after joining a world (loading). Analyse singleplayer and multiplayer separately, and shaders on vs off separately.
- Don't invent numbers. Give real figures from the log (median, typical range, worst) and say what the log can't tell you.
- Judge FPS against my refresh rate (frame budget = 1000 / Hz ms). If FPS is already above it, say so and suggest spending the extra on quality instead.
- With ZGC or Shenandoah, a nearly full heap and large "gc" times are normal. Only treat GC as a problem if worstFrame spikes at the same time.
- High ping is network distance, not my PC.
- Read the mod list. Don't recommend mods I already have, and note which performance mods are already installed.

Work out what is limiting FPS: rendering (high fps, low tick times), CPU / game ticks (high avgTick or srvTick), memory and GC (stutters with gc), or the network.

Give me:
1. One-line verdict.
2. FPS summary per mode and shader state, plus the worst stutters.
3. What is limiting FPS and the evidence.
4. A ranked list of the changes most likely to raise FPS: settings first (render distance, simulation distance, shader options, entity/particle settings, RAM, JVM flags), then mods I don't have yet (check they support my Minecraft version), then anything else. Say roughly how big each gain is (small / medium / large), not made-up numbers.
5. What to log next to confirm the changes worked (one change at a time).
```
