# Integration tests

This is a collection of integration tests for Kobweb -- things that exercise the KSP processors, the build plugins, and
the libraries all together.

Integration tests should be _rare_. They take a long time to run, can be flaky, and their errors can be imprecise and
hard to chase down, so it's far better to put effort into unit tests. Occasionally, though, they are the best tool for
the job.

Before these tests run, they publish Kobweb to Maven Local. This way, they can grab real artifacts the same as any
user does.

Each test then builds a project under `src/integrationTest/projects` with
[Gradle TestKit](https://docs.gradle.org/current/userguide/test_kit.html). This environment matches what users have.

Integration tests are slow, so `check` doesn't run them! Run them explicitly with:
```bash
./gradlew :integration-tests:integrationTest
```

> [!TIP]
> Publishing overwrites the Kobweb snapshot in your `~/.m2`. If you would rather leave it untouched, point Maven Local
> somewhere else with `maven.repo.local`. The test projects read from wherever Kobweb was published.
> ```bash
> ./gradlew -Dmaven.repo.local=$PWD/build/m2 :integration-tests:integrationTest
> ```
> See also: https://docs.gradle.org/current/javadoc/org/gradle/api/artifacts/dsl/RepositoryHandler.html#mavenLocal(org.gradle.api.Action)

## Projects

Each folder under `src/integrationTest/projects` is a complete Kobweb project. A test copies it to a temp directory
before building it, so never run Gradle on one in place. See the README.md in each project for a bit more about what it
was designed to test.
