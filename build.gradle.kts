import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

buildscript {
    repositories { mavenCentral() }
    dependencies { classpath("org.ow2.asm:asm-commons:9.7.1") }
}

plugins {
    java
}

group = "net.augustus"
version = "b4.23.9"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

// Only the Java vector/GLU helpers are needed from the old distribution.
// Link the binary-only callers against the same API as the source tree.
@CacheableTask
abstract class PrepareRuntime : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val source: RegularFileProperty
    @get:OutputFile
    abstract val archive: RegularFileProperty

    private class Bindings : Remapper() {
        override fun map(name: String) = when (name) {
            "org/lwjgl/opengl/GLContext" -> "org/lwjgl/opengl/GL"
            "org/lwjgl/opengl/ContextCapabilities" -> "org/lwjgl/opengl/GLCapabilities"
            "org/newdawn/slick/opengl/pbuffer/GraphicsFactory" -> "net/minecraft/client/renderer/SlickGraphics"
            "org/lwjgl/openal/AL" -> "net/minecraft/client/audio/OpenALContext"
            else -> name
        }

        override fun mapMethodName(owner: String, name: String, descriptor: String): String {
            if (!descriptor.contains("Ljava/nio/")) return name
            return when ("$owner.$name") {
                "org/lwjgl/opengl/GL11.glGetFloat" -> "glGetFloatv"
                "org/lwjgl/opengl/GL11.glGetInteger" -> "glGetIntegerv"
                "org/lwjgl/opengl/GL11.glLight" -> "glLightfv"
                "org/lwjgl/opengl/GL11.glLoadMatrix" -> "glLoadMatrixf"
                "org/lwjgl/opengl/GL11.glMultMatrix" -> "glMultMatrixf"
                "org/lwjgl/openal/AL10.alListener" -> "alListenerfv"
                "org/lwjgl/openal/AL10.alSourceStop" -> "alSourceStopv"
                "org/lwjgl/openal/AL10.alSource" -> "alSourcefv"
                else -> name
            }
        }
    }

    // The client embeds its own UnicodeFont. Keep the font, image and texture
    // dependencies, not Slick's demos, game loop, input and sound systems.
    private val fontClasses = setOf("AngelCodeFont", "Animation", "Color", "Font", "Graphics", "Image",
        "ImageBuffer", "Renderable", "ShapeFill", "SlickException", "SpriteSheet")

    private fun keepSlick(name: String): Boolean {
        val type = name.removePrefix("org/newdawn/slick/").substringBefore('$').removeSuffix(".class")
        return when (type.substringBefore('/')) {
            "font", "geom", "loading" -> true
            "util" -> type.substringAfter('/') in setOf("ClasspathLocation", "DefaultLogSystem", "FastTrig",
                "FileSystemLocation", "Log", "LogSystem", "ResourceLoader", "ResourceLocation")
            "opengl" -> type != "opengl/CursorLoader" &&
                (!type.startsWith("opengl/pbuffer/") || type == "opengl/pbuffer/FBOGraphics")
            else -> type in fontClasses
        }
    }

    private fun adapt(data: ByteArray, bindings: Bindings): ByteArray {
        val writer = ClassWriter(0)
        val reader = ClassReader(data)
        val remapper = ClassRemapper(writer, bindings)
        if (reader.className == "org/newdawn/slick/loading/LoadingList" ||
            reader.className == "org/newdawn/slick/opengl/renderer/VAOGLRenderer") {
            val node = ClassNode()
            reader.accept(node, 0)
            // Unused global deferred-loading toggle initializes Slick's separate sound store.
            node.methods.removeIf { it.name == "setDeferredLoading" }
            for (method in node.methods) {
                for (call in method.instructions.filterIsInstance<MethodInsnNode>()) {
                    if (call.owner == "org/lwjgl/opengl/GL11" && call.name.endsWith("Pointer") &&
                        call.desc == "(IILjava/nio/FloatBuffer;)V") {
                        call.owner = "net/minecraft/client/renderer/SlickGraphics"
                    }
                }
            }
            node.accept(remapper)
        } else {
            reader.accept(remapper, 0)
        }
        return writer.toByteArray()
    }

    @TaskAction fun prepare() {
        val bindings = Bindings()
        ZipFile(source.get().asFile).use { input ->
            ZipOutputStream(archive.get().asFile.outputStream().buffered()).use { output ->
                input.entries().asSequence().forEach { entry ->
                    val name = entry.name
                    if (!name.endsWith(".class") || name.startsWith("META-INF/") || name == "module-info.class" ||
                        name.startsWith("net/java/games/input/") || name.startsWith("ibxm/")) return@forEach
                    val slick = name.startsWith("org/newdawn/slick/")
                    if (slick && !keepSlick(name)) return@forEach
                    val helper = name.startsWith("org/lwjgl/util/vector/") || name.startsWith("org/lwjgl/util/glu/")
                    if (name.startsWith("org/lwjgl/") && !helper) return@forEach
                    val data = input.getInputStream(entry).use { it.readBytes() }
                    output.putNextEntry(ZipEntry(name).apply { time = 0 })
                    val relink = helper || slick || name.startsWith("com/mojang/realmsclient/") ||
                        name.startsWith("paulscode/sound/libraries/")
                    output.write(if (relink) adapt(data, bindings) else data)
                    output.closeEntry()
                }
            }
        }
    }
}

