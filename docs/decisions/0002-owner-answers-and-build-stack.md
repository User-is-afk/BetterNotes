# 0002 — Owner answers and build stack

- **Date:** 2026-11-27
- **Status:** accepted

## Context

Before writing code the project owner answered four questions. The build also needs fixed tool versions.

## Decision

Owner answers:

- **Application id:** the owner chose the prefix `me.myraclez`. The app id is `me.myraclez.betternotes`;
  Kotlin packages start with `me.myraclez.betternotes`. The app id must not change after the first Play release.
- **Device:** build and test without a device first; speed gates are measured when a tablet is connected.
- **Order:** follow the roadmap M0 → M5.
- **Distribution:** free, private source code, no billing. **Superseded 2026-12-01:** the source is open under Apache-2.0 (decision 0017).

Build stack (versions live in `gradle/libs.versions.toml`, the only place to change them):

- Gradle 9.8.2 wrapper, Android Gradle Plugin 9.5, Kotlin 2.4 (AGP built-in Kotlin for Android modules).
- compileSdk 37.2, targetSdk 36, **minSdk 29** (Android 10, open question 3).
- JVM target 17.
- androidx.ink 1.0 for strokes. Its `InProgressStrokesView` draws the live stroke on a front buffer with
  low-latency GL (androidx.graphics), so we do not write our own GL renderer. Motion prediction: androidx.input.
- **Page log encoding:** Protocol Buffers wire format through `kotlinx-serialization-protobuf`. It keeps
  `core-model` pure Kotlin with no code generator and no Gradle protobuf plugin. Message classes are annotated
  with `@ProtoNumber`; numbers are never reused.
- Pure Kotlin modules (`core-model`) use the Kotlin JVM plugin; all others are Android libraries.
- The module dependency rules from `AGENTS.md` §3 are enforced by the `verifyModuleGraph` task, part of `check`.

## Consequences

- Changing a field number in a `@ProtoNumber` class breaks old notebooks; it needs a decision and a migration.
- Upgrading a version is a one-line change in the version catalog.
