@file:Suppress("UnstableApiUsage")

import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import dev.detekt.gradle.Detekt
import dev.kikugie.loomx.LoomCompatDependencyExtension
import dev.kikugie.loomx.LoomCompatProjectExtension
import dev.kikugie.stonecutter.build.StonecutterBuildExtension
import net.fabricmc.loom.api.LoomGradleExtensionAPI
import net.fabricmc.loom.task.NestJarsAction
import net.ltgt.gradle.errorprone.errorprone
import net.ornithemc.ploceus.api.PloceusGradleExtensionApi
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import org.gradle.kotlin.dsl.getByName
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.net.URI

plugins {
    java
    `maven-publish`
    kotlin("jvm")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
    id("com.gradleup.shadow")
    id("dev.kikugie.loom-back-compat")
    id("net.fabricmc.fabric-loom-remap") version "1.19-SNAPSHOT" apply false
    id("ploceus") version "1.17.4" apply false
    id("me.modmuss50.mod-publish-plugin")
    id("dev.detekt") version "2.0.0-alpha.6"
    id("net.ltgt.errorprone") version "5.1.1"
    checkstyle
}

shadow {
    addShadowJarToAssembleLifecycle = false
}

val stonecutter = extensions.getByName("stonecutter") as StonecutterBuildExtension
val loomx = extensions.getByType<LoomCompatProjectExtension>()
val mcVersion = stonecutter.current.version
val isOrnithe = mcVersion == "1.8.9"
val loader = if (isOrnithe) "ornithe" else "fabric"
val ploceus = if (isOrnithe) {
    pluginManager.apply("net.fabricmc.fabric-loom-remap")
    pluginManager.apply("ploceus")

    configurations.configureEach {
        exclude(group = "org.lwjgl.lwjgl")
    }

    extensions.getByType<PloceusGradleExtensionApi>().apply {
        setIntermediaryGeneration(2)
    }
} else {
    null
}

stonecutter.properties.tags(mcVersion, loader)

fun optionalProperty(vararg names: String): String? =
    names.firstNotNullOfOrNull { name -> findProperty(name)?.toString()?.takeIf { it.isNotBlank() } }

val minecraftPredicate = property("mod.mc_compat") as String

// wWaypoints has no 1.8.9 release on Modrinth yet: a locally built wWaypoints 1.8.9 jar can be given with
// -Pdeps.wwaypoints.ornithe_file=<path> (or in ~/.gradle/gradle.properties) to compile the wWaypoints hooks on 1.8.9.
// Once a release exists, a deps.wwaypoints entry under ["1.8.9"] replaces it.
val wwaypointsOrnitheFile = if (isOrnithe) optionalProperty("deps.wwaypoints.ornithe_file")?.let(::file)?.takeIf { it.isFile } else null

stonecutter constants {
    put("sodium", optionalProperty("deps.sodium") != null)
    put("sodium_config", optionalProperty("deps.sodium") != null && stonecutter.current.parsed >= "1.21.11")
    put("wwaypoints", optionalProperty("deps.wwaypoints") != null || wwaypointsOrnitheFile != null)
    put("iris", optionalProperty("deps.iris") != null)
    put("dh", optionalProperty("deps.distanthorizons") != null)
    put("zoomify", optionalProperty("deps.zoomify") != null)
    put("jade", optionalProperty("deps.jade") != null)
}

val fabricLoaderVersion = property("deps.fabric_loader") as String
val fabricLanguageKotlinVersion = property("deps.fabric_language_kotlin") as String
val kotlinVersion = property("deps.kotlin") as String
val ktorVersion = property("deps.ktor") as String
val sentryVersion = property("deps.sentry") as String
val mixinExtrasVersion = property("deps.mixin_extras") as String
val mixinSquaredVersion = property("deps.mixin_squared") as String
val junitVersion = property("deps.junit") as String

