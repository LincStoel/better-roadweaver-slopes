plugins {
    id("java")
    id("net.neoforged.moddev") version "2.0.143"
}

group = "com.worldtraveler.rwslopes"
version = "0.02"

base {
    archivesName = "better_roadweaver_slopes"
}

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

repositories {
    mavenCentral()
}

// RoadWeaver is not on a public Maven, so it is compiled against directly from
// the jar. The mixins target its internals, so this must be the exact version
// the mod pins in neoforge.mods.toml. Override with -ProadweaverJar=<path>.
// Default (gitignored): libs/roadweaver-neoforge-2.3.1-1.21.1.jar
val roadweaverJar = providers.gradleProperty("roadweaverJar")
    .orElse("libs/roadweaver-neoforge-2.3.1-1.21.1.jar")

neoForge {
    version = "21.1.268"

    parchment {
        mappingsVersion = "2024.11.17"
        minecraftVersion = "1.21.1"
    }

    mods {
        create("better_roadweaver_slopes") {
            sourceSet(sourceSets.main.get())
        }
    }

    runs {
        create("client") {
            client()
        }
        create("server") {
            server()
            programArgument("--nogui")
        }
    }
}

dependencies {
    compileOnly(files(roadweaverJar.get()))
    // Cloth Config, which RoadWeaver bundles (jar-in-jar) for its config screen. Compile
    // only: at runtime it comes from inside RoadWeaver. Extract it from RoadWeaver's
    // META-INF/jars/ into libs/. Used by the "Path Fill Type" tab.
    compileOnly(files("libs/cloth-config-neoforge-15.0.130-neoforge.jar"))
    // Integrated API, for the compatibility mixin on its beardifier helper. Compile only:
    // the mixin is @Pseudo, so the mod runs without it. Dev runs load it from run/mods.
    compileOnly(files("libs/integrated_api-neoforge-1.21.1-1.10.1.jar"))
    // On the runtime classpath too, so dev runs load RoadWeaver as a mod.
    runtimeOnly(files(roadweaverJar.get()))
    // Terralith (and its required library Lithostitched) for testing slopes on
    // its terrain. Dev runs only. Copied from the instance's mods/ folder into libs/.
    runtimeOnly(files("libs/Terralith_1.21.x_v2.6.2.jar"))
    runtimeOnly(files("libs/lithostitched-1.8.1-neoforge-21.1.jar"))
    // ByePregen and C2ME, matching the instance's worldgen stack, to check slopes
    // under its concurrent chunk generation. Dev runs only, copied from mods/ too.
    runtimeOnly(files("libs/byepregen-1.21.1-1.1.3.4.jar"))
    runtimeOnly(files("libs/c2me-neoforge-mc1.21.1-0.4.0-alpha.0.124.jar"))
    // Continents and William Wythers' Overhauled Overworld (plus its required library
    // Cristel Lib), matching the instance's terrain shape, to check whether RoadWeaver's
    // predicted ground heights match the generated terrain. Dev runs only, from mods/.
    runtimeOnly(files("libs/Continents_26.2_v1.1.14.jar"))
    runtimeOnly(files("libs/wwoo-neoforge-2.6.7.jar"))
    runtimeOnly(files("libs/cristellib-neoforge-1.21.1-3.1.7.jar"))
    // RoadWeaver ships an org.lwjgl.opencl module that requires org.lwjgl, which the
    // dev dedicated server does not have. Dev runs only; nothing here goes in the jar.
    "additionalRuntimeClasspath"("org.lwjgl:lwjgl:3.3.3")

    testImplementation(platform("org.junit:junit-bom:6.0.0"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// The pure-logic tests touch BlockPos-free code only, but they live beside
// classes that import Minecraft, so give the test source set the same classpath.
sourceSets.test {
    compileClasspath += sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().runtimeClasspath
}

tasks.test {
    useJUnitPlatform()
}

// neoforge.mods.toml reads its version from ${file.jarVersion}, which comes from here.
tasks.jar {
    from("LICENSE")
    manifest {
        attributes("Implementation-Version" to project.version)
    }
}
