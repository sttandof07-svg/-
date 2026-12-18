NEXUS Forge Bridge — Minecraft Java 1.20.1 Forge

Build requirements: JDK 17 and Gradle 8.1.1+.
In this folder:
  gradle wrapper --gradle-version 8.1.1
  gradlew build
Copy build/libs/nexus-bridge-1.0.0.jar into .minecraft/mods.
Launch Forge 1.20.1 (tested target: Forge 47.2.0).

Mod listens ONLY on 127.0.0.1:8765.
Singleplayer: press F3+P until chat says "Pause on lost focus: Disabled".
Control runs inside Minecraft client tick, not Windows keyboard injection.
The client must continue ticking. If Minecraft is paused on focus loss, background control pauses too.
Visual capture is separate; Minecraft/OpenGL PrintWindow can be black while minimized.
