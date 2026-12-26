# Nonocraft for Android and iPhone

A nonogram game: 1,500 hand-drawn levels, a new daily puzzle every day, a drawing studio with AI tools, and a community that shares its puzzles.

<p>
<img src="store/play/en/1-solve.png" width="180" alt="Solving a puzzle">
<img src="store/play/en/2-levels.png" width="180" alt="Levels">
<img src="store/play/en/5-draw.png" width="180" alt="Drawing a puzzle">
<img src="store/play/en/7-themes.png" width="180" alt="Themes">
</p>

Kotlin Multiplatform: the rules, data and screen state are written once in `shared/`; Android (Compose) and iPhone (SwiftUI) each have their own native look.

| Folder | What |
|---|---|
| `shared/` | Puzzle engine, game rules, server calls, ViewModels, tests |
| `androidApp/` | Android screens, ads, purchases, notifications |
| `iosApp/` | iPhone and iPad screens (XcodeGen project) |
| `audio/`, `icons/`, `store/` | Sounds, app icons and store images, with the scripts that make them |

## Android

Needs Android Studio with SDK 37. `gradle.properties` names the JDK on the owner's computer; on another one add `-Dorg.gradle.java.home=<your JDK>`.

```bash
./gradlew :androidApp:installDebug
```

A phone test like the store version, against the staging server:

```bash
./gradlew :androidApp:assembleRelease -Pnonocraft.env=staging -Pnonocraft.localReleaseTest=true
```

Debug builds use the staging server, release builds production.

## iPhone

Needs Xcode 27 and XcodeGen (`brew install xcodegen`).

```bash
cd iosApp && xcodegen generate && open Nonocraft.xcodeproj
```

App Store build: raise `APP_BUILD_NUMBER` in `version.xcconfig`, then `iosApp/release.sh` builds, signs and uploads it to App Store Connect. The iPhone app sells nothing for now: `iosApp/iosApp/Monetization/Shop.swift` switches Pro and the hint packs.

## Tests

```bash
./gradlew :shared:testAndroidHostTest
```

After a change in what the server sends, also run them against staging; this creates a throwaway account:

```bash
NONOCRAFT_API_TESTS=1 ./gradlew :shared:testAndroidHostTest
```

## Keys

Nothing secret is in this repository. The app builds without these files, with the feature switched off:

| File (not in git) | For |
|---|---|
| `secrets.properties`, `iosApp/Secrets.xcconfig` | RevenueCat's public key |
| `androidApp/google-services.json`, `iosApp/Firebase/…/GoogleService-Info.plist` | Notifications |
| `~/.gradle/gradle.properties` | Upload key for the store file |

Releasing is described in the backend repository, `docs/release.md`. Notes for changing the code are in `CLAUDE.md`.
