PERF LOGGER 1.1.0 - Minecraft 26.2 / Fabric

Requirements: JDK 25, Gradle 9.5.1 (or copy these files into the official Fabric
26.2 example-mod template, which already has the Gradle wrapper).

Build:
  gradle wrapper --gradle-version 9.5.1     (only if you have no wrapper)
  ./gradlew build        (Windows: gradlew.bat build)

Install:
  Put build/libs/perflogger-1.1.0.jar in .minecraft/mods
  (needs Fabric Loader 0.19+ and Fabric API for 26.2)

Use:
  Play 10-20 minutes, especially where it lags. Then send the newest file in
  .minecraft/logs/perflogger/

Privacy: the log contains your mod list and, on multiplayer, the server address.
Delete or replace the address in the file if you don't want to share it.

If the build fails: the Fabric API version in gradle.properties may be older/newer than
what exists. Check the latest "+26.2" version on modrinth.com/mod/fabric-api and edit
fabric_version. If you get a compile error, send me the error text.
