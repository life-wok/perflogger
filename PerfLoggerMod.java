package com.example.perflogger;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.PrintWriter;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Samples performance every 5 s and writes SAMPLE / ISSUE / EVENT lines to logs/perflogger/.
 * Also records whether you are in singleplayer, on a server, or in a menu.
 */
public class PerfLoggerMod implements ClientModInitializer {
    private static final long WINDOW_NS = 5_000_000_000L;
    private static final long ISSUE_COOLDOWN_MS = 30_000L;

    private PrintWriter out;
    private boolean logServerAddress = false;   // config: logServerAddress (default false = privacy)
    private boolean concurrentGc = false;        // ZGC / Shenandoah report concurrent work as GC time
    private int highMemStreak = 0;

    // Iris (shader loader) detection, done by reflection so Iris is optional
    private Object irisApi;
    private java.lang.reflect.Method irisInUse;
    private boolean irisLookedUp = false;
    private String lastShaderState = null;
    private final Map<String, Long> lastIssue = new HashMap<>();

    // client per-window counters
    private long windowStart = System.nanoTime();
    private volatile long lastFrameNs = 0;
    private volatile long worstFrameNs = 0;
    private volatile int frames = 0;
    private long tickStartNs = 0, tickSumNs = 0, worstTickNs = 0;
    private int ticks = 0;
    private long lastGcCount = 0, lastGcMs = 0;

    // integrated-server (singleplayer) tick counters, written from the server thread
    private volatile long srvTickStart = 0;
    private final AtomicLong srvTickSum = new AtomicLong();
    private final AtomicLong srvTickWorst = new AtomicLong();
    private final AtomicLong srvTickCount = new AtomicLong();

