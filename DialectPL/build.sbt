organization := "pl.elasticname.dialect"
name := "pl"
version := "0.4.8"

scalaVersion := "2.12.10"

libraryDependencies ++= Seq(
  "com.typesafe.akka" %% "akka-actor" % "2.5.11",
  "com.typesafe.play" %% "play-json" % "2.6.9",
  "com.typesafe.play" %% "play-guice" % "2.6.15",
  "com.typesafe.play" %% "play-ws" % "2.6.1",
  "org.scala-lang.modules" %% "scala-xml" % "1.0.6",

  "ch.qos.logback" % "logback-classic" % "1.0.13",

  "pl.elasticname" %% "protocol" % "1.0.2",

  "junit" % "junit" % "4.12" % Test,
  "com.novocode" % "junit-interface" % "0.11" % Test
)
    