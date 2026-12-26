plugins {
    kotlin("jvm") version "2.4.21"
    id("net.neoforged.moddev") version "2.0.151"
}

val mcVersion = property("minecraft_version") as String
val neoVersion = property("neo_version") as String
val kffVersion = property("kff_version") as String

version = property("mod_version") as String
group = "net.mx1d"

base {
    archivesName = "couriers"
}

kotlin {
    jvmToolchain(25)
}

repositories {
    maven("https://thedarkcolour.github.io/KotlinForForge/") {
        content { includeGroup("thedarkcolour") }
    }
}

// gametests stay out of the shipped jar
val gametest: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output
    runtimeClasspath += sourceSets.main.get().output
}

configurations {
    named(gametest.implementationConfigurationName) { extendsFrom(implementation.get()) }
}

sourceSets.main {
    resources.srcDir("src/generated/resources")
    resources.exclude(".cache")
}

neoForge {
    version = neoVersion
    addModdingDependenciesTo(gametest)

    mods {
        register("couriers") {
            sourceSet(sourceSets.main.get())
            sourceSet(gametest)
        }
    }

    runs {
        register("client") {
            client()
        }
        register("server") {
            server()
            programArgument("--nogui")
        }
        register("gameTestServer") {
            type = "gameTestServer"
            systemProperty("neoforge.enabledGameTestNamespaces", "couriers")
        }
        register("data") {
            clientData()
            programArguments.addAll(
                "--mod", "couriers", "--all",
                "--output", file("src/generated/resources/").absolutePath,
                "--existing", file("src/main/resources/").absolutePath
            )
        }
    }

    unitTest {
        enable()
        testedMod = mods.named("couriers")
    }
}

dependencies {
    implementation("thedarkcolour:kotlinforforge-neoforge:$kffVersion")

    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
}

tasks.processResources {
    val values = mapOf("version" to version, "minecraft" to mcVersion, "neoforge" to neoVersion, "kff" to kffVersion)
    inputs.properties(values)
    filesMatching("META-INF/neoforge.mods.toml") { expand(values) }
}

tasks.jar {
    from("LICENSE")
}
