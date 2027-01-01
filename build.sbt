val lib = Dependencies

/** Coordinates and metadata required for publishing to maven central. */
def publishingSettings: Seq[Setting[?]] = Def.settings(
  ThisBuild / version              := "3.4",
  ThisBuild / versionScheme        := Some("semver-spec"),
  ThisBuild / organization         := "com.github.max-leuthaeuser",
  ThisBuild / organizationName     := "SCROLL",
  ThisBuild / organizationHomepage := Some(uri("https://github.com/max-leuthaeuser/SCROLL")),
  ThisBuild / description          := "Embedded DSL for role-oriented programming in Scala.",
  ThisBuild / scmInfo              := Some(
    ScmInfo(uri("https://github.com/max-leuthaeuser/SCROLL"), "scm:git:github.com/max-leuthaeuser/SCROLL.git")
  ),
  ThisBuild / homepage   := Some(uri("https://github.com/max-leuthaeuser/SCROLL")),
  ThisBuild / licenses   := List("LGPL 3.0 license" -> uri("http://www.opensource.org/licenses/lgpl-3.0.html")),
  ThisBuild / developers := List(
    Developer(
      "max-leuthaeuser",
      "Max Leuthaeuser",
      "max.leuthaeuser@tu-dresden.de",
      uri("https://wwwdb.inf.tu-dresden.de/rosi/investigators/doctoral-students/")
    )
  ),
  ThisBuild / pomIncludeRepository := { _ => false },
  ThisBuild / publishMavenStyle    := true,
  ThisBuild / publishTo            := {
    val centralSnapshots = "https://central.sonatype.com/repository/maven-snapshots/"
    if (isSnapshot.value) Some("central-snapshots" at centralSnapshots)
    else localStaging.value
  }
)

/** Used by projects that must never be published (aggregating root, and the like). */
lazy val noPublishSettings = Seq(publish := {}, publishLocal := {}, publishArtifact := false)

/** Scala/Java compiler configuration. */
def compilerSettings: Seq[Setting[?]] = Def.settings(
  ThisBuild / scalaVersion := lib.v.scalaVersion,
  ThisBuild / compile / javacOptions ++= Seq("-Xlint", "--release=11") ++ {
    // Scala >= 3.8 requires at least SDK >= 17 for compilation and execution
    val javaVersion = sys.props("java.specification.version").toFloat
    assert(javaVersion.toInt >= 17, s"this build requires JDK17+ - you're using $javaVersion")
    Nil
  },
  ThisBuild / scalacOptions ++= Seq(
    "-Werror",
    // Emit warning and location for usages of deprecated APIs:
    "-deprecation",
    // Emit warning and location for usages of features that should be imported explicitly:
    "-feature",
    // Allow direct or indirect subclasses of scala.Dynamic:
    "-language:dynamics",
    // Allow reflective access to members of structural types:
    "-language:reflectiveCalls",
    // Allow postfix operator notation:
    "-language:postfixOps",
    // Allow definition of implicit functions called views:
    "-language:implicitConversions",
    // Enable additional warnings where generated code depends on assumptions:
    "-unchecked"
  )
)

/** How sbt itself loads and reloads this build. */
def buildLoadingSettings: Seq[Setting[?]] = Def.settings(Global / onChangedBuildSource := ReloadOnSourceChanges)

/** Developer conveniences available from the sbt shell. */
def commandAliasSettings: Seq[Setting[?]] = Def.settings(addCommandAlias("format", ";scalafmtAll;scalafmtSbt"))

/** Dependencies and sbt behaviour shared by all subprojects. */
lazy val commonSettings = Seq(
  libraryDependencies ++= lib.coreDependencies,
  dependencyOverrides ++= lib.coreDependenciesOverrides,
  Global / cancelable := true
)

lazy val core =
  project.settings(commonSettings, Compile / run / mainClass := None, name := "SCROLL", Test / publishArtifact := false)

lazy val examples = project.settings(commonSettings, publish / skip := true).dependsOn(core)

lazy val tests = project
  .settings(
    commonSettings,
    publish / skip := true,
    Test / fork    := true,
    Test / javaOptions ++= Seq("--add-opens", "java.base/java.lang=ALL-UNNAMED") ++
      (if (sys.props("java.specification.version").toInt >= 26) Seq("--enable-final-field-mutation=ALL-UNNAMED")
       else Seq.empty),
    Test / testOptions := Seq(
      Tests.Argument(
        TestFrameworks.ScalaTest,
        // F: show full stack traces
        // S: show short stack traces
        // D: show duration for each test
        // I: print "reminders" of failed and canceled tests at the end of the summary,
        //    eliminating the need to scroll and search to find failed or canceled tests.
        //    replace with G (or T) to show reminders with full (or short) stack traces
        // K: exclude canceled tests from reminder
        "-oDI"
      )
    ),
    libraryDependencies ++= lib.testDependencies
  )
  .dependsOn(core, examples)

lazy val benchmark = project
  .settings(commonSettings, publish / skip := true, Jmh / run / mainClass := Option("scroll.benchmarks.RunnerApp"))
  .enablePlugins(JmhPlugin)
  .dependsOn(core)

lazy val root = (project in file("."))
  .aggregate(core, tests, examples)
  .settings(
    name := "SCROLLRoot",
    noPublishSettings,
    publishingSettings,
    compilerSettings,
    buildLoadingSettings,
    commandAliasSettings
  )
