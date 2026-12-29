# Release information

English · [简体中文](release.zh-CN.md) · [README](../README.md)

## Project listing

| Field | Value |
| --- | --- |
| Name | Kaleidoscope Tavern: Food Safety |
| Slug | `kaleidoscope-tavern-food-safety` |
| Mod ID | `tavern_juice_provenance` |
| Author | PairZhu |
| Minecraft | 1.21.1 |
| Mod loader | NeoForge 21.1.248 or newer in the 21.1 series |
| Java | 21 |
| Environment | Client and server |
| License | All Rights Reserved |
| Required mod | Kaleidoscope Tavern 1.2.x, tested with 1.2.0 |
| Optional integrations | Create, Create: Gears and Tavern, JEI, Jade, KubeJS, Touhou Little Maid |

Use the [project icon](../src/main/resources/food_safety_logo.png) for the listing. [Kaleidoscope Tavern](https://github.com/KaleidoscopeMods/KaleidoscopeTavern) is the upstream project and required mod.

**Short description**

Track who made your grape juice, carry their shares into wine and cocktails, and blend or filter batches.

**Project description**

Food Safety adds maker records to grape juice pressed in Kaleidoscope Tavern. Player and Touhou Little Maid entries identify individuals. Other creatures are recorded by species. Supported Tavern recipes carry those records into wine and cocktails.

- Combine compatible batches in the Juice Mixer. Use the Juice Filter to remove maker records.
- See the leading makers and total count in item tooltips, or craft a complete list with a book or Create clipboard.
- With Create, blend batches in a Mechanical Mixer and bottle supported fluids through the Tavern tap. JEI shows machine recipes, and Jade shows maker summaries in compatible tank tooltips.
- Use KubeJS to define machine recipes or give drinks effects based on the makers' shares.

Install Food Safety and Kaleidoscope Tavern on the client and server. See the [player guide](../README.md) for machine setup and the [KubeJS guide](kubejs.md) for scripting.

## GitHub Actions

[Build and prepare release](../.github/workflows/build-release.yml) runs on pull requests, pushes to `main`, and manual dispatch. It builds with Java 21, downloads the pinned dependency JARs, verifies their SHA-512 hashes, and runs Gradle's build checks. The `food-safety-release` artifact contains the mod JAR, its SHA-256 checksum, and notes for that version from the English changelog.

A push of a tag such as `v0.1.28` also creates a GitHub Release draft. The tag must match the version in the built JAR. Before tagging a new version, update `build.gradle` and both changelogs at the same commit. Review the draft before publishing. Repository and issue URLs for the listing can be filled in once the public repository exists.

The dependency versions and hashes live in [build-dependencies.json](../.github/build-dependencies.json). Update the URL and checksum together when changing a dependency.
