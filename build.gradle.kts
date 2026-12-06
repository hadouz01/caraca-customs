import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
	id("net.fabricmc.fabric-loom-remap")
	`maven-publish`
	id("org.jetbrains.kotlin.jvm") version "2.4.10"
}

version = providers.gradleProperty("mod_version").get()
group = providers.gradleProperty("maven_group").get()

repositories {
	maven {
		name = "Shedaniel Maven"
		url = uri("https://maven.shedaniel.me/")
	}

	maven {
		name = "TerraformersMC"
		url = uri("https://maven.terraformersmc.com/releases/")
	}

	exclusiveContent {
		forRepository {
			maven {
				name = "Modrinth"
				url = uri("https://api.modrinth.com/maven")
			}
		}
		filter {
			includeGroup("maven.modrinth")
		}
	}
}

/**
 * The Pokémon chatter, an optional part of the mod: its code and data live in `src/chatter`, built on top of the main code.
 * The plain jar leaves it out; `chatterJar` makes a second jar with it.
 */
val chatter: SourceSet = sourceSets.create("chatter") {
	compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
	runtimeClasspath += sourceSets.main.get().output + sourceSets.main.get().runtimeClasspath
}

loom {
	mods {
		register("caraca_customs") {
			sourceSet(sourceSets.main.get())
			sourceSet(chatter)
		}
	}
	runs {
		configureEach {
			source(chatter)
		}
	}
}

fabricApi {
	configureDataGeneration {
		client = true
	}
}

dependencies {
	// Mojang / Fabric Base
	minecraft("com.mojang:minecraft:${providers.gradleProperty("minecraft_version").get()}")
	mappings(loom.officialMojangMappings())
	modImplementation("net.fabricmc:fabric-loader:${providers.gradleProperty("loader_version").get()}")

	// Fabric API & Kotlin
	modImplementation("net.fabricmc.fabric-api:fabric-api:${providers.gradleProperty("fabric_api_version").get()}")
	modImplementation("net.fabricmc:fabric-language-kotlin:${providers.gradleProperty("fabric_kotlin_version").get()}")

	// Cloth Config API (versão para 1.21.1)
	modApi("me.shedaniel.cloth:cloth-config-fabric:15.0.127") {
		exclude(group = "net.fabricmc.fabric-api")
	}

	// Mod Menu Integration
	modCompileOnly("com.terraformersmc:modmenu:11.0.1")

	// Cobblemon
	modImplementation("maven.modrinth:cobblemon:${providers.gradleProperty("cobblemon_modrinth_version").get()}")

	val graalVersion = providers.gradleProperty("graal_version").get()
	modRuntimeOnly("org.graalvm.js:js:$graalVersion")
	modRuntimeOnly("org.graalvm.sdk:graal-sdk:$graalVersion")
	modRuntimeOnly("org.graalvm.regex:regex:$graalVersion")
	modRuntimeOnly("org.graalvm.truffle:truffle-api:$graalVersion")
	minecraftServerLibraries("com.ibm.icu:icu4j:${providers.gradleProperty("icu4j_version").get()}")

	// catchrate-display
	modCompileOnly("maven.modrinth:catch-rate-display:${providers.gradleProperty("catchrate_display_version").get()}")

	// Cobbreeding, for the eggs of the Portable Pasture
	modCompileOnly("maven.modrinth:cobbreeding:${providers.gradleProperty("cobbreeding_version").get()}")
}

tasks.processResources {
	val version = version
	inputs.property("version", version)

	filesMatching("fabric.mod.json") {
		expand("version" to version)
	}
}

tasks.withType<JavaCompile>().configureEach {
	options.release = 21
}

kotlin {
	compilerOptions {
		jvmTarget = JvmTarget.JVM_21
	}
}

java {
	withSourcesJar()
	toolchain {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

tasks.withType<net.fabricmc.loom.task.AbstractRunTask>().configureEach {
	javaLauncher = javaToolchains.launcherFor {
		languageVersion = JavaLanguageVersion.of(21)
	}
}

tasks.jar {
	val projectName = project.name
	inputs.property("projectName", projectName)

	from("LICENSE") {
		rename { "${it}_$projectName" }
	}
}

/**
 * The jar with the Pokémon chatter: the main code and resources plus `src/chatter`.
 */
val chatterJar by tasks.registering(Jar::class) {
	archiveClassifier = "chatter-dev"
	destinationDirectory = layout.buildDirectory.dir("devlibs")
	from(sourceSets.main.get().output)
	from(chatter.output)
	duplicatesStrategy = DuplicatesStrategy.EXCLUDE
	val projectName = project.name
	from("LICENSE") {
		rename { "${it}_$projectName" }
	}
}

val remapChatterJar by tasks.registering(net.fabricmc.loom.task.RemapJarTask::class) {
	inputFile = chatterJar.flatMap { it.archiveFile }
	archiveClassifier = "chatter"
}

/**
 * Copies both remapped jars to `build/libs/<archives name>.jar` and `<archives name>-chatter.jar`, with no version in
 * the name, replacing the last copies, so players can swap the mod without deleting the previous version first.
 */
val unversionedJar by tasks.registering(Copy::class) {
	val archivesName = base.archivesName
	into(layout.buildDirectory.dir("libs"))
	from(tasks.remapJar.flatMap { it.archiveFile }) {
		rename { "${archivesName.get()}.jar" }
	}
	from(remapChatterJar.flatMap { it.archiveFile }) {
		rename { "${archivesName.get()}-chatter.jar" }
	}
}

tasks.remapJar {
	finalizedBy(unversionedJar)
}

tasks.build {
	dependsOn(unversionedJar)
}

publishing {
	publications {
		register<MavenPublication>("mavenJava") {
			from(components["java"])
		}
	}
}