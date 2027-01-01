import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.net.URI
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("org.polyfrost.mod")
    kotlin("jvm")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
    id("com.gradleup.shadow")
}

shadow {
    addShadowJarToAssembleLifecycle = false
}

val mcVersion = sc.current.version
val isOrnithe = sc.current.project.endsWith("-ornithe")

fun dep(name: String): String = polyfrost.prop("deps.$name")

fun optionalDep(name: String): String? = polyfrost.propOrNull("deps.$name")

sc.constants["sodium"] = optionalDep("sodium") != null
sc.constants["sodium_config"] = optionalDep("sodium") != null && sc.current.parsed >= "1.21.11"
sc.constants["iris"] = optionalDep("iris") != null
sc.constants["dh"] = optionalDep("distanthorizons") != null
sc.constants["zoomify"] = optionalDep("zoomify") != null
sc.constants["jade"] = optionalDep("jade") != null

// wWaypoints has no 1.8.9 release on Modrinth yet: a locally built wWaypoints 1.8.9 jar can be given with
// -Pdeps.wwaypoints.ornithe_file=<path> (or in ~/.gradle/gradle.properties) to compile the wWaypoints hooks on 1.8.9.
// Once a release exists, a deps.wwaypoints entry under ["1.8.9"] replaces it.
val wwaypointsOrnitheFile = if (isOrnithe) optionalDep("wwaypoints.ornithe_file")?.let(::file)?.takeIf { it.isFile } else null
sc.constants["wwaypoints"] = optionalDep("wwaypoints") != null || wwaypointsOrnitheFile != null

val fabricLanguageKotlinVersion = dep("fabric_language_kotlin")

val ktorModules = listOf(
    "io.ktor:ktor-client-core",
    "io.ktor:ktor-client-cio",
    "io.ktor:ktor-client-content-negotiation",
    "io.ktor:ktor-serialization-kotlinx-json",
).map { "$it:${dep("ktor")}" }

val flkProvidedModules = setOf(
    "org.jetbrains.kotlinx:kotlinx-serialization-core-jvm",
    "org.jetbrains.kotlinx:kotlinx-serialization-json-jvm",
    "org.jetbrains.kotlinx:kotlinx-serialization-cbor-jvm",
    "org.jetbrains.kotlinx:kotlinx-io-core-jvm",
    "org.jetbrains.kotlinx:kotlinx-io-bytestring-jvm",
)

polyfrost {
    oneconfig()
    mixinConstraints()
    api()
    lint {
        // system property names, not translation keys
        ignoreLangKeys("polyplus.featuredServers.file", "polyplus.cats", "polyplus.herobrine", "polyplus.joinInvite", "polyplus.launcher")
    }
    modJson {
        property("polycompose_version", dep("polycompose"))
        onlyOn("fabric") {
            depends("fabric-api", "*")
            entrypoint("voicechat", "org.polyfrost.polyplus.client.network.p2p.P2PVoicechatPlugin")
            field("suggests.controlify", "custom.polyplus:menu_api")
        }
        onlyOn("ornithe") {
            depends("osl-keybinds")
        }
    }
    publishing {
        displayName = "{version}"
        rawChangelog = true
        maven = true
        mavenArtifactId = "{id}"
        mavenVersion = "{version}+{mc}"
    }
}

repositories {
    exclusiveContent {
        forRepository { maven("https://maven.cloverclient.com/releases") { name = "CloverClientEos" } }
        filter { includeGroup("gg.sona") }
    }
    exclusiveContent {
        forRepository { maven("https://maven.maxhenkel.de/repository/public") { name = "MaxHenkel" } }
        filter {
            includeGroup("de.maxhenkel.voicechat")
            includeGroup("de.maxhenkel.rnnoise4j")
        }
    }
    exclusiveContent {
        forRepository { maven("https://us-central1-maven.pkg.dev/mw-lunarclient-maven-repo/public") { name = "LunarClient" } }
        filter { includeGroup("com.lunarclient") }
    }
}

