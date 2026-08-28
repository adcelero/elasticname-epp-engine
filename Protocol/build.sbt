organization := "pl.elasticname"
name := "protocol"
version := "1.0.2"

scalaVersion := "2.12.10"

libraryDependencies ++= Seq(
  "com.typesafe.play" %% "play-json" % "2.6.9",

  "junit" % "junit" % "4.12",
  "com.novocode" % "junit-interface" % "0.8" % "test->default"
)