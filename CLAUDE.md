# nonocraft_mobile

Kotlin Multiplatform app: `shared/` (domain, data, ViewModels, puzzle engine), `androidApp/` (Compose), `iosApp/` (SwiftUI, XcodeGen). Branch `kmp`. How to run, test and release: `README.md`. Architecture rules: `../CLAUDE.md`. Game rules and numbers: `../DECISIONS.md`, quoted here as (D§n); mirror its numbers in `shared/.../common/Constants.kt` (the server stays authoritative). What gets built next: `../TODO.md`. Reviews and release: `../LAUNCH.md`.

This file used to be a diary of finished work; read `git log -p CLAUDE.md` if you need how something was checked.

## What the design promises (read before building a screen)
The Android screens are the feature reference. **iOS no longer copies the Android layout**: same features and colours, but native SwiftUI with Liquid Glass (D§15).
- **Playground (home):** greeting, crystal counter with refill timer below cap, "Günün Bulmacası" card with past-days strip, current campaign level card, "Yarım kalan bölüm" resume card (size + % progress), offline random generator.
- **Random puzzle dialog:** sizes 5×5…15×15 free / up to 30×30 Pro (D§4), modes Classic / Hardcore / Colored (D§2).
- **Explore (Feed):** tabs Featured / Following / Newest / Most liked (D§10), create entry, post cards with like/comment/share/download, native ad every 6 posts (D§11).
- **Library:** Liked, Daily Adventure, Playlists (+ new list), Shared, Drafts, Solved, Downloaded.
- **Account / Profile:** avatar, stats row, Pro gold highlight, weekly top-3 badge, guest prompt to link an account.
- **Game:** timer (always shown), hearts (3 / 5 Pro), Place / Cross / Hint, revive sheet, game over and win dialogs with 1–3 star rating.
- **Settings:** theme (System, Dark, Light, AMOLED + Pro Cyberpunk, Retro Wave), app icon (Classic, Clue Grid, Paper, Prototype + Pro Synthwave, Gold Neon; see `icons/`), language (TR/EN), neon effects, wrong-move warning, sound effects, music, vibration, notifications, edit profile, password, delete account, privacy, terms, contact (`support@nonocraft.emreaydin.dev`).
- **Premium paywall:** monthly / yearly (trial, highlighted) / lifetime from RevenueCat, perks from D§3, restore.
- **Design Studio (crafting):** pen, eraser, fill, row / column fill, mirror (its state is named on every change), undo, up to 12 custom colours, sizes, local drafts, AI tools, publishing. Works offline except AI and publishing.