val flkProvidedVersions: Map<String, String> = run {
    configurations.detachedConfiguration(
        dependencies.create("net.fabricmc:fabric-language-kotlin:$fabricLanguageKotlinVersion"),
    ).resolvedConfiguration.resolvedArtifacts
        .map { it.moduleVersion.id }
        .filter { "${it.group}:${it.name}" in flkProvidedModules }
        .associate { "${it.group}:${it.name}" to it.version }
        .also { resolved ->
            val missing = flkProvidedModules - resolved.keys
            check(missing.isEmpty()) {
                "fabric-language-kotlin $fabricLanguageKotlinVersion no longer ships $missing; " +
                    "drop them from flkProvidedModules so they get bundled again"
            }
        }
}

val flkCoroutinesVersion: String = configurations.detachedConfiguration(
    dependencies.create("net.fabricmc:fabric-language-kotlin:$fabricLanguageKotlinVersion"),
).resolvedConfiguration.resolvedArtifacts
    .map { it.moduleVersion.id }
    .single { it.group == "org.jetbrains.kotlinx" && it.name == "kotlinx-coroutines-core-jvm" }
    .version

configurations.configureEach {
    resolutionStrategy.eachDependency {
        flkProvidedVersions["${requested.group}:${requested.name}"]?.let { useVersion(it) }
        // OneConfig 1.2.0 for 26.2 declares a snapshot that Sonatype has since purged; the
        // release build targets the same game range. PolyPlus never touches this API directly.
        if (requested.group == "net.kyori" && requested.name == "adventure-platform-fabric" && requested.version == "7.0.0-SNAPSHOT") {
            useVersion("7.0.0")
        }
    }
}

if (isOrnithe) {
    sourceSets.main {
        val excluded = listOf(
            "**/client/network/p2p/P2PVoicechatPlugin.kt",
            "**/mixin/client/MixinGameNarrator.java",
            "**/mixin/client/access/HolderReferenceInvoker.java",
            "**/mixin/client/MixinGuiMessage.java",
            "**/mixin/client/MixinSoundEngineExecutor.java",
            "**/client/network/p2p/EosVoicechat*.kt",
            "**/mixin/compat/animatium/**",
            "**/mixin/compat/essential/**",
            "**/mixin/compat/euphoria/**",
            "**/mixin/compat/mountopacity/**",
            "**/mixin/compat/polytone/**",
            "**/mixin/compat/sodium/**",
            "**/mixin/compat/voicechat/**",
            "**/mixin/compat/waveycapes/**",
        )
        java.exclude(excluded)
        kotlin.exclude(excluded)
    }
}

// compat for mods that have no build for this version
val missingCompat = buildList {
    if (optionalDep("iris") == null) add("**/compat/iris/**")
    if (optionalDep("sodium") == null) add("**/mixin/compat/sodium/**")
    if (optionalDep("wwaypoints") == null && wwaypointsOrnitheFile == null) add("**/mixin/compat/wwaypoints/**")
}
if (missingCompat.isNotEmpty()) {
    sourceSets.main {
        java.exclude(missingCompat)
        kotlin.exclude(missingCompat)
    }
}

sourceSets.main {
    kotlin.exclude(if (isOrnithe) "**/client/party/LwjglRenderTap.kt" else "**/client/party/FfmRenderTap.kt")
}

val sentryRelocatedPackage = "org.polyfrost.polyplus.libs.sentry"

val sentryShade: Configuration = configurations.create("sentryShade") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false // io.sentry:sentry has zero runtime dependencies
}

