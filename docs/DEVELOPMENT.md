# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

The Fabric unit tests live in `fabric/src/test` and cover the config file and the per-player filter file against temporary directories. Shared server GameTests live in `common/src/gametest` and are registered by both loaders. The Fabric client scenario lives in `fabric/src/gametest`, and the film it records (staging, captions and shots) lives in `fabric/src/recording`. Run `./gradlew --no-daemon :fabric:runProductionClientGameTest` for the headless client scenario.

The mod depends on BrainageLib at run time, and the server GameTests join players through `GameTestPlayer` from BrainageLib's test-only `brainagelib-gametest` artifact, which never ships in the mod and is not on Maven Central. `ci_prepare_siblings` in `gradle.properties` makes CI clone BrainageLib at commit `cb6e7227b474bd325f91ba6d5055ebc3ad212f54` beside the checkout, as `../BrainageLib`, and publish it to its local repo. A local build needs the same:

```shell
git clone https://github.com/brainage04/BrainageLib.git ../BrainageLib
git -C ../BrainageLib checkout cb6e7227b474bd325f91ba6d5055ebc3ad212f54
../BrainageLib/gradlew -p ../BrainageLib publishAllPublicationsToLocalRepository
```