val ktorModules = listOf(
    "io.ktor:ktor-client-core",
    "io.ktor:ktor-client-cio",
    "io.ktor:ktor-client-content-negotiation",
    "io.ktor:ktor-serialization-kotlinx-json"
).map { "$it:$ktorVersion" }

val flkProvidedModules = setOf(
    "org.jetbrains.kotlinx:kotlinx-serialization-core-jvm",
    "org.jetbrains.kotlinx:kotlinx-serialization-json-jvm",
    "org.jetbrains.kotlinx:kotlinx-serialization-cbor-jvm",
    "org.jetbrains.kotlinx:kotlinx-io-core-jvm",
    "org.jetbrains.kotlinx:kotlinx-io-bytestring-jvm",
)

group = property("mod.group") as String
val testerBuild = (optionalProperty("polyplus.tester") ?: System.getenv("POLYPLUS_TESTER"))?.trim().equals("true", ignoreCase = true)
version = "${property("mod.version")}+${stonecutter.current.version}${if (testerBuild) "-tester" else ""}"
base.archivesName = property("mod.id") as String
val oneconfigVersion = property("deps.oneconfig") as String
val polycomposeVersion = property("deps.polycompose") as String

repositories {
    if (isOrnithe) {
        exclusiveContent {
            forRepository { mavenCentral() }
            filter { includeGroup("org.lwjgl") }
        }
    }
    fun strictMaven(url: String, alias: String, vararg groups: String) = exclusiveContent {
        forRepository { maven(url) { name = alias } }
        filter { groups.forEach(::includeGroup) }
    }

    mavenCentral()
    google()
    maven("https://repo.polyfrost.org/releases")
    maven("https://repo.polyfrost.org/snapshots")
    maven("https://redirector.kotlinlang.org/maven/compose-dev") {
        content { includeGroupAndSubgroups("org.jetbrains") }
    }
    maven("https://maven.cloverclient.com/releases")
    maven("https://jitpack.io") {
        content { includeGroupAndSubgroups("com.github") }
    }
    maven("https://maven.fabricmc.net/") {
        content { includeGroupAndSubgroups("net.fabricmc") }
    }
    maven("https://central.sonatype.com/repository/maven-snapshots") {
        content { includeGroup("net.kyori") }
    }
    strictMaven("https://maven.terraformersmc.com/releases/", "TerraformersMC", "com.terraformersmc")
    strictMaven("https://api.modrinth.com/maven", "Modrinth", "maven.modrinth")
    strictMaven("https://www.cursemaven.com", "CurseForge", "curse.maven")
    strictMaven("https://maven.bawnorton.com/releases", "Bawnorton", "com.github.bawnorton.mixinsquared")
    strictMaven("https://maven.maxhenkel.de/repository/public", "MaxHenkel", "de.maxhenkel.voicechat", "de.maxhenkel.rnnoise4j")
    strictMaven("https://maven.taumc.org/releases", "TauMC", "org.embeddedt.celeritas")
    strictMaven("https://us-central1-maven.pkg.dev/mw-lunarclient-maven-repo/public", "LunarClient", "com.lunarclient")
    mavenLocal()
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

configurations.all {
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
    if (optionalProperty("deps.iris") == null) add("**/compat/iris/**")
    if (optionalProperty("deps.sodium") == null) add("**/mixin/compat/sodium/**")
    if (optionalProperty("deps.wwaypoints") == null && wwaypointsOrnitheFile == null) add("**/mixin/compat/wwaypoints/**")
}
if (missingCompat.isNotEmpty()) {
    sourceSets.main {
        java.exclude(missingCompat)
        kotlin.exclude(missingCompat)
    }
}

val javaVersion = when {
    isOrnithe || stonecutter.current.parsed >= "26.1" -> 25
    else -> 21
}

sourceSets.main {
    java.exclude(if (isOrnithe) "**/client/party/LwjglRenderTap.java" else "**/client/party/FfmRenderTap.java")
}

configure<KotlinJvmExtension> {
    jvmToolchain(javaVersion)
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.toVersion(javaVersion)
    targetCompatibility = JavaVersion.toVersion(javaVersion)

    toolchain {
        vendor = JvmVendorSpec.ADOPTIUM
        languageVersion = JavaLanguageVersion.of(javaVersion)
    }
}

val loomExt = extensions.getByName<LoomGradleExtensionAPI>("loom")

val sentryRelocatedPackage = "org.polyfrost.polyplus.libs.sentry"

val sentryShade: Configuration by configurations.creating {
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

val ktorShade: Configuration by configurations.creating {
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

val serializationShade: Configuration by configurations.creating {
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
    minecraft("com.mojang:minecraft:$mcVersion")

    if (isOrnithe) {
        mappings(ploceus!!.featherMappings(property("feather_build") as String))
        testCompileOnly("net.ornithemc.osl-gen2:entrypoints:${property("deps.osl_entrypoints")}")
        modImplementation("net.ornithemc.osl-gen2:core:${property("deps.osl_core")}")
        modImplementation("net.ornithemc.osl-gen2:keybinds:${property("deps.osl_keybinds")}")
        include(implementation("org.joml:joml:1.10.8")!!)
        compileOnly("org.embeddedt.celeritas:celeritas-common:2.5.0-pre.1") { isTransitive = false }
    } else {
        dependencies.extensions.getByType<LoomCompatDependencyExtension>().applyMojangMappings()
    }

    implementation("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")
    annotationProcessor("io.github.llamalad7:mixinextras-common:$mixinExtrasVersion")
    "com.github.bawnorton.mixinsquared:mixinsquared-fabric:$mixinSquaredVersion".let {
        annotationProcessor(it)
        implementation(include(it)!!)
    }

    if (!isOrnithe) {
        modImplementation("net.fabricmc.fabric-api:fabric-api:${property("deps.fabric_api")}")
        modCompileOnly("de.maxhenkel.voicechat:voicechat-api:2.6.20") { isTransitive = false }
    }
    modImplementation("net.fabricmc:fabric-loader:$fabricLoaderVersion")
    // This is a library, not a traditional mod. It must not use modRuntimeOnly,
    // or it does not get properly loaded into the test environment on 1.21.x.
    runtimeOnly("net.fabricmc:fabric-language-kotlin:$fabricLanguageKotlinVersion")

    optionalProperty("deps.sodium")?.let {
        modCompileOnly("maven.modrinth:sodium:$it") { isTransitive = false }
    }

    optionalProperty("deps.wwaypoints")?.let {
        modCompileOnly("maven.modrinth:wwaypoints:$it") { isTransitive = false }
    }
    wwaypointsOrnitheFile?.let { modCompileOnly(files(it)) }

    optionalProperty("deps.soundfix")?.let {
        modCompileOnly("maven.modrinth:soundfix:$it") { isTransitive = false }
    }

    optionalProperty("deps.iris")?.let {
        modCompileOnly("maven.modrinth:iris:$it") { isTransitive = false }
    }

    optionalProperty("deps.cera")?.let {
        modCompileOnly("maven.modrinth:cera:$it") { isTransitive = false }
    }

    optionalProperty("deps.argentum")?.let {
        modCompileOnly("maven.modrinth:argentum:$it") { isTransitive = false }
    }

    optionalProperty("deps.distanthorizons")?.let {
        modCompileOnly("maven.modrinth:distanthorizons:$it") { isTransitive = false }
    }

    optionalProperty("deps.polynametag")?.let {
        val polynametagMcVersion = optionalProperty("deps.polynametag_mc") ?: mcVersion
        modCompileOnly("org.polyfrost:polynametag-$polynametagMcVersion:$it") { isTransitive = false }
    }

    optionalProperty("deps.zoomify")?.let {
        modCompileOnly("maven.modrinth:zoomify:$it") { isTransitive = false }
        modCompileOnly("maven.modrinth:yacl:${property("deps.yacl")}") { isTransitive = false }
    }

    optionalProperty("deps.jade")?.let {
        modCompileOnly("maven.modrinth:jade:$it") { isTransitive = false }
    }

    optionalProperty("deps.o_itemphysiclite")?.let {
        modCompileOnly("maven.modrinth:ornitheitemphysiclite:$it") { isTransitive = false }
        compileOnly("net.ornithemc.osl-gen2:config:${property("deps.osl_config")}") { isTransitive = false }
    }

    compileOnly("maven.modrinth:debugify:26.2.0.0") { isTransitive = false }

    compileOnly("com.nikoverflow:exploit-preventer-api:1.0.0")

    modImplementation("org.polyfrost.oneconfig:$mcVersion-$loader:$oneconfigVersion") {
        // Loom strips the nested Kotlin jars from a remapped copy, so the plain copy above must stay the only candidate
        exclude(group = "net.fabricmc", module = "fabric-language-kotlin")
    }
    modImplementation("org.polyfrost:polycompose-$mcVersion-$loader:$polycomposeVersion") {
        exclude(group = "net.fabricmc", module = "fabric-language-kotlin")
    }

    sentryShade("io.sentry:sentry:$sentryVersion")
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

    implementation(include("org.polyfrost:plusrenderer:${property("deps.plusrenderer")}")!!)
    implementation(include("org.polyfrost:MediaSession:${property("deps.mediasession")}") { isTransitive = false })
    implementation(include("gg.sona:eos:2.2.0")!!)
    implementation(include("io.github.jaredmdobson:concentus:1.0.2")!!)
    implementation(include("de.maxhenkel.rnnoise4j:rnnoise4j:2.1.3") { isTransitive = false })
    implementation(include("fr.delthas:javamp3:1.0.1") { isTransitive = false })

    implementation(include("com.moulberry:mixinconstraints:1.1.0")!!)

    testImplementation("org.junit.jupiter:junit-jupiter:$junitVersion")
    testImplementation("net.fabricmc:fabric-loader-junit:$fabricLoaderVersion")
    testImplementation("com.lunarclient:apollo-protos:0.2.7")
    testImplementation("com.google.protobuf:protobuf-java-util:3.25.0")

    errorprone("com.google.errorprone:error_prone_core:${property("deps.errorprone")}")
}

tasks.withType<JavaCompile>().configureEach {
    options.errorprone {
        disableAllChecks = true
        error("UnnecessarilyFullyQualified")
    }
    val sourceSetName = sourceSets.find { it.compileJavaTaskName == name }!!.name
    finalizedBy("checkstyle${sourceSetName.capitalize()}")
}

abstract class KotlinCompileLimit : BuildService<BuildServiceParameters.None>

val kotlinCompileLimit = gradle.sharedServices.registerIfAbsent("kotlinCompileLimit", KotlinCompileLimit::class) {
    maxParallelUsages = 3
}

tasks.withType<KotlinCompile>().configureEach {
    usesService(kotlinCompileLimit)
}

// the enabled Detekt rules need type resolution, which only the per-compilation tasks have
tasks.named<Detekt>("detekt") {
    enabled = false
    dependsOn(tasks.withType<Detekt>().matching { it.name != "detekt" && !it.name.endsWith("SourceSet") })
}

loomExt.uncompressNestedJars = true

val modId = property("mod.id") as String
loomExt.mixin {
    defaultRefmapName.set("mixins.$modId.refmap.json")
}

loomExt.decompilerOptions.named("vineflower") {
    options.put("mark-corresponding-synthetics", "1") // Adds names to lambdas - useful for mixins
}

val modOutputGroup = sourceSets.main.get().output
    .let { files(it.classesDirs, it.resourcesDir) }
    .joinToString(File.pathSeparator) { it.absolutePath }

loomExt.runs.configureEach {
    ideConfigGenerated(true)
    // Shares the run directory between modern versions; 1.8.9 rewrites options.txt in a format they can't read
    runDir(if (isOrnithe) "../../run/ornithe" else "../../run")
    vmArg("-Dpolyplus.badge.debug=true")
    vmArg("-Dfabric.classPathGroups=$modOutputGroup")
}
loomExt.runs.named("client") {
    client()
    if (isOrnithe && System.getProperty("os.name").startsWith("Mac")) vmArg("-XstartOnFirstThread")
}

tasks.test {
    useJUnitPlatform()
    systemProperty("fabric.classPathGroups", modOutputGroup)
    testLogging {
        showStackTraces = true
        exceptionFormat = TestExceptionFormat.FULL
    }
}

val generateTesterFlag = tasks.register("generateTesterFlag") {
    val testerBuild = testerBuild // required for configuration cache
    val output = layout.buildDirectory.file("generated/tester/polyplus-tester.properties")
    inputs.property("tester", testerBuild)
    outputs.file(output)
    doLast {
        output.get().asFile.apply {
            parentFile.mkdirs()
            writeText("tester=$testerBuild\n")
        }
    }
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

tasks.withType<ProcessResources>().configureEach {
    val generateTesterFlag = generateTesterFlag // required for configuration cache
    val downloadModOrder = downloadModOrder // required for configuration cache
    val isOrnithe = isOrnithe // required for configuration cache

    from(generateTesterFlag)
    from(downloadModOrder)
    val oldEffects = stonecutter.eval(mcVersion, "< 1.21.4")
    val shaders = "assets/polyplus/shaders"
    includeEmptyDirs = false
    if (oldEffects) {
        exclude("assets/polyplus/post_effect/**")
    } else {
        exclude("$shaders/effect/**")
    }
    if (stonecutter.eval(mcVersion, ">= 1.21.10")) exclude("$shaders/core/lobby_entity.*")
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
    val modId = modId // required for configuration cache
    val modName = project.property("mod.name") as String
    val modVersion = project.property("mod.version") as String
    val minecraftPredicate = minecraftPredicate // required for configuration cache
    val oneconfigVersion = oneconfigVersion // required for configuration cache
    val polycomposeVersion = polycomposeVersion
    inputs.property("modId", modId)
    inputs.property("modName", modName)
    inputs.property("modVersion", modVersion)
    inputs.property("minorMcVersion", minecraftPredicate)
    inputs.property("oneconfigVersion", oneconfigVersion)
    inputs.property("polycomposeVersion", polycomposeVersion)
    filesMatching("fabric.mod.json") {
        if (isOrnithe) filter { line ->
            line.replace("\"fabric-api\": \"*\"", "\"osl-keybinds\": \"*\"")
                .replace("\"java\": \">=21\"", "\"java\": \">=25\"")
                .replace("\"controlify\": \"*\"", "")
                .replace("\"polyplus:menu_api\": 1,", "")
        }
        expand(
            mapOf(
                "mod_id" to modId,
                "mod_name" to modName,
                "mod_version" to modVersion,
                "mod_description" to "Various expansions for the OneClient 'modpack'",
                "minor_mc_version" to minecraftPredicate,
                "oneconfig_version" to oneconfigVersion,
                "polycompose_version" to polycomposeVersion,
            ),
        )
    }
    filesMatching("mixins.*.json") {
        expand("id" to modId)
    }
}

tasks.named<Jar>("sourcesJar") {
    exclude("**/*.png")
    exclude("assets/**")
    exclude("natives/**")
}

tasks.matching { it.name == "createMinecraftArtifacts" }.configureEach {
    dependsOn("stonecutterGenerate")
}

tasks.register<Copy>("buildAndCollect") {
    group = "build"
    description = "Builds mod jars and copies results to `build/libs/{mod version}/`"

    inputs.property("version", project.property("mod.version"))
    from(loomx.modJar.flatMap { it.archiveFile }, loomx.modSourcesJar.flatMap { it.archiveFile })
    into(rootProject.layout.buildDirectory.dir("libs/${project.property("mod.version")}"))
}

val modVersion = property("mod.version") as String

// these intentionally support multiple different properties, do not remove
val modrinthId = optionalProperty("oneconfig.publish.modrinth", "publish.modrinth")
val modrinthToken = optionalProperty("oneconfig.publish.modrinth.token", "publish.modrinth.token", "modrinth.token")
val curseforgeId = optionalProperty("oneconfig.publish.curseforge", "publish.curseforge")
val curseforgeToken = optionalProperty("oneconfig.publish.curseforge.token", "publish.curseforge.token", "curseforge.token")

val minecraftVersion = (property("mod.mc_releases") as String).split(",").map { it.trim() }
val changelogFile = rootProject.file("CHANGELOG.md")

fun currentChangelogSection(): String? {
    if (!changelogFile.exists()) return null
    val headingPattern = Regex("^##\\s+\\[?v?" + Regex.escape(modVersion) + "]?(\\s.*)?$")
    val lines = changelogFile.readLines()
    val start = lines.indexOfFirst { headingPattern.matches(it.trimEnd()) }
    if (start < 0) return null
    val end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("## ") } ?: lines.size
    val section = lines.subList(start + 1, end)
    if (section.none { it.isNotBlank() && !it.trimStart().startsWith("#") }) return null
    return section.joinToString("\n").trim()
}

val validateChangelog = tasks.register("validateChangelog") {
    description = "Validates that the changelog is written for the current version."
    val currentSection = currentChangelogSection()
    doLast {
        if (currentSection == null) {
            throw GradleException("Changelog for version $modVersion not found.")
        }
    }
}

tasks.matching { it.name == "publishMods" || it.name == "publishModrinth" || it.name == "publishCurseforge" }.configureEach {
    dependsOn(validateChangelog)
}

tasks.matching { it.name.startsWith("publish") }.configureEach {
    val testerBuild = testerBuild // required for configuration cache
    doFirst {
        if (testerBuild) throw GradleException("Tester builds must never be published.")
    }
}

publishMods {
    file = loomx.modJar.flatMap { it.archiveFile }

    displayName = modVersion
    version = "v$modVersion"
    changelog = providers.provider { currentChangelogSection() ?: throw GradleException("Changelog for version $modVersion not found.") }
    type = STABLE

    modLoaders.add(loader)

    dryRun = modrinthId == null || modrinthToken == null || (curseforgeId != null && curseforgeToken == null)

    if (modrinthId != null) {
        modrinth {
            projectId = modrinthId
            accessToken = modrinthToken.orEmpty()

            minecraftVersions.addAll(minecraftVersion)

            requires("oneconfig")
            requires("fabric-language-kotlin")
        }
    }

    if (curseforgeId != null && !isOrnithe) {
        curseforge {
            projectId = curseforgeId
            accessToken = curseforgeToken.orEmpty()

            minecraftVersions.addAll(minecraftVersion)
            client = true

            requires("oneconfig")
            requires("fabric-language-kotlin")
        }
    }
}

val snapshotRelease = modVersion.endsWith("-SNAPSHOT")

publishing {
    repositories {
        val repoName = if (snapshotRelease) "snapshots" else "releases"
        maven("https://repo.polyfrost.org/$repoName") {
            name = repoName
            credentials {
                username = providers.gradleProperty("polyfrostRepoUsername")
                    .orElse(providers.environmentVariable("POLYFROST_REPO_USERNAME")).orNull
                password = providers.gradleProperty("polyfrostRepoToken")
                    .orElse(providers.environmentVariable("POLYFROST_REPO_TOKEN")).orNull
            }
            authentication { create<BasicAuthentication>("basic") }
        }
    }
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = modId
            if (snapshotRelease) version = "${modVersion.removeSuffix("-SNAPSHOT")}+$mcVersion-SNAPSHOT"
            artifact(loomx.modJar.flatMap { it.archiveFile })
            artifact(loomx.modSourcesJar.flatMap { it.archiveFile }) { classifier = "sources" }
        }
    }
}