## Things to know before changing something
- Filled and crossed cells are final (a wrong cross costs a heart like a wrong fill) and a finished line crosses its remaining cells (`BoardLines`, `GameViewModel`); the stick's pace lives in shared `StickPacer`.
- Community posts always show the real drawing (D§10). Only levels and dailies (`PostItem.isOfficial`) hide it behind a `CoverPattern` until solved: `PostItem.showsPicture()`.
- `PuzzleOrigin` + `isAiColored` say how a drawing was made. The editor keeps them in its undo `Snapshot`, in `CraftDraft` and sends them on publish; `madeWith()` gives the label (`MadeWithLabel`), null when unknown and for levels and dailies. Any new way to fill the board must set the origin.
- `ChapterTheme` holds the 100 chapters (EN/TR name, emoji, colours), copied from the backend's `chapters.ts`: change both together; `AppTheme` has a Pro Gold theme.
- Levels and dailies never show what they are before they are solved (D§8). Show titles through `postTitle()` (Android) / `PostItem.displayTitle` (iOS), or `Puzzle.unnamedTitle()` while playing; never print `title` of an official puzzle directly.
- `PictureNames` (shared) translates picture names for the win dialog and lists (EN/TR); the app never asks the player to guess. A name missing from it still works but only in the language it was written in. Hand-made drawings bring their Turkish name from the server (`titleTr` → `PictureName`) and need no entry here.
- `AppLogo` (both platforms) is the neon cube recoloured by the theme (`ThemePalettes.logoMatrix`), and on light themes the Prototype cube without a background (drawn by `icons/generate_icons.swift`). It never follows the launcher icon. Android 12+ has its own launch screen in `values-v31/themes.xml`.
- `Appearance.matchingIcon/matchingTheme` decide when to offer an icon or theme along with the other: Gold ↔ Gold Neon, Light ↔ Prototype (`MATCHES`). The Prototype icon uses the Light theme's tokens; change both together.
- Colours of a whole drawing go through `ThemePalettes.pictureInks` (cards, thumbnails, avatars) or `gameInks` (board, clues): on Light a pale colour keeps its hue and only gets a bit darker. `boardInk` is for a single colour and turns white into the text colour. A puzzle in one black, white or grey ink is played in the theme's `primary`; its slate shows only in the finished picture.
- Daily calendar: `DailyCalendarViewModel` (month by month, `GET /daily/days` + `/daily/archive`), one page opened by tapping the home daily card (outside its buttons) and Library › Daily Journey (also its wide pane). Library detail no longer has a dailies list.
- Who may open a daily is `DailyAccess` (D§7): today and the last 5 days for everyone, older ones with Pro, never a day to come. The server applies the same rule.
- Chapter map pictures: `GET /puzzles/levels/solved?chapter=` → `CampaignRepository.solvedArt`, loaded per chapter shown; solved levels only.
- Android switches the launcher icon in `MainActivity.onStop`: switching while the app is open makes Android close it.
- Big boards: the per-cell accessibility nodes are built only while an accessibility service runs (`rememberAccessibilityEnabled`, iOS VoiceOver / Switch Control); tests pass `exposesCells = true`. The Android board is three layers (cells, clues, marks), so keep new animations in the marks layer. The game draft is saved 400 ms after the last move and at once on leaving.
- Bottom sheets that may not be dismissed use `rememberBusySheetState`: a `confirmValueChange` lambda that captures changing state makes the sheet slide in again on every change (`CraftingAiPanelTest`).
- Anything that couldn't be loaded shows `ErrorState` / `ErrorPage` (iOS `ErrorState` in a `CenteredScrollView`): nonogram picture and kind from shared `ErrorPicture.of(code)`, one main button, `compact` inside cards and sheets. It reloads by itself when the connection returns. No bare red text.
- AI runs in the background: the prompt sheet closes at once and `AiBoardProgress` covers only the board.
- Android's applicationId is `com.neilb.nonogram` (D§15), the namespace stays `com.neilb.nonocraft`: launch with `am start -n com.neilb.nonogram/com.neilb.nonocraft.MainActivity`. `google-services.json` must contain that id, otherwise the build leaves push off with a warning.
- Music plays only while a puzzle is open (`setInPuzzle` counts the open games, because the next level appears before the last one is gone). Language can be changed in Settings on both platforms: give every date `L10n.locale` (iOS) or `appLocale()` (Android), and draw system buttons with text ourselves, since they follow the phone.

### Playing
- Every board opens whole (`BoardViewport`), pinching out returns to it; there is no reset button. The stick moves in 8 directions.
- A colour with no cell left is in `GameUiState.finishedColors`: its button is crossed out and off, and the next open colour is picked by itself. The last colour is never crossed out (the win dialog opens), and a drag that finishes a colour stops there, so it can't cost a heart. Buttons and number keys go through `pickColor`.
- `EconomyRules.modesFor(...)` decides which modes a puzzle offers: Colored + Hardcore with 2 or more colours, Classic + Hardcore with one. Every mode dialog uses it.
- `GameViewModel` pauses its clock through `setScreenActive(false)`; the server checks the time, so never count while the screen is covered.
- `Generator.kt` is a line-by-line port of the backend's `procedural.ts` (same seed, same board): change both and their fixtures together.

### Keeping data fresh
- `ReloadSignal` fires when the connection returns or the app comes back after 2 minutes. A ViewModel that shows server data collects it and offers `suspend fun reloadAll()` for pull to refresh (`PullToReload` on Android, `.refreshable` on iOS). A failed refresh keeps what is on screen.
- `SessionCache` holds the last profile, wallet, campaign progress, playlists and library counts for an offline start; signing out clears it.