val relocateSentry = tasks.register<ShadowJar>("relocateSentry") {
    group = "build"
    description = "Relocates io.sentry into $sentryRelocatedPackage"

    configurations = listOf(sentryShade)
    relocate("io.sentry", sentryRelocatedPackage)

    exclude(
        "META-INF/native-image/**",
        "META-INF/INDEX.LIST",
        "META-INF/*.SF",
        "META-INF/*.DSA",
        "META-INF/*.RSA",
        "module-info.class",
    )

    archiveBaseName = "sentry-relocated"
    archiveVersion = ""
    archiveClassifier = ""
    destinationDirectory = layout.buildDirectory.dir("relocated")

    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

val ktorRelocatedPackage = "org.polyfrost.polyplus.libs.ktor"
val coroutinesRelocatedPackage = "org.polyfrost.polyplus.libs.coroutines"

val ktorShade: Configuration = configurations.create("ktorShade") {
    isCanBeConsumed = false
    isCanBeResolved = true
    exclude(group = "org.jetbrains.kotlin")
    exclude(group = "org.slf4j")
    for (module in flkProvidedModules) {
        val (group, name) = module.split(":")
        exclude(group = group, module = name)
    }
}

// Ktor gets its own coroutines copy because another mod can ship an older, unrelocated
// kotlinx.coroutines that wins over FLK's. PolyPlus code keeps FLK's coroutines so it can
// still hand flows and scopes to Compose.
val relocateKtor = tasks.register<ShadowJar>("relocateKtor") {
    group = "build"
    description = "Relocates io.ktor into $ktorRelocatedPackage and its kotlinx.coroutines into $coroutinesRelocatedPackage"

    configurations = listOf(ktorShade)
    relocate("io.ktor", ktorRelocatedPackage)
    relocate("kotlinx.coroutines", coroutinesRelocatedPackage)
    relocate("_COROUTINE", "$coroutinesRelocatedPackage._COROUTINE")
    mergeServiceFiles()
    // Shadow drops duplicates by default, before its transformers can process them
    filesMatching(listOf("META-INF/services/**", "**/*.kotlin_module")) { duplicatesStrategy = DuplicatesStrategy.INCLUDE }

    exclude(
        "META-INF/versions/9/module-info.class",
        "META-INF/INDEX.LIST",
        "META-INF/*.SF",
        "META-INF/*.DSA",
        "META-INF/*.RSA",
        "META-INF/com.android.tools/**",
        "META-INF/proguard/**",
        "DebugProbesKt.bin",
        "org/intellij/**",
        "org/jetbrains/annotations/**",
        "module-info.class",
    )

    archiveBaseName = "ktor-relocated"
    archiveVersion = ""
    archiveClassifier = ""
    destinationDirectory = layout.buildDirectory.dir("relocated")

    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

val serializationRelocatedPackage = "org.polyfrost.polyplus.libs.serialization"

val serializationShade: Configuration = configurations.create("serializationShade") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
}

val mainClassesDirs = sourceSets.main.get().output.classesDirs

val relocateSerialization = tasks.register<ShadowJar>("relocateSerialization") {
    group = "build"
    description = "Relocates kotlinx.serialization in PolyPlus and its Ktor into $serializationRelocatedPackage"

    configurations = listOf(serializationShade)
    from(mainClassesDirs) { include("**/*.class") }
    from(zipTree(relocateKtor.flatMap { it.archiveFile }))
    relocate("kotlinx.serialization", serializationRelocatedPackage)
    filesMatching("**/*.kotlin_module") { duplicatesStrategy = DuplicatesStrategy.INCLUDE }

    exclude(
        "META-INF/MANIFEST.MF",
        "META-INF/versions/9/module-info.class",
        "META-INF/com.android.tools/**",
        "META-INF/proguard/**",
        "module-info.class",
    )

    archiveBaseName = "serialization-relocated"
    archiveVersion = ""
    archiveClassifier = ""
    destinationDirectory = layout.buildDirectory.dir("relocated")

    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks.jar {
    val mainClassesDirs = mainClassesDirs // required for configuration cache
    exclude { it.name.endsWith(".class") && mainClassesDirs.any { dir -> it.file.startsWith(dir) } }
    for (relocated in listOf(relocateSentry, relocateSerialization)) {
        from(zipTree(relocated.flatMap { it.archiveFile })) {
            exclude("META-INF/MANIFEST.MF")
        }
    }
}

dependencies {
    if (isOrnithe) {
        modImplementation("net.ornithemc.osl-gen2:core:${dep("osl_core")}")
        modImplementation("net.ornithemc.osl-gen2:keybinds:${dep("osl_keybinds")}")
        include(implementation("org.joml:joml:1.10.8")!!)
        compileOnly("org.embeddedt.celeritas:celeritas-common:2.5.0-pre.1") { isTransitive = false }
    } else {
        modCompileOnly("de.maxhenkel.voicechat:voicechat-api:2.6.20") { isTransitive = false }
    }

    annotationProcessor("io.github.llamalad7:mixinextras-common:${dep("mixinextras")}")
    "com.github.bawnorton.mixinsquared:mixinsquared-fabric:${dep("mixin_squared")}".let {
        annotationProcessor(it)
        implementation(include(it)!!)
    }

    optionalDep("sodium")?.let {
        modCompileOnly("maven.modrinth:sodium:$it") { isTransitive = false }
    }

    optionalDep("wwaypoints")?.let {
        modCompileOnly("maven.modrinth:wwaypoints:$it") { isTransitive = false }
    }
    wwaypointsOrnitheFile?.let { modCompileOnly(files(it)) }

    optionalDep("soundfix")?.let {
        modCompileOnly("maven.modrinth:soundfix:$it") { isTransitive = false }
    }

    optionalDep("iris")?.let {
        modCompileOnly("maven.modrinth:iris:$it") { isTransitive = false }
    }

    optionalDep("cera")?.let {
        modCompileOnly("maven.modrinth:cera:$it") { isTransitive = false }
    }

    optionalDep("argentum")?.let {
        modCompileOnly("maven.modrinth:argentum:$it") { isTransitive = false }
    }

    optionalDep("distanthorizons")?.let {
        modCompileOnly("maven.modrinth:distanthorizons:$it") { isTransitive = false }
    }

    optionalDep("polynametag")?.let {
        val polynametagMcVersion = optionalDep("polynametag_mc") ?: mcVersion
        modCompileOnly("org.polyfrost:polynametag-$polynametagMcVersion:$it") { isTransitive = false }
    }

    optionalDep("zoomify")?.let {
        modCompileOnly("maven.modrinth:zoomify:$it") { isTransitive = false }
        modCompileOnly("maven.modrinth:yacl:${dep("yacl")}") { isTransitive = false }
    }

    optionalDep("jade")?.let {
        modCompileOnly("maven.modrinth:jade:$it") { isTransitive = false }
    }

    optionalDep("o_itemphysiclite")?.let {
        modCompileOnly("maven.modrinth:ornitheitemphysiclite:$it") { isTransitive = false }
        compileOnly("net.ornithemc.osl-gen2:config:${dep("osl_config")}") { isTransitive = false }
    }

    compileOnly("maven.modrinth:debugify:26.2.0.0") { isTransitive = false }

    compileOnly("com.nikoverflow:exploit-preventer-api:1.0.0")

    modCompileOnly("dev.deftu:bettercloaks-api-${sc.current.project}:${dep("bettercloaks_api")}") { isTransitive = false }

    modImplementation("org.polyfrost:polycompose-${sc.current.project}:${dep("polycompose")}") {
        exclude(group = "net.fabricmc", module = "fabric-language-kotlin")
    }

    sentryShade("io.sentry:sentry:${dep("sentry")}")
    implementation(files(relocateSentry.flatMap { it.archiveFile }))
    for (module in ktorModules) ktorShade(module)
    implementation(files(relocateKtor.flatMap { it.archiveFile }))
    for (module in listOf("kotlinx-serialization-core-jvm", "kotlinx-serialization-json-jvm")) {
        serializationShade("org.jetbrains.kotlinx:$module:${flkProvidedVersions.getValue("org.jetbrains.kotlinx:$module")}")
    }
    compileOnly("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:$flkCoroutinesVersion")
    for ((module, version) in flkProvidedVersions) {
        compileOnly("$module:$version")
        testCompileOnly("$module:$version")
    }

    implementation(include("org.polyfrost:plusrenderer:${dep("plusrenderer")}")!!)
    implementation(include("org.polyfrost:MediaSession:${dep("mediasession")}") { isTransitive = false })
    implementation(include("gg.sona:EpicOnlineServices-jvm:3.0.0") { isTransitive = false })
    implementation(include("io.github.jaredmdobson:concentus:1.0.2")!!)
    implementation(include("de.maxhenkel.rnnoise4j:rnnoise4j:2.1.3") { isTransitive = false })
    implementation(include("fr.delthas:javamp3:1.0.1") { isTransitive = false })

    testImplementation("com.lunarclient:apollo-protos:0.2.7")
    testImplementation("com.google.protobuf:protobuf-java-util:3.25.0")
}

abstract class KotlinCompileLimit : BuildService<BuildServiceParameters.None>

val kotlinInGradle = providers.gradleProperty("kotlin.compiler.execution.strategy").orNull == "in-process"

val kotlinCompileLimit = gradle.sharedServices.registerIfAbsent("kotlinCompileLimit", KotlinCompileLimit::class) {
    // each compile keeps up to 1.5 GB alive, and three at their peak fill the 5 GB heap when Kotlin runs inside Gradle.
    // Kotlin's own daemon has 8 GB
    maxParallelUsages = if (kotlinInGradle) 2 else 4
}

tasks.withType<KotlinCompile>().configureEach {
    usesService(kotlinCompileLimit)
}

val modOutputGroup = listOf(sourceSets.main.get(), sourceSets["api"])
    .map { files(it.output.classesDirs, it.output.resourcesDir) }
    .flatten()
    .joinToString(File.pathSeparator) { it.absolutePath }

// the Kotlin stdlib joins the mod's group so the early language adapter can load it on obfuscated nodes too
loom.mods.configureEach {
    modFiles.from(configurations.runtimeClasspath.map { files -> files.filter { it.name.startsWith("kotlin-stdlib") } })
}

loom.runConfigs.configureEach {
    jvmArguments.add("-Dpolyplus.badge.debug=true")
}

tasks.test {
    // Loom only passes the groups above to its run configs
    val groups = configurations.testRuntimeClasspath.map { files ->
        val stdlib = files.filter { it.name.startsWith("kotlin-stdlib") }.map { it.absolutePath }
        (listOf(modOutputGroup) + stdlib).joinToString(File.pathSeparator)
    }
    jvmArgumentProviders.add(CommandLineArgumentProvider { listOf("-Dfabric.classPathGroups=${groups.get()}") })
}

// The mod order lives in DataStorageV2 so new pack mods need no PolyPlus release; this copy is the offline fallback
val downloadModOrder = tasks.register("downloadModOrder") {
    val output = layout.buildDirectory.dir("generated/modOrder")
    outputs.dir(output)
    outputs.upToDateWhen { false }
    doLast {
        val file = output.get().file("assets/polyplus/mod-order").asFile
        runCatching {
            val connection = URI("https://data-v2.polyfrost.org/oneclient/mod-order.txt").toURL().openConnection()
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.getInputStream().use { it.readBytes().decodeToString() }
                .also { text ->
                    val ids = text.lines().map(String::trim).filter(String::isNotEmpty)
                    check(ids.isNotEmpty() && ids.all(Regex("[A-Za-z0-9_.:/-]+")::matches)) { "DataStorageV2 returned a bad mod order" }
                }
        }.onSuccess {
            file.parentFile.mkdirs()
            file.writeText(it)
        }.onFailure {
            if (!file.isFile) throw GradleException("Could not download the mod order", it)
            logger.warn("Could not download the mod order, reusing the last one: {}", it.message)
        }
    }
}

tasks.processResources {
    from(downloadModOrder)
    val oldEffects = sc.eval(mcVersion, "< 1.21.4")
    val shaders = "assets/polyplus/shaders"
    includeEmptyDirs = false
    if (oldEffects) {
        exclude("assets/polyplus/post_effect/**")
    } else {
        exclude("$shaders/effect/**")
    }
    if (sc.eval(mcVersion, ">= 1.21.10")) exclude("$shaders/core/lobby_entity.*")
    if (isOrnithe) {
        exclude("$shaders/core/**", "$shaders/effect/core/**", "$shaders/effect/lobby_chain*.json", "assets/polyplus/lobby/scenes/**")
    } else {
        exclude("$shaders/legacy/**", "assets/polyplus/lobby/scenes_legacy/**", "assets/minecraft/font/default.json")
    }
    filesMatching(listOf("$shaders/**/*.fsh", "$shaders/**/*.vsh")) {
        var inactive = false
        filter { line ->
            val trimmed = line.trimStart()
            val block = inactive || trimmed.startsWith("/*")
            if (block) inactive = "*/" !in if (inactive) line else trimmed.drop(2)
            line.takeUnless { block || trimmed.startsWith("//") }
        }
    }
    if (oldEffects) {
        filesMatching(listOf("$shaders/effect/lobby_chain*.json", "$shaders/legacy/lobby_chain*.json")) { path = "$shaders/post/$name" }
        filesMatching("$shaders/effect/core/*") { path = "$shaders/core/$name" }
        filesMatching(listOf("$shaders/effect/program/*", "$shaders/post/*")) { path = "assets/minecraft/shaders/program/polyplus_$name" }
    }
}

tasks.matching { it.name == "createMinecraftArtifacts" }.configureEach {
    dependsOn("stonecutterGenerate")
}
