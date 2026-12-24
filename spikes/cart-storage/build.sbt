ThisBuild / scalaVersion := "3.9.0"

name := "cart-storage-spike"

libraryDependencies ++= Seq(
  "org.typelevel" %% "cats-effect" % "3.7.1",
  "org.typelevel" %% "munit-cats-effect" % "2.2.1" % Test
)