### Playing offline
- Downloads are Pro only (`DownloadPuzzle`, `DownloadDailies`, `RefreshAutoDownloads`). `GameViewModel` falls back to the saved copy, `RecordOfflineWin` queues the result, `SyncOfflineResults` sends it and then updates stars and progress. The queue is sent before a new online game starts.
- A game that started online and lost the connection is queued too; the server closes its open session with it.
- `WinNote` decides the text in the win dialog: ranking stars only for levels and dailies.

### Remote control (`/config`)
- `AppVersion.gate`: maintenance beats forced update beats optional update. Any 503 `MAINTENANCE` answer triggers a config check (`maintenanceAnswers`).
- `features.ads` off hides every ad, `features.social` off closes the feed and comments (`SOCIAL_OFF`), `features.ai` off hides the AI tools. Maintenance, forced update and social off were tried on staging on 2026-12-24.

### Usage statistics (D§18)
- Report with `TrackEvent(AnalyticsEvent.…)` from shared code only. `AnalyticsRepositoryImpl` decides whether anything goes out; the native `FirebaseAnalyticsSender`s only pass it on. The SDK is off by default in the manifest and `project.yml`.
- A new event needs a class in `AnalyticsEvent`, and a new kind of data also a line in the privacy policy (both languages) and `store/listing.md`. A new parameter must be registered in Google Analytics as a custom dimension.
- Never put an account id, puzzle id, name or typed text in an event.
- Crashlytics sits behind the same `AnalyticsSender.setEnabled`. Release builds upload the R8 mapping (Android) and the dSYM (iPhone, device builds only). Test on Android with `adb shell am crash --user 0 <pid>`, then reopen the app.

### AI in the editor
- `gate()` in `CraftingViewModel` decides between running, the paywall and an error. A Pro player never sees a lock: after a purchase the quota is asked again a few times, and `PRO_PENDING` covers the seconds until the server knows.
- Colorize sends at most 6 colours, the server's limit.

### Money
- Purchases: RevenueCat, app user id = our user id; prices only from the store. The Test Store shortens a trial to 5 minutes and a year to 1 hour, so Pro renews all the time there.
- Ads: `AdFrequency` holds the rules (D§11). Test units send no server callback, so staging grants through `ADS_STUB_REWARDS`; production must keep it off.
- **Don't configure an IDFA message in AdMob**: it would ask for tracking at launch instead of after the first win.
- iOS debug launch arguments: `-ump_eea YES`, `-ump_reset YES`, `-ump_test_device <id>`.

### Platforms
- Firebase files are gitignored: `androidApp/google-services.json`, `iosApp/Firebase/{Debug,Release}/GoogleService-Info.plist`. Without the Android one the build works and push stays off.
- Push: `AndroidPushMessaging` / `ApplePushMessaging` behind the shared `PushMessaging`. On iOS Firebase's app delegate hook is off, so `AppDelegate` passes Apple's token on, and the notification delegate uses completion handlers (the `async` forms crash when a tap starts the app). Try it with `xcrun simctl push booted com.neilb.nonocraft.staging <file.apns>`, app open and closed.
- iOS glass goes through the wrapper in `iosApp/iosApp/Core/`; only that file checks `#available(iOS 26, *)`. Minimum iOS 18.
- Tokens live in the Keychain / Keystore (`SecureStorage`). Only a 401 or `SESSION_EXPIRED` signs a player out, never a network error.
- Sounds are generated by `audio/generate_audio.py` (our own, no licence needed). Music is on by default and plays only with a puzzle open.
- Release builds are shrunk by R8 (`androidApp/proguard-rules.pro`): try a new library in a release build, not only in debug.

### Open, not needed for the release
- iOS: a sheet that is already open isn't covered when a check in the foreground blocks the app.
- If the app dies during an AI request, the player loses that use: the server would have to keep the last result for a few minutes.
