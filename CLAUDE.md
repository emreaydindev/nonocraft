# nonocraft_mobile

Kotlin Multiplatform app: `shared/` (domain, data, ViewModels, puzzle engine), `androidApp/` (Compose), `iosApp/` (SwiftUI, XcodeGen). Branch `kmp`. Architecture rules live in `../CLAUDE.md`. Game rules and numbers live in `../DECISIONS.md`; items below reference its sections as (D§n). Mirror its numbers in `shared/.../common/Constants.kt` (the server stays authoritative).

## What the design promises (read before building a screen)
The Android screens are the feature reference. **iOS no longer copies the Android layout**: same features and colours, but native SwiftUI with Liquid Glass (D§15).
- **Playground (home):** greeting, crystal counter with refill timer below cap, "Günün Bulmacası" card with past-days strip, current campaign level card, "Yarım kalan bölüm" resume card (size + % progress), offline random generator.
- **Random puzzle dialog:** sizes 5×5…15×15 free / up to 30×30 Pro (D§4), modes Classic / Hardcore / Colored (D§2).
- **Explore (Feed):** tabs Featured / Following / Newest / Most liked (D§10), create entry, post cards with like/comment/share/download, native ad every 8 posts (D§11).
- **Library:** Liked, Daily Adventure, Playlists (+ new list), Shared, Drafts, Solved, Downloaded.
- **Account / Profile:** avatar, stats row, Pro gold highlight, weekly top-3 badge, guest prompt to link an account.
- **Game:** timer, hearts (3 / 5 Pro), Place / Cross / Hint, revive sheet, game over and win dialogs with 1–3 star rating.
- **Settings:** theme (System, Dark, Light, AMOLED + Pro Cyberpunk, Retro Wave), app icon (Classic, Night + Pro Neon Cube, 8-Bit, Synthwave, Gold Crown), language (TR/EN), neon effects, wrong-move warning, sound effects, music, vibration, notifications, edit profile, password, delete account, privacy, terms, contact (`support@nonocraft.emreaydin.dev`).
- **Premium paywall:** monthly / yearly (trial, highlighted) / lifetime from RevenueCat, perks from D§3, restore.
- **Crafting (create puzzle):** editor with local drafts on both platforms (S6); publishing still missing.

## Core MVP (do these first)
The app's frame is real (auth, game board and engine, economy, Pro, ads, layouts, accessibility, TR/EN), but most screens around the game still show demo or mock data. Finish this section before any polish item below. Findings from a code read on 2026-11-26 against the design above and `DECISIONS.md`.

1. - [x] **Daily Play is broken:** the Playground opens `daily-today-20` / `daily-<date>-20` (`PlaygroundScreen.kt`), which `GetPuzzle` sends to `GET /puzzles/:id` → `PUZZLE_NOT_FOUND`. `DailyRepository` / `DailyApiService` exist but nothing uses them: add use cases for today, a date, the calendar and the streak; start the game from the daily puzzle's real id with `localDate`. Same on iOS.
   2026-11-26: game ids `daily-today` / `daily-<date>` resolve through `GetDailyPuzzle`; today and a Pro past day checked on the iOS 27 sim and Resizable_37 (read-only instance on emulator-5558). Streak comes from the wallet (no separate use case).
2. - [x] **Home shows demo values:** `PlaygroundUiState` hardcodes "current level 3", a 10×10 draft at 60 % and "daily not solved". Read the current level from `GET /puzzles/levels/progress`, today's solved state from the daily API and the resume card from the local draft (hidden when there is none). Guests need the same once anonymous accounts land.
   2026-11-26 (S2): level from `CampaignRepository` (shared `StateFlow`, a win reloads it), daily from `GET /daily/days`, resume card from `GameDraftRepository` (one local draft, hidden without one; nothing writes drafts until S4). Guests show level 1. Checked on Resizable_37 (emulator-5558) and the iOS 27 sim: level 1 → 2 → 3 with the same account; resume card hidden. The card with a draft is only unit-tested.