val prepareRuntime = tasks.register<PrepareRuntime>("prepareRuntime") {
    source.set(layout.projectDirectory.file("libs/augustus-runtime-deps.jar"))
    archive.set(layout.buildDirectory.file("runtime/augustus-runtime.jar"))
}

val lwjglVersion = "3.3.6"
val lwjglModules = listOf("lwjgl", "lwjgl-glfw", "lwjgl-opengl", "lwjgl-openal", "lwjgl-nanovg")
val platforms = listOf("windows", "windows-x86", "windows-arm64", "linux", "linux-arm64", "macos", "macos-arm64")

val javafxVersion = "17.0.21"
val javafxModules = listOf("base", "graphics", "controls", "media", "web", "swing")

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation(files(prepareRuntime))
    lwjglModules.forEach { module ->
        implementation("org.lwjgl:$module:$lwjglVersion")
        platforms.forEach { runtimeOnly("org.lwjgl:$module:$lwjglVersion:natives-$it") }
    }
    implementation(files("libs/augustus-compat-guava.jar"))
    implementation("org.apache.commons:commons-lang3:3.3.2") { isTransitive = false }
    implementation("net.java.jutils:jutils:1.0.0") { isTransitive = false }

    // Discord JDA (транзитивные зависимости нужны: OkHttp, websocket, Jackson и т.д.)
    implementation("net.dv8tion:JDA:5.6.1") {
        exclude(module = "opus-java") // нативный аудио-модуль, нужен только для голоса
    }
    // SLF4J 1.7.x, а не 2.x (причина ниже)
    implementation("org.slf4j:slf4j-api:1.7.36")
    implementation("org.slf4j:slf4j-simple:1.7.36")

    compileOnly("org.projectlombok:lombok:1.18.30")
    annotationProcessor("org.projectlombok:lombok:1.18.30")
    compileOnly("com.google.code.findbugs:jsr305:3.0.2")
    compileOnly("org.jetbrains:annotations:24.0.1")
    javafxModules.forEach { compileOnly("org.openjfx:javafx-$it:$javafxVersion:linux") { isTransitive = false } }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 8
    options.encoding = "UTF-8"
}

tasks.compileJava {
    options.compilerArgs.addAll(listOf("-nowarn", "-Xlint:none", "-Xmaxerrs", "5000"))
    options.isFork = true
    options.forkOptions.memoryMaximumSize = "4g"
}

tasks.processResources {
    exclude("META-INF/MANIFEST.MF", "org/lwjgl/**", "META-INF/maven/com.paulscode/librarylwjglopenal/**",
        "META-INF/maven/net.java.jinput/**", "lwjgl*.dll*", "liblwjgl*", "OpenAL*.dll", "libopenal*", "openal.dylib",
        "jinput-*.dll", "libjinput-*")
}

tasks.jar {
    archiveFileName = "OpenAugustus-Plus.jar"
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    filesMatching("org/lwjgl/**/*.class") { duplicatesStrategy = DuplicatesStrategy.FAIL }
    manifest {
        attributes(
            "Main-Class" to "Start",
            "Implementation-Title" to "OpenAugustus+",
            "Implementation-Version" to project.version
        )
    }
    from({
        configurations.runtimeClasspath.get().files.reversed().map { file ->
            zipTree(file).matching {
                if (!file.name.startsWith("lwjgl-")) include("**/*.class")
                exclude("META-INF/MANIFEST.MF", "META-INF/versions/**", "**/module-info.class")
            }
        }
    })
}

