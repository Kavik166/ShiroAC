import net.minecrell.pluginyml.bukkit.BukkitPluginDescription.Permission
import org.gradle.api.file.DuplicatesStrategy
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import tasks.PacketEventsLateLoad
import tasks.PrintFilePathTask
import versioning.BuildConfig

plugins {
  id("java")
  alias(libs.plugins.kotlin.jvm)
  alias(libs.plugins.shadow)
  alias(libs.plugins.plugin.yml.bukkit)
  alias(libs.plugins.spotless)
  alias(libs.plugins.detekt)
}

BuildConfig.init(project)

group = "ac.shiro"

version = (findProperty("shiroVersion") as? String)?.takeIf { it.isNotBlank() } ?: "1.0.10"

repositories {
  mavenCentral()
  maven("https://repo.papermc.io/repository/maven-public/")
  maven("https://repo.codemc.io/repository/maven-releases/")
  maven("https://repo.codemc.io/repository/maven-snapshots/")
  maven("https://maven.enginehub.org/repo/") // WorldGuard
  maven("https://repo.opencollab.dev/maven-snapshots/") // Geyser / Floodgate
  maven("https://repo.opencollab.dev/maven-releases/") // Floodgate deps (cumulus)
}

dependencies {
  // Bukkit APIs
  compileOnly(libs.paper.api)
  compileOnly("net.dmulloy2:ProtocolLib:5.4.0") { isTransitive = false }
  compileOnly(libs.worldguard)
  compileOnly(libs.floodgate.api)

  // Shiro API (vendored from ShardAPI, Apache-2.0) lives in src/main/java/ac/shiro/api
  compileOnly(libs.jspecify)

  // PacketEvents
  if (BuildConfig.shadePE) {
    implementation(libs.packetevents.spigot)
  } else {
    compileOnly(libs.packetevents.spigot)
  }

  // Cloud Command Framework
  implementation(libs.cloud.paper)
  implementation(libs.cloud.processors.requirements)
  implementation(libs.cloud.kotlin.extensions)

  // Adventure & MiniMessage
  implementation(libs.adventure.platform.bukkit)
  implementation(libs.adventure.minimessage)
  implementation(libs.adventure.serializer.plain)
  implementation(libs.adventure.serializer.gson)

  // HikariCP
  implementation(libs.hikaricp)
  implementation(libs.slf4j.jdk14)
  implementation(libs.exposed.core)
  implementation(libs.exposed.jdbc)
  implementation(libs.flyway.core)
  implementation(libs.flyway.mysql)
  implementation(libs.mariadb)
  implementation(libs.jackson.databind)

  implementation(libs.jedis) {
    exclude(group = "com.google.code.gson")
    exclude(group = "org.slf4j")
  }

  // Utilities
  implementation(kotlin("stdlib"))
  implementation(libs.fastutil)
  implementation(libs.jetbrains.annotations)
  implementation(libs.configurate.yaml)
  implementation(libs.yaml.config.updater)
  implementation(libs.koin.core)
  implementation(libs.kotlinx.collections.immutable)

  // Testing
  testImplementation(kotlin("test"))
  testImplementation(libs.packetevents.spigot)
  testImplementation(libs.junit.jupiter)
  testImplementation(libs.mockk)
  testImplementation(libs.testcontainers.junit)
  testImplementation(libs.testcontainers.mariadb)
  testCompileOnly(libs.paper.api)
  testRuntimeOnly(libs.paper.api)
  testRuntimeOnly(libs.sqlite.jdbc)
}

java {
  toolchain.languageVersion.set(JavaLanguageVersion.of(21))
  disableAutoTargetJvm()
}

kotlin {
  jvmToolchain(21)
  sourceSets.main {
    kotlin.srcDir(
      if (BuildConfig.shadePE) "src/packetevents/bundled/kotlin"
      else "src/packetevents/external/kotlin"
    )
  }
}