3. - [x] **Campaign progression:** a win never advances the level. Add "Next level" on the campaign win screen, the current level from progress, locked levels ahead. Then the chapter map:
   2026-11-26 (S2): first part done. "Next level" + "Back" on the campaign win dialog (replaces the game, same mode), shown once the server progress confirms the next level is open; a level after the current one ends in `LEVEL_LOCKED`. Checked on both platforms; the lock is only unit-tested (no UI reaches a locked level before the chapter map).
   - [x] Campaign **chapter map** (10 chapters × 15) in the current neon style; chapter unlock and bonus.
   2026-11-26 (S3): "Chapter map" on the home level card opens it: chapter chips (locked ones can be viewed), chapter card (levels, stars, bonus or "finish chapter N"), winding path with solved / current / locked nodes and best ratings; tapping an open node starts it. Progress comes from the server's `chapters`, derived locally for guests (chapter 1, level 1). The win dialog shows "Chapter N complete! · +1 hint" and the wallet reloads. Shared `CampaignMapViewModel` (follows the player into a newly opened chapter), tested by `CampaignProgressTest` and `CampaignMapViewModelTest`. Checked on Resizable_37 (emulator-5558) with a throwaway account: finished chapter 1 by playing level 15 from the map → bonus line, hints 3 → 4, chapter 1 "bonus collected", chapter 2 open at level 16, chapter 3 "Finish chapter 2 to unlock". iOS 27 sim: map, level 5 from the map → win → map moved on. Not checked: the iOS win dialog's chapter line, TR and large text on the new screen, two-pane widths beyond the 480/640 caps.
4. - [ ] **Daily calendar:**
   - [x] Daily: today card, past-days strip (archive Pro-only), streak + auto freeze display. Past days show solved / missed from `GET /daily/calendar`; a free player tapping a past day gets the Pro upsell (archive is Pro, D§7). Library › Daily Adventure lists the same.
   2026-11-26: strip and Library from `GET /daily/days`; free past-day tap opens the paywall (not checked in the app with a free account); Daily Journey checked on both platforms, phone and two-pane. Library cards show an empty board (no spoiler) and no solved mark yet.