val verifyPlatformJar = tasks.register("verifyPlatformJar") {
    group = "verification"
    description = "Checks that the shipped jar contains only one set of platform bindings and all matching natives."
    val artifact = tasks.jar.flatMap { it.archiveFile }
    val libraries = configurations.runtimeClasspath.get().filter { it.name.startsWith("lwjgl-") }
    val expected = lwjglModules.flatMap { module ->
        val base = "$module-$lwjglVersion"
        listOf("$base.jar") + platforms.map { "$base-natives-$it.jar" }
    }.toSet()
    inputs.file(artifact)
    inputs.files(libraries).withPathSensitivity(PathSensitivity.NAME_ONLY)
    doLast {
        ZipFile(artifact.get().asFile).use { zip ->
            val entries = zip.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toList()
            val names = entries.toHashSet()
            check(entries.size == names.size) { "Duplicate jar entries" }
            for (type in listOf("Version", "opengl/GL", "opengl/GLCapabilities", "glfw/GLFW", "nanovg/NanoVG",
                "openal/ALC", "input/Keyboard", "input/Mouse", "opengl/Display", "util/glu/GLU")) {
                check("org/lwjgl/$type.class" in names) { "Missing LWJGL class: $type" }
            }
            val obsolete = setOf("org/lwjgl/opengl/GLContext.class", "org/lwjgl/opengl/ContextCapabilities.class",
                "org/lwjgl/opengl/WindowsDisplay.class", "org/lwjgl/WindowsSysImplementation.class", "net/java/games/input/Controller.class")
            val binaries = setOf("dll", "dylib", "jnilib", "so")
            val natives = names.filter { it.substringAfterLast('.') in binaries }
            val stale = names.intersect(obsolete) + natives.filter { '/' !in it }
            check(stale.isEmpty()) { "Legacy runtime artifacts: $stale" }
            val extensions = binaries + setOf("class", "sha1")
            // A classifier can contain multiple binaries (e.g. both macOS GLFW variants).
            val jars = libraries.files
            check(jars.size == expected.size && jars.map { it.name }.toSet() == expected) { "Unexpected LWJGL artifacts: $jars" }
            val supplied = hashSetOf<String>()
            for (jar in jars) {
                ZipFile(jar).use { source ->
                    for (entry in source.entries().asSequence()) {
                        val name = entry.name
                        if (entry.isDirectory || name.startsWith("META-INF/versions/") || name.endsWith("module-info.class")) continue
                        if (name.substringAfterLast('.') !in extensions) continue
                        check(supplied.add(name) || name.endsWith(".sha1")) { "Conflicting LWJGL entry: $name" }
                        val packed = checkNotNull(zip.getEntry(name)) { "Missing $name from ${jar.name}" }
                        val bytes = source.getInputStream(entry).use { it.readBytes() }
                        check(zip.getInputStream(packed).use { it.readBytes().contentEquals(bytes) }) { "Mismatched $name from ${jar.name}" }
                    }
                }
            }
            val stray = natives.filter { "/org/lwjgl/" in it && it !in supplied }
            check(stray.isEmpty()) { "Unrecognized LWJGL natives: $stray" }
            for (notice in listOf("README", "glfw-license", "lwjgl2-license", "lwjgl3-license", "nanovg-license", "openal-soft-license")) {
                check("META-INF/licenses/platform/$notice.txt" in names) { "Missing license notice: $notice" }
            }
            for (target in platforms) {
                val prefix = target.substringBefore('-') + "/" + target.substringAfter('-', "x64") + "/org/lwjgl/"
                for (module in lwjglModules) {
                    val path = prefix + if (module == "lwjgl") "" else module.substringAfter('-') + "/"
                    check(natives.any { it.substringBeforeLast('/') + "/" == path }) {
                        "Missing $module natives for $target"
                    }
                }
            }
        }
    }
}

tasks.check { dependsOn(verifyPlatformJar) }

tasks.register<JavaExec>("platformSmoke") {
    group = "verification"
    description = "Runs the hidden-window OpenGL, input and OpenAL smoke test against the packaged client."
    dependsOn(verifyPlatformJar, tasks.testClasses)
    classpath(tasks.jar, sourceSets.test.get().output)
    mainClass = "org.lwjgl.input.PlatformSmoke"
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(8) }
    val sandbox = layout.buildDirectory.dir("platform-smoke").get().asFile
    workingDir = sandbox
    systemProperty("user.home", sandbox.absolutePath)
    systemProperty("java.io.tmpdir", sandbox.absolutePath)
    environment("ALSOFT_DRIVERS", "null")
    if (System.getProperty("os.name").startsWith("Mac")) jvmArgs("-XstartOnFirstThread")
    doFirst { sandbox.mkdirs() }
}

tasks.register<JavaExec>("runClient") {
    group = "application"
    description = "Builds the client and launches it on Java 8 from the run directory."
    classpath(tasks.jar)
    mainClass = "Start"
    workingDir = layout.projectDirectory.dir("run").asFile
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(8) }
    jvmArgs("-Xmx2G")
    if (System.getProperty("os.name").startsWith("Mac")) jvmArgs("-XstartOnFirstThread")
    doFirst { workingDir.mkdirs() }
}

tasks.test {
    javaLauncher = javaToolchains.launcherFor { languageVersion = JavaLanguageVersion.of(8) }
}