    @Override
    public void onInitializeClient() {
        try {
            Path dir = FabricLoader.getInstance().getGameDir().resolve("logs").resolve("perflogger");
            Files.createDirectories(dir);
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss"));
            out = new PrintWriter(Files.newBufferedWriter(dir.resolve("perf-" + stamp + ".log")), true);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        loadConfig();
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            String n = gc.getName().toLowerCase();
            if (n.contains("zgc") || n.contains("shenandoah")) concurrentGc = true;
        }
        writeSystemInfo();

        // Frame counter: the HUD element is drawn once per rendered frame.
        HudElementRegistry.addFirst(Identifier.fromNamespaceAndPath("perflogger", "frame_counter"), (graphics, delta) -> {
            long now = System.nanoTime();
            if (lastFrameNs != 0) worstFrameNs = Math.max(worstFrameNs, now - lastFrameNs);
            lastFrameNs = now;
            frames++;
        });

        ClientTickEvents.START_CLIENT_TICK.register(mc -> tickStartNs = System.nanoTime());
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            long d = System.nanoTime() - tickStartNs;
            tickSumNs += d;
            worstTickNs = Math.max(worstTickNs, d);
            ticks++;
            if (System.nanoTime() - windowStart >= WINDOW_NS) {
                try { analyse(mc); } catch (Throwable t) { out.println("ERROR in analyse: " + t); }
                resetWindow();
            }
        });

        // Integrated server only fires these in singleplayer / LAN-host.
        ServerTickEvents.START_SERVER_TICK.register(server -> srvTickStart = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            long d = System.nanoTime() - srvTickStart;
            srvTickSum.addAndGet(d);
            srvTickCount.incrementAndGet();
            srvTickWorst.accumulateAndGet(d, Math::max);
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) ->
                mc.execute(() -> out.println("EVENT " + now() + " JOINED_WORLD mode=" + context(mc))));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) ->
                out.println("EVENT " + now() + " LEFT_WORLD"));
    }

    /** Creates config/perflogger.properties on first run. */
    private void loadConfig() {
        Path cfg = FabricLoader.getInstance().getConfigDir().resolve("perflogger.properties");
        Properties p = new Properties();
        try {
            if (Files.exists(cfg)) {
                try (var in = Files.newInputStream(cfg)) { p.load(in); }
            } else {
                p.setProperty("logServerAddress", "false");
                try (var o = Files.newOutputStream(cfg)) {
                    p.store(o, "Perf Logger. logServerAddress=true writes the multiplayer server address into logs.");
                }
            }
        } catch (IOException ignored) { }
        logServerAddress = Boolean.parseBoolean(p.getProperty("logServerAddress", "false"));
    }

    /** "on", "off", "unknown" or "noiris" (Iris not installed). */
    private String shaderState() {
        try {
            if (!irisLookedUp) {
                irisLookedUp = true;
                try {
                    Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                    irisApi = c.getMethod("getInstance").invoke(null);
                    irisInUse = c.getMethod("isShaderPackInUse");
                } catch (Throwable t) {
                    irisApi = null;
                }
            }
            if (irisApi == null) return "noiris";
            return ((Boolean) irisInUse.invoke(irisApi)) ? "on" : "off";
        } catch (Throwable t) {
            return "unknown";
        }
    }

    /** Best-effort name of the selected shader pack, read from Iris' config file. */
    private String shaderPackName() {
        try {
            Path cfg = FabricLoader.getInstance().getConfigDir().resolve("iris.properties");
            if (!Files.exists(cfg)) return "?";
            Properties p = new Properties();
            try (var in = Files.newInputStream(cfg)) { p.load(in); }
            return p.getProperty("shaderPack", "?");
        } catch (Throwable t) {
            return "?";
        }
    }

    private static String now() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
    }

    /** "menu", "singleplayer" or "multiplayer(address)". */
    private String context(Minecraft mc) {
        if (mc.level == null) return "menu";
        if (mc.getSingleplayerServer() != null) return "singleplayer";
        ServerData sd = mc.getCurrentServer();
        if (sd != null) return logServerAddress ? "multiplayer(" + sd.ip + ")" : "multiplayer";
        return "multiplayer(unknown)";
    }

    private int pingMs(Minecraft mc) {
        try {
            if (mc.player == null || mc.getConnection() == null) return -1;
            var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            return info == null ? -1 : info.getLatency();
        } catch (Throwable t) {
            return -1;
        }
    }

    private void writeSystemInfo() {
        Runtime rt = Runtime.getRuntime();
        out.println("=== SYSTEM INFO ===");
        String mcVer = FabricLoader.getInstance().getModContainer("minecraft")
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
        out.println("Minecraft: " + mcVer);
        out.println("OS: " + System.getProperty("os.name") + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch"));
        out.println("Java: " + System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")");
        out.println("CPU threads: " + rt.availableProcessors());
        out.println("Max heap MB: " + rt.maxMemory() / 1048576);
        out.println("JVM args: " + ManagementFactory.getRuntimeMXBean().getInputArguments());
        StringBuilder gcs = new StringBuilder();
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) gcs.append(gc.getName()).append("; ");
        out.println("Garbage collectors: " + gcs);
        out.println("Mods:");
        for (ModContainer m : FabricLoader.getInstance().getAllMods()) {
            String id = m.getMetadata().getId();
            if (id.startsWith("fabric-") || id.equals("java")) continue;
            out.println("  " + id + " " + m.getMetadata().getVersion().getFriendlyString());
        }
        long maxMb = rt.maxMemory() / 1048576;
        if (maxMb < 3000) issue("LOW_HEAP", "Only " + maxMb + " MB of RAM allocated to Minecraft. 4-6 GB is a good target for modded play.");
        if (maxMb > 12000) issue("HUGE_HEAP", maxMb + " MB allocated. Too much RAM can cause long garbage-collection pauses.");
        boolean hasGcFlag = ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
                .anyMatch(a -> a.contains("UseG1GC") || a.contains("UseZGC") || a.contains("Shenandoah"));
        if (!hasGcFlag) out.println("NOTE: no explicit GC flags set (default GC is used).");
        out.println("=== SAMPLES (every 5s) ===");
    }

    private void analyse(Minecraft mc) {
        double secs = (System.nanoTime() - windowStart) / 1e9;
        int f = frames;
        double fps = f / secs;
        double worstFrameMs = worstFrameNs / 1e6;
        double avgTickMs = ticks == 0 ? 0 : (tickSumNs / (double) ticks) / 1e6;
        double worstTickMs = worstTickNs / 1e6;

        long sCount = srvTickCount.getAndSet(0);
        long sSum = srvTickSum.getAndSet(0);
        double srvAvgMs = sCount == 0 ? -1 : (sSum / (double) sCount) / 1e6;
        double srvWorstMs = sCount == 0 ? -1 : srvTickWorst.getAndSet(0) / 1e6;

        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / 1048576;
        long maxMb = rt.maxMemory() / 1048576;
        double memPct = 100.0 * usedMb / maxMb;

        long gcCount = 0, gcMs = 0;
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            gcCount += Math.max(0, gc.getCollectionCount());
            gcMs += Math.max(0, gc.getCollectionTime());
        }
        long gcDeltaMs = gcMs - lastGcMs;
        long gcDeltaCount = gcCount - lastGcCount;
        lastGcMs = gcMs;
        lastGcCount = gcCount;

        int entities = -1, chunks = -1;
        if (mc.level != null) {
            entities = 0;
            for (var e : mc.level.entitiesForRendering()) entities++;
            chunks = mc.level.getChunkSource().getLoadedChunksCount();
        }
        int rd = mc.options.renderDistance().get();
        int sd = mc.options.simulationDistance().get();
        String ctx = context(mc);
        String shaders = shaderState();
        if (!shaders.equals(lastShaderState)) {
            out.println("EVENT " + now() + " SHADERS " + shaders + ("on".equals(shaders) ? " pack=" + shaderPackName() : ""));
            lastShaderState = shaders;
        }
        boolean multiplayer = ctx.startsWith("multiplayer");
        highMemStreak = memPct > 90 ? highMemStreak + 1 : 0;
        int ping = multiplayer ? pingMs(mc) : -1;

        out.printf("SAMPLE %s mode=%s fps=%.1f worstFrame=%.0fms avgTick=%.1fms worstTick=%.0fms srvTick=%.1fms/%.0fms ping=%dms mem=%d/%dMB(%.0f%%) gc=%d(%dms) entities=%d chunks=%d renderDist=%d simDist=%d shaders=%s%n",
                now(), ctx, fps, worstFrameMs, avgTickMs, worstTickMs, srvAvgMs, srvWorstMs, ping,
                usedMb, maxMb, memPct, gcDeltaCount, gcDeltaMs, entities, chunks, rd, sd, shaders);

        boolean rendering = f > 0 && mc.level != null;
        if (rendering && fps < 30) issue("LOW_FPS", String.format("[%s] Average FPS %.1f over the last 5s (renderDist=%d).", ctx, fps, rd));
        if (rendering && worstFrameMs > 250) issue("FRAME_SPIKE", String.format("[%s] A single frame took %.0f ms (stutter). GC in window: %d ms.", ctx, worstFrameMs, gcDeltaMs));
        if (avgTickMs > 20) issue("SLOW_CLIENT_TICK", String.format("[%s] Client ticks average %.1f ms (limit is 50). Likely a mod or too many entities/block entities.", ctx, avgTickMs));
        if (worstTickMs > 150) issue("TICK_SPIKE", String.format("[%s] One client tick took %.0f ms.", ctx, worstTickMs));
        if (srvAvgMs > 35) issue("SLOW_SERVER_TICK", String.format("[singleplayer] Integrated server ticks average %.1f ms (limit is 50). The world itself is lagging, not just rendering.", srvAvgMs));
        if (srvWorstMs > 200) issue("SERVER_TICK_SPIKE", String.format("[singleplayer] One integrated-server tick took %.0f ms.", srvWorstMs));
        if (ping > 250) issue("HIGH_PING", "[" + ctx + "] Ping is " + ping + " ms. This is network or server lag, not your PC.");
        if (highMemStreak >= 3) issue("HIGH_MEMORY", String.format("Heap above 90%% for %d samples in a row (now %d/%d MB). Risk of constant GC or crashes.", highMemStreak, usedMb, maxMb));
        boolean gcBusy = gcDeltaMs > secs * 1000 * 0.05;
        // With ZGC/Shenandoah the GC time is mostly background work, so only flag it if frames actually hitched.
        if (gcBusy && (!concurrentGc || worstFrameMs > 100)) issue("GC_PRESSURE", String.format("GC used %d ms in %.1fs (%d collections, worst frame %.0f ms).", gcDeltaMs, secs, gcDeltaCount, worstFrameMs));
        if (entities > 400) issue("MANY_ENTITIES", "[" + ctx + "] " + entities + " entities loaded around the player.");
        if (rd > 20 && rendering && fps < 60) issue("HIGH_RENDER_DISTANCE", "Render distance " + rd + " with FPS " + (int) fps + ".");
        if (sd > 12 && srvAvgMs > 10) issue("HIGH_SIM_DISTANCE", String.format("Simulation distance %d with integrated server tick %.1f ms.", sd, srvAvgMs));
    }

    private void issue(String key, String msg) {
        long now = System.currentTimeMillis();
        Long last = lastIssue.get(key);
        if (last != null && now - last < ISSUE_COOLDOWN_MS) return;
        lastIssue.put(key, now);
        out.println("ISSUE [" + key + "] " + msg);
    }

    private void resetWindow() {
        windowStart = System.nanoTime();
        frames = 0; worstFrameNs = 0; lastFrameNs = 0;
        ticks = 0; tickSumNs = 0; worstTickNs = 0;
    }
}