5. - [x] **Resume and pause:**
   - [x] Resume draft game: persist the board on every move and on background; restore after process death.
   The game timer runs in `viewModelScope` and keeps counting while the app is in the background or the screen is covered; pause it on background / leaving the screen (it also feeds the server's "impossible time" check).
   2026-11-27 (S4): `GameViewModel` writes the draft on every move and on `setScreenActive(false)` (grid, time, mistakes, hints, mode, puzzle id, session id, settled cells; the solution for random boards). Online drafts continue in their own session (`GET /sessions/:id`), which stays open while the draft exists, so the server's time check, revives and hints match; a closed session drops the draft and starts over. The resume row and the level card's Continue open the draft with a resume flag (draft's mode, random board back); Android keeps the flag in the saved state for process death. The timer counts only while the game is on top with the app active (Android `LifecycleResumeEffect`, iOS scenePhase + appear). Tested by 10 new cases in `GameViewModelEconomyTest`. Checked on Resizable_37 (emulator-5558, 5556 was offline) with level 16: background 30 s didn't count, `am kill` in the background brought the game back with board, hearts and hints, a win in the resumed session counted on the server (+4 stars) and cleared the draft; random 10×10 resumed with the same board. iOS 27 sim with level 6: timer 00:22 → 00:25 over ~45 s away, terminate + relaunch → resume card → board, hearts and time back, win confirmed (+2 stars). Not checked: iOS 18.2 (no new APIs), the revive sheet across a process death (unit-tested only), hints used before a resume on the server's rating (the session counts them, so they match).
   - [x] Random 5×5 can come out as an empty board (all clues empty; seen on Android 2026-11-27). Belongs to the shape generator (#6). Fixed in S5: boards outside 25–75 % fill are rejected.
6. - [x] **Random levels from shapes:**
   - [x] Offline random generator with procedural shapes (noise, symmetry, sine waves, geometry); never costs crystals, gives no ranking stars. Today `domain/engine/Generator.kt` only makes a smoothed random blob (same as the backend). Keep the line-solvable repair step.
   2026-11-27 (S5): `Generator.kt` is a line-by-line port of the backend's `procedural.ts`: four families (noise islands, folded/kaleidoscope/rotational symmetry, wavy stripes / interference / ripples, geometric primitives alone or combined), the seed picks the family, repair flips with a small budget first so the shape survives, fill kept at 25–75 %. Same PRNG and only exact arithmetic (polynomial sine), so a seed gives the same board in the app and in fallback dailies; `GeneratorTest` pins the backend's fixtures and passes on JVM and Kotlin/Native, and checks every family at 5…30 is line-solvable. The dialogs are unchanged. Checked on Resizable_37 (emulator-5558; 5556 offline) in airplane mode: 5×5 (non-empty, solved, "no ranking stars") and 15×15; iOS 27 sim: 10×10 random. Not checked: the shape seen in the app after solving a big board (shapes were reviewed as text renders), iOS offline.
7. - [ ] **Posting:**
   - [x] **Crafting editor**: grid (mono + colour palette), size picker (free ≤ 15, Pro ≤ 30), undo/redo, mirror, fill, live solvability check, title/description, drafts. Explore's create entry leads here.
   2026-11-27 (S6): shared `PuzzleEditor` (paint, flood fill, mirror off / left–right / top–bottom / both, resize keeping the overlap, line-solver check with the cells that need guessing), `CraftDraftStore` (local JSON list, max 50) and `CraftingViewModel` (one undo step per stroke, 100 steps, size gate with paywall, 200 ms debounced check off the main thread, autosave on leave/background, `Open` only counts once so the paywall round trip keeps the board). Native screens on both platforms: light "paper" board, tools, 8-colour palette, size chips with Pro lock, title/description, drafts sheet; two-pane on wide windows. EN + TR. Tested by `PuzzleEditorTest` (6) and `CraftingViewModelTest` (8). Checked on Resizable_37 (emulator-5558; 5556 offline) as a guest: mirrored drag strokes, colour mode, ambiguous marks, 20×20 lock → paywall → back with the board kept and autosaved, title + background + `am kill` → draft back from the drafts sheet, tablet two-pane. iOS 27 sim with a Pro account: 4-way mirror stroke, fill, 30×30 (no locks), undo, drafts sheet and a saved draft after relaunch. Not checked: iOS 18.2 (no new APIs), TR and large text on the new screens, the iOS paywall sheet from a free account, iPad two-pane.
   - [ ] **Publish** (S7): title/description sheet, `POST /puzzles` (uniqueness required), owner drafts on the server. Library › Drafts should list the local crafting drafts (`CraftDraftRepository`) and open them with `Route.Crafting(draftId)` / `AppRoute.crafting(draftId:)`.
   - [ ] Editor accessibility: the board is one screen-reader node (no per-cell drawing for TalkBack/VoiceOver) and the palette swatches and cells don't show the colour-blind `PaletteGlyph` shapes.
   - [ ] Editor palette is a fixed 8 colours; no custom colours or palette editing.
8. - [ ] **Explore with real data:**
   - [ ] Feed tabs wired to the real endpoints (TODO in `FeedViewModel.kt`); comments screen; report sheets; block user.
   - Every tab loads the same `getPuzzles(type = community)` list, and the Today / Week / Month range only reloads it.
   - Like and follow only flip local state (`FeedViewModel.toggleLike/toggleFollow`, same in `ProfileViewModel`). Call `POST /puzzles/:id/like` (it toggles) and `POST/DELETE /users/:id/follow`. `PuzzleApiService.unlikePuzzle` calls `DELETE /puzzles/:id/like`, a route that doesn't exist.
   - Comments are hardcoded in `FeedViewModel`, `ProfileViewModel` and `LibraryDetailViewModel`: list, post, delete, like and report through `SocialApiService` / `PuzzleApiService`.
   - Paging (infinite scroll) and pull to refresh; the list loads one page today.
   - Download on a post is a `TODO` (see Offline downloads).
9. - [ ] **Playlists:** `PlaylistRepository` + `PlaylistApiService` exist with no use cases. Playlists in Explore, Profile, Library and Library detail are hardcoded ("My Favourites", "Hard Puzzles", "Pixel Art"), and "create and add" only appends locally. Create, rename, delete, add / remove a puzzle, playlist detail.
10. - [ ] **Library with real data:** `LibraryViewModel` and `LibraryDetailViewModel` have no data source at all; every category (Liked, Shared, Drafts, Solved, Downloaded, Daily Adventure) shows mock posts. Liked and Solved need backend lists (backend Core MVP); Shared = own puzzles; Drafts and Downloaded are local / own.
11. - [ ] **Profiles with real data:** `ProfileViewModel.loadUserPosts(userId)` ignores the id and shows mock posts. Load the user (`GET /users/:id`), their puzzles (`GET /puzzles/user/:id`), follow state and stats.
   - [ ] Account stats + avatar loading (Coil / `AsyncImage` with cache) and avatar upload; follow lists; public profile; playlists CRUD.
12. - [ ] **Settings that do nothing:** neon effects, vibration, sound and wrong-move warning are screen-local `remember` state on Android (reset when you leave, read by nothing); notification switches likewise never reach `/notifications/preferences`. Store them in shared (multiplatform-settings) and apply them on both platforms. Wrong-move warning defaults to **on** (D§2); the code defaults to off. The "Music" switch (D§17) is missing.

## To-do: staging (internal beta / TestFlight against staging API)

### Identity, guest and language (D§12, D§14, D§15)
- [ ] iOS bundle id → `com.neilb.nonocraft` in `project.yml` (staging config `com.neilb.nonocraft.staging`); Android keeps `com.neilb.nonocraft` (+ `.staging` flavour).
- [ ] Silent anonymous account on first launch (`/auth/anonymous`), device secret in Keychain / Keystore; upgrade on sign-up; merge flow + confirmation UI when logging into an existing account.
- [ ] After a guest buys Pro: gentle "link your account" sheet.
- [ ] Email verification inline sheet on first Publish/Comment (6-digit code, one-time-code autofill); handle `EMAIL_NOT_VERIFIED`.
- [ ] Sign in with Apple on iOS (required alongside Google); Google sign-in on iOS.
- [x] Localization TR + EN: Android `strings.xml` (`values/` EN, `values-tr/`), `AppCompatDelegate.setApplicationLocales` + `locales_config.xml`, language row in Settings; iOS `Localizable.xcstrings`, link to iOS per-app language settings. Shared code returns enums/codes, never text. Replace hardcoded `tr-TR` date formats with locale-aware ones. Done 2026-11-19:
  - Shared returns `ErrorCode` (`AppError`) and enums (`FeedTab`, `TimeRange`, `LibraryCategory`, `Difficulty`), timestamps as epoch millis; native `DisplayText` maps them per screen. Mock content is English.
  - Both platforms use the same keys (Android names; iOS converts `%1$s`→`%1$@`, `%1$d`→`%1$lld`), plurals where counts appear. Board speech, colour names, cell actions and tutorial cells read identically on TalkBack and VoiceOver in each language.
  - Android: Settings › Language (System / Türkçe / English) via `AppCompatDelegate`. iOS: Settings › Language opens the app's page in iOS Settings.
  - Dates follow the app locale (daily card, relative times); the daily key stays `yyyy-MM-dd` in a fixed locale. Capitals in display text use the app locale (`uppercaseForDisplay()`, `uppercased(with: .current)`), so Turkish reads "ÖZELLEŞTİRME".
  - Checked in EN and TR at 200 % font on Android (Resizable_37: onboarding, auth, tutorial, playground, random dialog, explore, collection, liked, profile, paywall, settings and its subscreens, language and delete dialogs, game, win and game-over), and at the largest accessibility size on iOS 27.2 and 18.2 (`AccessibilityAuditTests` with `AX_LANG=en|tr`, main screens plus the game board). Fixed on the way: the random dialog's close button was squeezed by the title; long Turkish words broke mid-word on iOS library cards and settings rows (the icon now sits above the text at accessibility sizes, and on iOS 18 the row value goes under the title).
  - Not covered: the backend still sends Turkish messages and no error `code`, so errors fall back to the HTTP status until it sends codes. Store listings, push texts and server-side content are out of scope here.

### Gameplay and economy (D§1, D§2, D§7, D§8)
- [x] Economy layer in shared: wallet (crystals + refill time, hints, freezes), play sessions, revive, hint, fail; replace demo values in `PlaygroundUiState`. Done 2026-11-25:
  - `EconomyRepository` (wallet `StateFlow`, refill countdown from server time), play-session use cases (start / hint / revive / fail / complete / abandon) and `EconomyRules`; `GameViewModel` drives the phases `NO_CRYSTALS`, `PLAYING`, `OUT_OF_HEARTS`, `FAILED`, `WON` and emits `Revived` / `HintRevealed` / `Rated`. The server stays authoritative. Tested by `EconomyRepositoryTest`, `GameViewModelEconomyTest` and the staging contract test (`StagingApiIntegrationTest`).
  - Offline games (random generator, no session) keep hearts but never cost crystals, have unlimited hints and no revive.
- [x] Hearts 3 / 5 Pro; revive sheet (rewarded ad for free, free once for Pro); Hardcore = no hearts, no hints. The ad button is disabled ("coming soon") until AdMob lands; giving up online costs 1 crystal and says so on game over. A mode sheet (Classic / Hardcore, plus Colored for puzzles with ≥ 2 colours) comes before feed, library and profile puzzles.
- [x] 0 crystals: block starting online puzzles with a sheet (timer, watch ad +1, go Pro, play random offline). Go Pro opens the paywall over the sheet; Play random replaces the blocked game with an offline 10×10.
- [x] Hints inventory UI, out-of-hints sheet (ad +1, hint packs, Pro). Hint packs and the ad wait for RevenueCat / AdMob.
- [x] Star rating 1–3 on the win screen and campaign map; ranking stars earned. Win screen and ranking stars done (the wallet strip shows the stars total); the chapter map shows each level's best rating (S3, 2026-11-26).
  - Checked 2026-11-25 on Android (Resizable_37) and iOS 27 / 18.2 against staging with a throwaway account: hearts and mistakes, re-tapping the same wrong cell is free, revive sheet can't be swiped away, give up → game over with the crystal lost, 0-crystal sheet with live timer, out-of-hints sheet, paywall from both sheets, Play random, Hardcore (no hearts or hints, one mistake ends it), win with 2 stars after a hint. EN and TR at 200 % font on Android (random dialog, game HUD, mode / revive / out-of-hints sheets, game over, win); iOS at the largest accessibility size through `AccessibilityAuditTests` (EN and TR on iOS 27 and 18.2, all passing; the tests now go through the mode sheet). Fixed on the way: the mode sheet opens full height at accessibility text sizes so both modes and Play stay visible.
  - Screen-reader labels and announcements for hearts, crystals, timer, hints, stars, revive, hint used and rating use the same keys and text on both platforms. Not covered: Pro (free revive, 5 hearts, unlimited crystals) needs RevenueCat; the iOS hearts element in the toolbar is under 44 pt tall (system toolbar sizing).
- [ ] Offline downloads: free 10, Pro 50 auto (Wi-Fi) + 200 manual; queued results synced idempotently.
- [ ] Android phone: a 15×15 board runs off the right edge (13 of 15 columns visible on Resizable_37 phone, seen 2026-11-27 in S5); fit boards up to 15×15 to the width.
- [ ] Big boards (≥ 16×16): pinch-zoom, pan, sticky clues, minimap; drag-fill stays precise when zoomed.
- [ ] Wrong-move warning setting; mistake feedback animation.
- [ ] TR `library_level_count` says "%d Bölüm" for levels, but "Bölüm" now means chapter on the map; use "seviye".

### Creation and AI (D§4, D§5)
- [ ] AI generate from prompt (stream with progress), photo-to-puzzle (camera/library picker, crop), AI colorize (Pro), AI hint for unsolvable drawings; quota chips from `GET /ai/quota`, upsell when exhausted.

### Social (D§9, D§10, D§13)
- [ ] Leaderboard screen: Weekly / Monthly / All-time / Following, own row pinned.
- [ ] Share: branded image card (logo watermark, @creator, link) + link to `nonocraft.emreaydin.dev/p/{id}`; deep links (`applinks:` and Android `autoVerify`, `nonocraft://p/{id}`), signed-out and unknown-id cases.

### Monetization (D§3, D§11)
- [x] RevenueCat: offerings, purchase, restore, entitlement listener, trial eligibility, hint packs; app user id = our user id (incl. anonymous). Done 2026-11-26 on both platforms with the RevenueCat Test Store (products per D§3, entitlement `pro`, offering `default` with the three Pro packages; hint packs are fetched by id outside the offering). Backend verifies the webhook (Bearer secret, idempotent on event id).
  - iOS 27 (throwaway account): failed purchase → "didn't go through"; yearly trial → Welcome, Account banner "You're Pro", 5 hearts and unlimited hints in game (server allowed hints beyond the inventory). Staging got `INITIAL_PURCHASE` → activated and, 5 minutes later, `RENEWAL` → activated (Test Store shortens a trial to 5 min and a year to 1 h).
  - Android (Resizable_37, account `emre`): `hints_15` → +15 hints, sheet closes, `NON_RENEWING_PURCHASE` → hints_granted; failed and cancelled purchases show their messages; Restore without Pro → "No Pro purchase was found".
  - Trial eligibility follows the store: the Test Store dropped the trial for `emre` after the hint pack (its rule counts any purchase). Set the yearly product's trial eligibility to "didn't have any subscription yet" if the dashboard offers it.
  - Android Pro (fresh throwaway account, trial offered): Lifetime "Buy once" → Welcome, "Lifetime Pro is active on this account", Account "You're Pro"; `NON_RENEWING_PURCHASE` → lifetime_activated, `users.is_premium` 1 with no expiry, `premium_transactions` row. The same account signed in on iOS 27 shows "You're Pro", the Lifetime Pro card and ∞ crystals, so Pro follows the account across platforms.
  - Not covered: restore of an active Pro subscription on a fresh install, refunds/expiry webhooks, anonymous accounts (not built yet). Real App Store / Play products come with the production to-do.
  - Login takes an email only: the backend's `/auth/login` looks users up by email, although both apps label the field "Email or username", so a username gets "Wrong email or password".
- [x] Paywall: prices from the store only (remove hardcoded ₺ values), yearly highlighted with trial, Terms/Privacy links, manage subscription. Done in code: no hardcoded prices; without products it shows "Prices couldn't be loaded from the store." with Retry, plus Restore, Terms and Privacy. Checked on Android (Resizable_37) and iOS 27 / 18.2 in EN and TR (200 % font on Android; the largest accessibility size on iOS 27, where a Turkish heading broke mid-word and was fixed). With Test Store products (2026-11-26): monthly / yearly (best value, 48% off, 7-day trial) / lifetime with store prices on both platforms; Pro users get the Pro card with Manage subscription. Fixed: Android squeezed the yearly price beside the trial line; an earlier failure stayed visible after a successful purchase.
- [x] AdMob: rewarded (revive / crystal / hint, SSV with user id + `custom_data`), interstitial with the D§11 frequency rules, native ads in Explore; none for Pro; no banners. Done 2026-11-25 with Google test ad units:
  - Backend verifies AdMob SSV (ECDSA keys, user id + `custom_data` = claim ref, idempotent on transaction id). Staging also grants through `ADS_STUB_REWARDS=true` because test units send no SSV; production must keep it off.
  - Checked on Android (Resizable_37) and iOS 27 against staging: out-of-hints ad → +1 hint (sheet closes, reward announced), revive ad → back with 1 heart; `ad_rewards` rows `granted`. Interstitial on the 3rd/6th win (not in the first session, ≥ 4 min apart, never on dailies, `AdFrequency`). Native ad card every 8 posts (list and two-pane), AdMob's validator reports no implementation issues. Ads are shown on the main thread (the shared scope runs on Default).
  - Not verified: Pro hides ads (Pro gating is in shared `AdFrequency` / economy rules and Pro was verified on iOS, but no Pro session played through an interstitial point), real SSV callbacks (need a real ad unit), crystal ad from the 0-crystal sheet on iOS (same code path as hint and revive).
- [x] Google UMP consent on first launch; iOS ATT prompt after the first win. Done 2026-11-25: UMP form shown on first launch with EEA debug geography on both platforms, "Ad privacy options" row in Settings only when UMP requires it; ATT asked after dismissing the first win (only while undecided), text in EN and TR (`InfoPlist.xcstrings`).
  - Caveat: Google's sample publisher has an IDFA explainer message, so on iOS (27 and 18.2) UMP itself shows "Our app wants to stay free…" and then the ATT prompt at launch, inside and outside the EEA. Our after-win request then sees ATT as decided and does nothing. **Do not configure an IDFA explainer message in the real AdMob account** if ATT should come after the first win.
  - Debug launch arguments (iOS): `-ump_eea YES`, `-ump_reset YES`, `-ump_test_device <id>`.

### Platform features
- [ ] Themes from shared tokens (ARGB `Long`); remove iOS forced `UIUserInterfaceStyle: Dark`; Pro themes locked.
- [ ] Alternate app icons (iOS `CFBundleAlternateIcons`, Android `activity-alias`); Pro icons locked.
- [ ] Push: FCM both platforms, permission after the first daily solve, register with time zone/hour/locale, unregister on logout, notification settings.
- [ ] Remote config / force update from `/config` at splash; maintenance message; AI kill switch hides AI entry points.
- [ ] Sound (D§17): pick ~10 SFX from Kenney.nl (CC0) and one ambient loop from Pixabay; keep sources in `audio/CREDITS.md`; convert to `.caf`/`.m4a` (iOS) and `.ogg` (Android), < 3 MB total.
- [ ] Audio player per platform behind one shared `SoundEffect` enum: iOS `.ambient` session, Android `SoundPool` + `MediaPlayer` with audio focus; music pauses in background.
- [ ] Settings: "Sound effects" (default on), "Music" (default off), "Vibration"; haptics on fill, mistake, win.
- [ ] Win celebration (Lottie on Android, native animation on iOS) + picture reveal.

### iOS native redesign (D§15)
- [x] Deployment target iOS 18 in `project.yml` (D§15).
- [x] Build the shared glass wrapper in `iosApp/iosApp/Core/` (`GlassSurface` / `.appGlass(in: shape)` modifier + `AppGlassButtonStyle`): iOS 26 `glassEffect` / `.buttonStyle(.glass)` (and `GlassEffectContainer` for grouped elements), fallback `.ultraThinMaterial` + same shape/stroke on iOS 18–25, solid background when Reduce Transparency is on. Only this file checks `#available(iOS 26, *)`.
- [x] Rebuild screens natively for the iOS 26 look: system `TabView` bottom bar, `NavigationStack`/`NavigationSplitView` with system back buttons and toolbars (no custom top bars replacing them, e.g. retire `ScreenTopBar` where a toolbar fits), native sheets with detents, SF Symbols, large titles where fitting; keep neon accent colours and Chakra Petch for display text. Custom glass only through the wrapper.
- [x] Check every screen on an iOS 18 simulator as well as iOS 26 (fallback look, no missing APIs).
- [x] Game screen: glass control bar floating over the board; board stays opaque and high-contrast.
- [x] Respect Reduce Transparency / Increase Contrast (glass falls back to solid).

### Adaptive layout: iPhone Duo, foldables, iPad, tablets (D§15)
- [x] iPhone Duo (small outer screen + large inner screen, the lit screen follows the hinge): no fixed sizes; check every screen closed, half-open and open in the simulator. (Checked on the iPhone Duo simulator, iOS 27.2: outer 466×678 pt with the status bar at the trailing edge, inner 951×669 pt landscape, also lit when half-open.)
- [x] Game board rescales on a screen switch mid-game without losing state; clues readable on the outer screen. (Checked with the 5×5 feed puzzle. Clues are half a cell with an 8 pt floor, so boards of 15×15 and up get small clues on the outer screen until big-board zoom lands.)
- [x] iOS inner screen / iPad: landscape + two-pane layouts (Explore list + preview, Library sections + content, board + controls side by side), sidebar-adaptable tab bar. Phones stay portrait. (Checked on iPad; the Duo inner screen only through an iPad window of similar size, since the installed simulator runtime can't run the iPhone Duo.)
- [x] Android tablets / foldables: landscape + two-pane layouts (navigation rail, Explore list + preview, Library sections + content, board + controls side by side). Checked on the Resizable emulator in tablet and foldable modes.
- [x] iPad: support multitasking resizing (no `UIRequiresFullScreen`).
- [x] Android: `WindowSizeClass`, foldables incl. table-top posture (`WindowInfoTracker`), Chromebooks, config changes without state loss. (Table-top covered by `GameBoardLayoutTest`, since the emulator has no hinge sensor; desktop windowing mode isn't available on the AVD, so freeform sizes were checked with `wm size`. Keyboard and mouse play the board.)
- [x] iOS: Dynamic Type to the largest sizes.
- [x] Android: font scale to the largest sizes (checked every screen at 200 %).

### Quality
- [ ] Android: edge-to-edge, predictive back, system bars per theme, `data_extraction_rules.xml` excluding tokens, 16 KB page size.
- [ ] iOS: `PrivacyInfo.xcprivacy` (+ SDK manifests), `DEVELOPMENT_TEAM`, launch screen with logo.
- [ ] Tokens in Keychain / Keystore-backed storage; cleared on logout and deletion.
- [ ] Network edge cases: offline banner, retries, 401 → refresh once → re-auth, 429, 5xx, maintenance.
- [ ] Process death mid-game, mid-purchase, mid-AI-generation.
- [x] Accessibility: VoiceOver/TalkBack for cells and clues, non-drag input, colour-blind patterns, Reduce Motion disables neon. Done 2026-11-19:
  - Every screen has labels, roles, headings and selected states. Checked on Android (Resizable_37) through uiautomator dumps and accessibility-action walkthroughs, and on iOS (iOS 27 iPhone) with `AccessibilityAuditTests` (prints each tree and runs Xcode's audit).
  - Game board: one screen-reader node per clue line and per cell (`BoardSpeech`, `BoardSemantics.kt`, `GameGridArea.swift`), with fill (per colour) / cross / clear actions, a cursor stick with move actions (adjustable on iOS), and announcements for a lost heart, the win and game over. iPad hardware keyboards play like Android. Tested by `BoardSemanticsTest` (Android) and `NonocraftTests/BoardAccessibilityTests` (iOS, on iOS 27 and 18.2), and end to end on the Frame post.
  - Colour-blind shapes per palette colour on cells, clues and swatches (`PaletteGlyph`). A Settings switch, saved on the device, defaults to the system colour correction / Differentiate Without Colour. Checked on both platforms.
  - Reduce Motion / Remove animations stops the looping intro animations (tutorial hand, onboarding sample, splash dots). The game has no glow or win animation to turn off.
  - Contrast: TextSecondary #A0A0A0 and TextMuted #8E8E8E pass 4.5:1 on every surface; brighter on iOS with Increase Contrast.
  - Touch targets: nothing under 48 dp / 44 pt except board cells (sized by the puzzle; the stick and cell actions cover them) and the system iOS toolbar buttons.
  - Not checked: real TalkBack gestures (adb taps go past touch exploration), the Accessibility Inspector (its target picker can't be driven), VoiceOver announcements by ear, and a physical iPad keyboard.
- [ ] Remove `ExampleUnitTest`/`ExampleInstrumentedTest`; tests for ViewModels, mappers, economy rules. Economy rules are covered (`EconomyRepositoryTest`, `GameViewModelEconomyTest`, staging contract test), plus `PuzzleUiMapperTest`; the example tests and the other ViewModels are still to do.

## To-do: production (store release)
- [ ] `Constants.API_URL` hardcoded to staging → flavours / Xcode configurations (debug/staging → staging API, release → production).
- [ ] Android release: signing, R8 rules (Ktor, kotlinx.serialization, Koin), Play App Signing, upload key backup, AAB, shared version scheme.
- [ ] iOS release: team id, App Store Connect record for `com.neilb.nonocraft`, capabilities (Push, Associated Domains, Sign in with Apple, In-App Purchase), Release framework, dSYMs.
- [ ] Crash reporting (Crashlytics or Sentry) and funnel analytics (onboarding → first solve → paywall → purchase).
- [ ] Store listings TR + EN: screenshots for every required size (iPhone 6.9"/6.5", iPad 13", Play phone/tablet/foldable), preview video, keywords, Puzzle category, age rating questionnaire (UGC + ads), support URL, marketing URL.
- [ ] App Privacy (Apple) and Data Safety (Play) matching the shipped SDKs (RevenueCat, AdMob, FCM, crash reporting).
- [ ] Review notes + demo account with Pro.
- [ ] Store products per D§3 (subscription group, trial, TRY prices, Family Sharing off, hint packs).
- [ ] Play closed testing: ≥ 12 testers for 14 days before production access (personal accounts) — start early.
- [ ] Performance: cold start < 2 s, smooth 30×30 board at 60/120 fps, low-end Android (minSdk 24), app size.
- [ ] Final edge cases: first launch offline, session expired after months, clock changes, low storage, pending purchases (Ask to Buy), refund revoking Pro, subscription expiring mid-session, deleting an account with an active subscription.
