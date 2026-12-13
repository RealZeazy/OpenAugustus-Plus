Platform libraries in this distribution

LWJGL 3.3.6 and its platform libraries are bundled from Maven Central.
https://github.com/LWJGL/lwjgl3/tree/3.3.6
https://github.com/glfw/glfw
https://github.com/memononen/nanovg

OpenAL Soft is used as a dynamically loaded shared library (LGPL).
Upstream source: https://github.com/kcat/openal-soft/tree/1.24.1
The native library can be replaced with a compatible build by specifying
-Dorg.lwjgl.openal.libname=<absolute path> when starting Java.

Only the Java GLU/vector utilities are retained from the previous LWJGL
bundle. Their OpenGL calls are linked to the LWJGL 3 bindings at build time.
https://github.com/LWJGL/lwjgl
