# Android CLI Integration

This document describes how Android CLI is integrated into the FakeStore Android project.
Android CLI is a command-line interface designed for agent-first Android development workflows.

## Overview

Android CLI standardizes core Android development competencies and provides an entry point to official
tools, skills, and knowledge. It covers the full development lifecycle: from project creation and SDK
setup to building, installing, running, profiling, and analyzing the app.

Official documentation: https://developer.android.com/tools/agents/android-cli

## Prerequisites

- Android SDK is configured in `local.properties` (`sdk.dir` points to the local SDK
  installation). This file is machine-specific and is not tracked by git.
- Android CLI is installed on the agent machine.

## Install the android-cli skill for the agent

To help the agent understand and use Android CLI, install the skill by running:

```bash
android init
```

This installs the `android-cli` skill, which gives the agent the context and knowledge needed to
use the `android` command correctly.

## Global configuration (.androidrc)

You can create a `.androidrc` file to automatically apply flags on every `android` invocation.

- **Windows:** `%USERPROFILE%\.androidrc`
- **macOS/Linux:** `~/.androidrc`

Example: set a default SDK path so you do not need to pass `--sdk` every time.

Windows (default installation path):

```bash
--sdk=%LOCALAPPDATA%\Android\Sdk
```

macOS / Linux:

```bash
--sdk=$HOME/Library/Android/sdk
--sdk=$HOME/Android/Sdk
```

## Key commands for this project

| Command | Purpose in FakeStore |
|---|---|
| `android preview` | Render Jetpack Compose `@Preview` composables to images without a device or Android Studio. Relevant previews exist in `MainActivity.kt`, `ProductItem.kt`, `LoaindgItem.kt`, and `ProductsList.kt`. |
| `android build` | Build the app (alternative to `./gradlew assembleDebug`). |
| `android install` | Install the app on a connected device or emulator. |
| `android run` | Build, install, and run the app on a connected device or emulator. |
| `android emulator` | Manage Android Virtual Devices (AVDs) for instrumentation testing. |
| `android device_hub` | Mirror and control connected devices in a desktop window. |
| `android screen` | Inspect live device screens and UI hierarchies from the terminal. |
| `android input` | Interact with live device screens and UI. |
| `android studio` | Connect to running Android Studio instances for semantic code analysis, Compose preview rendering, and dependency version lookups. |
| `android journeys` | Test the app with Journeys. |
| `android profiler` | Record system traces and capture heap dumps on a connected device or emulator. |
| `android analyze` | Analyze APKs, app bundles, and libraries (sizes, R8 metrics, keep rule warnings). |
| `android signals` | Investigate crashes, ANRs, and non-fatal issues from Firebase Crashlytics. |
| `android sdk` | Setup and manage the Android SDK. |
| `android info` | Show information about the current Android CLI environment. |

## Usage by agent

The following agents in `opencode.json` may benefit from using Android CLI:

- **fakestore-ui**: `android preview`, `android studio` — to verify Compose previews and UI layout.
- **fakestore-tests**: `android emulator`, `android journeys`, `android profiler` — for instrumentation testing and profiling.
- **fakestore-review**: `android analyze`, `android signals` — to inspect APKs and investigate crashes.
- **fakestore-master**: `android build`, `android install`, `android run` — to coordinate builds and deployments.

## CI/CD integration

Current GitHub Actions workflows (`.github/workflows/pr.yml` and `.github/workflows/deploy-beta.yml`)
use `./gradlew` directly for building, linting, testing, and assembling the APK.

Android CLI commands can be added to CI in the future if needed (for example, `android preview`
to generate preview images, or `android analyze` to inspect the built APK). No CI changes are
required at this time.

## References

- Android CLI documentation: https://developer.android.com/tools/agents/android-cli
- Android skills (GitHub): https://github.com/android/skills/tree/main/devtools/android-cli
- Android Knowledge Base: https://developer.android.com/studio/gemini/access-helpful-resources.md.txt
- Command reference: https://developer.android.com/tools/agents/android-cli/commands.md.txt
