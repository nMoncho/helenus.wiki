lazy val dependencies = new {
  object Version {
    val helenus = "2.0.0"

    val scala213 = "2.13.18"

    val cassandraUnit = "3.11.19.2"
    val ossJavaDriver = "4.19.3"

    val akka    = "2.6.20" // 2.7 changed to business license
    val alpakka = "4.0.0" // 5.x changed to business license

    val flink = "2.3.0"

    val monix = "3.4.1"

    val pekkoConnector = "1.3.0"
    val pekkoTestKit   = "1.7.1"

    val zio               = "2.1.26"
    val zioStreamsInterop = "2.0.2"
  }

  val helenus       = "net.nmoncho" %% "helenus-core" % Version.helenus
  val helenusAkka   = "net.nmoncho" %% "helenus-akka" % Version.helenus
  val helenusPekko  = "net.nmoncho" %% "helenus-pekko" % Version.helenus
  val helenusFlink  = "net.nmoncho" %% "helenus-flink" % Version.helenus
  val helenusMonix  = "net.nmoncho" %% "helenus-monix" % Version.helenus
  val helenusTables = "net.nmoncho" %% "helenus-tables" % Version.helenus
  val helenusZio    = "net.nmoncho" %% "helenus-zio" % Version.helenus

  // 'core' dependencies
  val cassandraUnit = "net.nmoncho"           % "cassandra-unit"   % Version.cassandraUnit
  val ossJavaDriver = "org.apache.cassandra"  % "java-driver-core" % Version.ossJavaDriver

  // 'akka' dependencies
  val alpakka     = "com.lightbend.akka" %% "akka-stream-alpakka-cassandra" % Version.alpakka
  val akkaTestKit = "com.typesafe.akka"  %% "akka-testkit"                  % Version.akka

  // 'flink' dependencies
  val flinkCore          = "org.apache.flink" % "flink-core"           % Version.flink
  val flinkStreamingJava = "org.apache.flink" % "flink-streaming-java" % Version.flink
  val flinkConnectorBase = "org.apache.flink" % "flink-connector-base" % Version.flink
  val flinkTestUtils     = "org.apache.flink" % "flink-test-utils"     % Version.flink

  // 'monix' dependencies
  val monix         = "io.monix" %% "monix"          % Version.monix
  val monixReactive = "io.monix" %% "monix-reactive" % Version.monix

  // 'pekko' dependencies
  val pekkoConnector = "org.apache.pekko" %% "pekko-connectors-cassandra" % Version.pekkoConnector
  val pekkoTestKit   = "org.apache.pekko" %% "pekko-testkit"              % Version.pekkoTestKit

  val zio               = "dev.zio" %% "zio"                         % Version.zio
  val zioStreams        = "dev.zio" %% "zio-streams"                 % Version.zio
  val zioStreamsInterop = "dev.zio" %% "zio-interop-reactivestreams" % Version.zioStreamsInterop
}

lazy val basicSettings = Seq(
  organization := "net.nmoncho",
  description := "Helenus is collection of Scala utilities for Apache Cassandra",
  scalaVersion := dependencies.Version.scala213,
  startYear := Some(2021),
  homepage := Some(url("https://github.com/nMoncho/helenus")),
  licenses := Seq("MIT License" -> new URL("http://opensource.org/licenses/MIT")),
  headerLicense := Some(HeaderLicense.MIT("2021", "the original author or authors")),
  developers := List(
    Developer(
      "nMoncho",
      "Gustavo De Micheli",
      "gustavo.demicheli@gmail.com",
      url("https://github.com/nMoncho")
    )
  ),
  scalacOptions := Opts.compile.encoding("UTF-8") :+
    Opts.compile.deprecation :+
    Opts.compile.unchecked :+
    "-feature" :+
    "-Xlog-implicits",
  publish / skip := true
)

lazy val root = project
  .in(file("."))
  .settings(basicSettings)
  .aggregate(wiki)

lazy val wiki = project
  .in(file("helenus-wiki"))
  .enablePlugins(MdocPlugin)
  .settings(basicSettings)
  .settings(
    mdocVariables := Map(
      "VERSION" -> dependencies.Version.helenus
    ),
    mdocIn := file("wiki"),
    mdocOut := file("."),
    libraryDependencies ++= Seq(
      dependencies.ossJavaDriver,
      dependencies.cassandraUnit,
      dependencies.alpakka,
      dependencies.pekkoConnector,
      dependencies.helenus,
      dependencies.helenusAkka,
      dependencies.helenusPekko,
      dependencies.helenusFlink,
      dependencies.helenusMonix,
      dependencies.helenusTables,
      dependencies.helenusZio,
      dependencies.flinkCore,
      dependencies.flinkStreamingJava,
      dependencies.flinkConnectorBase,
      dependencies.flinkTestUtils,
      dependencies.monix,
      dependencies.monixReactive,
      dependencies.zio,
      dependencies.zioStreams,
      dependencies.zioStreamsInterop
    )
  )

addCommandAlias(
  "styleFix",
  "; scalafmtSbt; scalafmtAll; headerCreateAll"
)
