# Audio credits

All sounds in the app are synthesized by `generate_audio.py` in this folder (sine
oscillators, envelopes and a one-pole low-pass; no samples or third-party recordings).
They are original to Nonocraft, so no licence or attribution applies.

D§17 names Kenney.nl (CC0) for effects and Pixabay for the loop. These generated sounds
stand in for them (S22, 2026-12-20); if they are replaced, list each file's source URL
and licence below.

| File | What | Source |
|---|---|---|
| `sfx_fill` | cell fill | generated |
| `sfx_cross` | cross mark | generated |
| `sfx_mistake` | mistake | generated |
| `sfx_line_complete` | row or column finished | generated |
| `sfx_puzzle_complete` | puzzle solved | generated |
| `sfx_star` | star earned | generated |
| `sfx_hint` | hint | generated |
| `sfx_tap` | button tap | generated |
| `sfx_revive` | revive | generated |
| `sfx_chapter_unlock` | chapter finished / next chapter open | generated |
| `music_ambient` | 64 s ambient loop (Am9 – Fmaj7 – Cmaj7 – G6) | generated |

Outputs: Android `androidApp/src/main/res/raw/*.ogg` (Vorbis), iOS
`iosApp/Resources/Audio/` (`.caf` IMA4 effects, `.m4a` AAC loop). Regenerate with
`python3 audio/generate_audio.py` from `nonocraft_mobile/` (needs ffmpeg and macOS
`afconvert`).
