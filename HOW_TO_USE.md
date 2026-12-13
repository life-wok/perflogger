# How to use Perf Logger

Perf Logger records how well Minecraft is running, then an AI reads the log and suggests ways to get more FPS.

## 1. Install

1. Install **Fabric Loader** and **Fabric API** for Minecraft 26.2.
2. Download the mod:
   - **Easiest:** open the [Releases](https://github.com/life-wok/perflogger/actions/workflows/main.yml). page and download `perflogger-<version>.jar`.
   - **From the Actions tab:** open the latest **Build mod** run, scroll down to **Artifacts**, and download **perflogger-jar**. Unzip it to get the `.jar`. You need to be logged in to GitHub for this.
3. Put the `.jar` in your `mods` folder (`.minecraft/mods`).

## 2. Record a log

1. Start Minecraft with the Fabric profile.
2. Play for **20 to 30 minutes straight**, with as few other programs open in the background as possible. This gives the best results.
3. Quit the game. Your log is in `.minecraft/logs/perflogger/`. The newest file is from your last session.

Tips:
- Play in the places that lag, or the heaviest parts of your world.
- For shader tests, do one session with shaders on and one with them off.

## 3. Get advice from an AI

1. Open [ANALYZE.md](ANALYZE.md) and copy the prompt.
2. At the top, fill in your **monitor's refresh rate**. You can also add your **CPU, GPU and RAM** for better results.
3. Paste the prompt into your AI and attach your log file. If it won't take a `.log` file, rename it to `.txt`.
4. You'll get suggestions for settings to change and mods that could make your game run faster. Check any mod it recommends yourself before installing, because AIs can make mistakes.

Tested with Claude and Gemini. Other AIs should work but haven't been tested.
