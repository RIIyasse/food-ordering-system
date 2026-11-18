# Food Ordering System


This project uses [Gradle](https://gradle.org/).
To build and run the application, use the *Gradle* tool window by clicking the Gradle icon in the right-hand toolbar,
or run it directly from the terminal:

* Run `./gradlew build` to only build the application.
* Run `./gradlew check` to run all checks, including tests.
* Run `./gradlew clean` to clean all build outputs.

Note the usage of the Gradle Wrapper (`./gradlew`).
This is the suggested way to use Gradle in production projects.

[Learn more about the Gradle Wrapper](https://docs.gradle.org/current/userguide/gradle_wrapper.html).

[Learn more about Gradle tasks](https://docs.gradle.org/current/userguide/command_line_interface.html#common_tasks).

This project is a multi-module build. It currently contains the `order-service` module, made of
`order-domain` (`order-domain-core`, `order-application-service`), `order-application`, `order-dataaccess`,
`order-messaging`, `order-container` and the `order-bom` bill of materials.
Module versions are declared in `order-service/gradle.properties`.
The shared build logic was extracted to convention plugins located in the `build-logic` included build (shared with `infrastructure`).

This project uses a version catalog (see `gradle/libs.versions.toml`) to declare and version dependencies
and both a build cache and a configuration cache (see `gradle.properties`).