tasks.withType<JavaCompile> {
  options.release.set(17)
  options.encoding = "UTF-8"
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>().configureEach {
  compilerOptions {
    jvmTarget.set(JvmTarget.JVM_17)
    freeCompilerArgs.addAll("-jvm-default=enable", "-Xjdk-release=17")
  }
}

tasks.jar { archiveClassifier.set("thin") }

tasks.shadowJar {
  if (BuildConfig.shadePE) {
    val outputJar = archiveFile
    doLast { PacketEventsLateLoad.patch(outputJar.get().asFile.toPath()) }
  }
  archiveBaseName.set(rootProject.name)
  archiveClassifier.set("")
  if (!BuildConfig.shadePE) {
    archiveFileName.set("${rootProject.name}-${project.version}.unbundled.jar")
  }
  // No direct server internals are referenced, so Paper can skip its slow plugin remapping
  // (it froze the main thread ~8 s on `plugman load`).
  manifest { attributes("paperweight-mappings-namespace" to "mojang") }

  eachFile {
    if (path == "META-INF/services/org.flywaydb.core.extensibility.Plugin") {
      duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
  }

  minimize {
    exclude(dependency("org.slf4j:slf4j-api"))
    exclude(dependency("org.slf4j:slf4j-jdk14"))
    exclude(dependency("org.jetbrains.exposed:exposed-core"))
    exclude(dependency("org.jetbrains.exposed:exposed-jdbc"))
    exclude(dependency("org.flywaydb:flyway-core"))
    exclude(dependency("org.flywaydb:flyway-mysql"))
    exclude(dependency("org.mariadb.jdbc:mariadb-java-client"))
    exclude(dependency("redis.clients:jedis"))
    exclude(dependency("redis.clients.authentication:redis-authx-core"))
    exclude(dependency("org.apache.commons:commons-pool2"))
    exclude(dependency("org.json:json"))
    exclude(dependency("net.kyori:adventure-text-serializer-gson:.*"))
  }

  mergeServiceFiles()

  if (BuildConfig.shadePE) {
    relocate("com.github.retrooper.packetevents", "ac.shiro.libs.packetevents.api")
    relocate("io.github.retrooper.packetevents", "ac.shiro.libs.packetevents.impl")
    relocate("net.kyori", "ac.shiro.libs.kyori")
  }
  relocate("org.incendo", "ac.shiro.libs.incendo")
  relocate("io.leangen.geantyref", "ac.shiro.libs.geantyref")
  relocate("it.unimi.dsi.fastutil", "ac.shiro.libs.fastutil")
  relocate("com.fasterxml.jackson", "ac.shiro.libs.jackson")
  relocate("com.zaxxer", "ac.shiro.libs.hikari")
  relocate("org.slf4j", "ac.shiro.libs.slf4j")
  relocate("org.jetbrains.exposed", "ac.shiro.libs.jetbrains.exposed")
  relocate("org.spongepowered.configurate", "ac.shiro.libs.configurate")
  relocate("org.yaml.snakeyaml", "ac.shiro.libs.snakeyaml")
  relocate("ru.vyarus.yaml.updater", "ac.shiro.libs.yamlupdater")
  relocate("org.koin", "ac.shiro.libs.koin")
  relocate("org.flywaydb", "ac.shiro.libs.flyway")
  relocate("tools.jackson", "ac.shiro.libs.tools.jackson")
  relocate("redis.clients", "ac.shiro.libs.redis")
  relocate("org.apache.commons.pool2", "ac.shiro.libs.pool2")
  relocate("org.json", "ac.shiro.libs.json")
}

tasks.register<PrintFilePathTask>("printShadowJarPath") {
  description = "Prints the absolute path of the release shadow JAR."
  group = "help"
  file.set(tasks.shadowJar.flatMap { it.archiveFile })
}

tasks.test {
  useJUnitPlatform { excludeTags("container") }
  jvmArgs(
    "-XX:+EnableDynamicAgentLoading",
    "--add-opens",
    "java.base/java.lang.reflect=ALL-UNNAMED",
    "--add-opens",
    "java.base/java.lang=ALL-UNNAMED",
  )
}

val containerTest by
  tasks.registering(Test::class) {
    description = "Runs container-backed integration tests."
    group = "verification"
    testClassesDirs = sourceSets.test.get().output.classesDirs
    classpath = sourceSets.test.get().runtimeClasspath
    useJUnitPlatform { includeTags("container") }
    shouldRunAfter(tasks.test)
    jvmArgs(
      "-XX:+EnableDynamicAgentLoading",
      "--add-opens",
      "java.base/java.lang.reflect=ALL-UNNAMED",
      "--add-opens",
      "java.base/java.lang=ALL-UNNAMED",
    )
  }

tasks.build { dependsOn(tasks.shadowJar) }

detekt {
  toolVersion = libs.versions.detekt.get()
  buildUponDefaultConfig = true
  allRules = false
  parallel = true
  baseline = file("config/detekt/baseline.xml")
}

tasks.withType<io.gitlab.arturbosch.detekt.Detekt>().configureEach {
  jvmTarget = "17"
  exclude("**/build/**")
}

bukkit {
  name = "Shiro"
  main = "ac.shiro.Shiro"
  version = project.version.toString()
  apiVersion = "1.13"
  authors = listOf("Shiro")
  website = "https://shiro.mrizac.ru"
  foliaSupported = true
  if (!BuildConfig.shadePE) {
    depend = listOf("packetevents")
  }
  softDepend =
    listOf(
      "ProtocolLib",
      "ProtocolSupport",
      "Essentials",
      "ViaVersion",
      "ViaBackwards",
      "ViaRewind",
      "Geyser-Spigot",
      "floodgate",
      "FastLogin",
      "WorldGuard",
    )

  permissions {
    register("shiro.help") {
      description = "Allows usage of the help command"
      default = Permission.Default.OP
    }
    register("shiro.alerts") {
      description = "Receive alerts for violations"
      default = Permission.Default.OP
    }
    register("shiro.alerts.enable-on-join") {
      description = "Automatically enables alerts on join"
      default = Permission.Default.OP
    }
    register("shiro.reload") {
      description = "Allows reloading the config"
      default = Permission.Default.OP
    }
    register("shiro.connect") {
      description = "Allows linking/unlinking this server to the Shiro web panel"
      default = Permission.Default.OP
    }
    register("shiro.setup") {
      description = "Allows running the setup wizard"
      default = Permission.Default.OP
    }
    register("shiro.editor") {
      description = "Allows opening the configuration editor"
      default = Permission.Default.OP
    }
    register("shiro.editor.apply") {
      description = "Allows writing what the editor produced to the config files"
      default = Permission.Default.OP
    }
    register("shiro.exempt") {
      description = "Keeps the checks running but never punishes the player"
      default = Permission.Default.FALSE
    }
    register("shiro.nomitigate") {
      description = "Keeps the checks running but never mitigates the player"
      default = Permission.Default.FALSE
    }
    register("shiro.mitigations") {
      description = "Allows listing who is currently mitigated and why"
      default = Permission.Default.OP
    }
    register("shiro.mitigations.clear") {
      description = "Allows resetting a player's mitigation score by hand"
      default = Permission.Default.OP
    }
    register("shiro.mitigations.alerts") {
      description = "Allows receiving an alert when a player starts being mitigated"
      default = Permission.Default.OP
    }
    register("shiro.mitigations.alerts.enable-on-join") {
      description = "Automatically enables mitigation alerts on join"
      default = Permission.Default.OP
    }
    register("shiro.disable") {
      description = "Stops every check for the player, nothing is sent to the API"
      default = Permission.Default.FALSE
    }
    register("shiro.dummy") {
      description = "Spawn and remove a personal training mannequin"
      default = Permission.Default.OP
    }
    register("shiro.collect") {
      description = "Parent permission for data collection commands"
      default = Permission.Default.OP
      children =
        listOf(
          "shiro.collect.start",
          "shiro.collect.stop",
          "shiro.collect.cancel",
          "shiro.collect.status",
        )
    }
    register("shiro.collect.start") {
      description = "Allows starting a data collection session"
      default = Permission.Default.FALSE
    }
    register("shiro.collect.stop") {
      description = "Allows stopping a data collection session"
      default = Permission.Default.FALSE
    }
    register("shiro.collect.cancel") {
      description = "Allows cancelling a data collection session without saving"
      default = Permission.Default.FALSE
    }
    register("shiro.collect.status") {
      description = "Allows viewing data collection session status"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor") {
      description = "Allows usage of the monitor command"
      default = Permission.Default.OP
      children =
        listOf(
          "shiro.monitor.self",
          "shiro.monitor.list",
          "shiro.monitor.others",
          "shiro.monitor.multi",
          "shiro.monitor.output",
          "shiro.monitor.collect",
          "shiro.monitor.all",
          "shiro.monitor.suspicious",
          "shiro.monitor.auto",
        )
    }
    register("shiro.monitor.auto") {
      description = "Allows watching whoever is fighting or already suspicious"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.all") {
      description = "Allows watching every online player at once"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.suspicious") {
      description = "Allows watching the players whose AI buffer is over the threshold"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.others") {
      description = "Allows monitoring players other than yourself"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.multi") {
      description = "Allows watching more than one player at the same time"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.collect") {
      description = "Shows the data collection and inference rows in the monitor"
      default = Permission.Default.OP
    }
    register("shiro.monitor.output") {
      description = "Parent permission for monitor output selection"
      default = Permission.Default.OP
      children =
        listOf(
          "shiro.monitor.output.actionbar",
          "shiro.monitor.output.bossbar",
          "shiro.monitor.output.sidebar",
          "shiro.monitor.output.chat",
          "shiro.monitor.output.tablist",
        )
    }
    register("shiro.monitor.output.actionbar") {
      description = "Allows using the action bar monitor output"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.output.bossbar") {
      description = "Allows using the boss bar monitor output"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.output.sidebar") {
      description = "Allows using the scoreboard sidebar monitor output"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.output.chat") {
      description = "Allows using the chat monitor output"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.output.tablist") {
      description = "Allows using the tab list monitor output"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.self") {
      description = "Allows enabling the monitor display only on self"
      default = Permission.Default.FALSE
    }
    register("shiro.monitor.list") {
      description = "Allows listing active monitor sessions"
      default = Permission.Default.OP
    }
    register("shiro.prob") {
      description = "Legacy alias for shiro.monitor"
      default = Permission.Default.FALSE
      children = listOf("shiro.monitor")
    }
    register("shiro.prob.self") {
      description = "Legacy alias for shiro.monitor.self"
      default = Permission.Default.FALSE
      children = listOf("shiro.monitor.self")
    }
    register("shiro.prob.list") {
      description = "Legacy alias for shiro.monitor.list"
      default = Permission.Default.FALSE
      children = listOf("shiro.monitor.list")
    }
    register("shiro.view") {
      description = "Allows toggling the AI nametag view on players"
      default = Permission.Default.OP
    }
    register("shiro.profile") {
      description = "Allows usage of the profile command"
      default = Permission.Default.OP
    }
    register("shiro.brand") {
      description = "Receive client brand notifications"
      default = Permission.Default.OP
    }
    register("shiro.brand.enable-on-join") {
      description = "Automatically enables brand notifications on join"
      default = Permission.Default.OP
    }
    register("shiro.history") {
      description = "Allows viewing a player's violation history"
      default = Permission.Default.OP
    }
    register("shiro.logs") {
      description = "Allows viewing recent violations"
      default = Permission.Default.OP
    }
    register("shiro.stats") {
      description = "Allows viewing server statistics"
      default = Permission.Default.OP
    }
    register("shiro.exempt.manage") {
      description = "Allows managing punishment exemptions for players"
      default = Permission.Default.OP
    }
    register("shiro.punish.manage") {
      description = "Allows managing player punishments"
      default = Permission.Default.OP
    }
    register("shiro.buffer.reset") {
      description = "Allows resetting the AI buffer of a player"
      default = Permission.Default.OP
    }
    register("shiro.suspicious") {
      description = "Permission for suspicious player commands"
      default = Permission.Default.OP
      children =
        listOf(
          "shiro.suspicious.alerts",
          "shiro.suspicious.list",
          "shiro.suspicious.top",
          "shiro.suspicious.flagged",
        )
    }
    register("shiro.suspicious.alerts") {
      description = "Allows toggling suspicious player alerts"
      default = Permission.Default.OP
    }
    register("shiro.suspicious.alerts.enable-on-join") {
      description = "Automatically enables suspicious alerts on join"
      default = Permission.Default.OP
    }
    register("shiro.suspicious.list") {
      description = "Allows listing suspicious players"
      default = Permission.Default.OP
    }
    register("shiro.suspicious.top") {
      description = "Allows viewing the top suspicious player"
      default = Permission.Default.OP
    }
    register("shiro.suspicious.flagged") {
      description = "Allows viewing online players with recorded flags"
      default = Permission.Default.OP
    }
  }
}

spotless {
  isEnforceCheck = true
  // LF everywhere, also when building on Windows
  lineEndings = com.diffplug.spotless.LineEnding.UNIX

  kotlin {
    target("src/**/*.kt")
    ktfmt().googleStyle()
  }

  kotlinGradle {
    target("*.gradle.kts")
    ktfmt().googleStyle()
  }
}
