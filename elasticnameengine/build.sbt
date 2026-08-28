
name := """ElasticNameEngine"""

version := "1.0.1"

lazy val root = (project in file(".")).enablePlugins(PlayScala)

scalaVersion := "2.12.10"

libraryDependencies ++= Seq(
  guice,
  ws,
  "com.typesafe.play" %% "play-json" % "2.6.9",
  "com.typesafe.play" %% "play-mailer" % "6.0.1",
  "com.typesafe.play" %% "play-mailer-guice" % "6.0.1",
  "org.codehaus.janino" % "janino" % "3.0.7",

  "com.typesafe.slick" %% "slick" % "3.2.0-M2",
  "mysql" % "mysql-connector-java" % "6.0.5",

//  "org.slf4j" % "slf4j-api" % "1.7.22",
//  "org.slf4j" % "slf4j-simple" % "1.7.22",

  "javax.xml.bind" % "jaxb-api" % "2.2.11",
  "commons-codec" % "commons-codec" % "1.10",
  "com.paypal.sdk" % "checkout-sdk" % "1.0.1",

  "pl.elasticname" %% "protocol" % "1.0.2",
  "pl.elasticname.dialect" %% "pl" % "0.4.8",

  "junit" % "junit" % "4.12" % Test,
  "com.novocode" % "junit-interface" % "0.11" % Test
)