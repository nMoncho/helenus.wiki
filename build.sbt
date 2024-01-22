lazy val dependencies = new {
  object Version {
    val helenus = "1.3.1"

    val scala213 = "2.13.12"

    val cassandraUnit = "4.3.1.0"
    val dseJavaDriver = "4.17.0"

    val akka    = "2.6.21" // 2.7 changed to business license
    val alpakka = "4.0.0" // 5.x changed to business license

    val pekkoConnector = "1.0.1"
    val pekkoTestKit   = "1.0.2"
  }

  val helenus     = "net.nmoncho" %% "helenus-core" % Version.helenus
  val helenusAkka = "net.nmoncho" %% "helenus-akka" % Version.helenus
  val helenusPekko = "net.nmoncho" %% "helenus-pekko" % Version.helenus

  // 'core' dependencies
  val cassandraUnit = "org.cassandraunit" % "cassandra-unit"   % Version.cassandraUnit
  val dseJavaDriver = "com.datastax.oss"  % "java-driver-core" % Version.dseJavaDriver

  // 'akka' dependencies
  val alpakka     = "com.lightbend.akka" %% "akka-stream-alpakka-cassandra" % Version.alpakka
  val akkaTestKit = "com.typesafe.akka"  %% "akka-testkit"                  % Version.akka

  // 'pekko' dependencies
  val pekkoConnector = "org.apache.pekko" %% "pekko-connectors-cassandra" % Version.pekkoConnector
  val pekkoTestKit   = "org.apache.pekko" %% "pekko-testkit"              % Version.pekkoTestKit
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
    mdocExtraArguments := Seq(
      "--markdown-extensions", "mx"
    ),
    libraryDependencies ++= Seq(
      dependencies.dseJavaDriver,
      dependencies.cassandraUnit,
      dependencies.alpakka,
      dependencies.pekkoConnector,
      dependencies.helenus,
      dependencies.helenusAkka,
      dependencies.helenusPekko
    )
  )

addCommandAlias(
  "styleFix",
  "; scalafmtSbt; scalafmtAll; headerCreateAll"
)
