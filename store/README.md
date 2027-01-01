# Store images

`play/{en,tr}/`: Google Play feature graphic (1024x500) and 8 phone screenshots (1080x1920), in upload order. `tablet-7/` (1080x1920) and `tablet-10/` (1920x1080) hold the same 8 scenes with tablet screens. `play/icon-512.png`: Play icon.

**Keep the Play pictures grown-up.** On 2027-01-01 Google rejected the app because the page looked made for children while our target age is 13+. So on Play: dark, quiet colours, real app screens, pictures like a samurai helmet, lighthouse, chess or compass. No cute animals, toys, sweets or candy colours, also not inside the screenshots.

`app-store/{en,tr}/iphone/` (1206x2622, used for every iPhone) and `ipad/` (2064x2752): 7 scenes for the App Store, in upload order. No theme scene there: extra themes are part of Pro, and the iPhone app sells no Pro for now. Texts: `app-store.md`.

`source/`: how they were made.
- `gen_play.py`, `gen_play_tablet.py`: the Play scenes (phone and banner / both tablets). `wall_play.json` and `art_play.json` hold the level pictures behind them; their app screens are `screens/play_*` (rename `play_` to `c_`). `logo.png` is `play/icon-512.png`.
- `blocks/`: the 3D pictures (transparent PNG), rendered from level art by `vox.swift` (SceneKit), with cells picked in `vox.py` / `extra.py`.
- `screens/`: real app screens from a demo account, status bar cleaned by `clean.swift`; `p7_*` and `t10_*` are the tablets (1200x1920 and 2560x1600 at 320 dpi, `clean_tablet.swift`).
- `gen.py`: texts and layout of the older scenes, now used only by `gen_ios.py`; `render.swift` turns the HTML into PNG (`SCALE=1 ./render <dir> page.html out.png 1080x1920`).
- `gen_tablet.py`: helpers for `gen_ios.py`.
- `gen_ios.py <lang>...`: the App Store sizes. Screens `ip_*` (iPhone 18 Pro Max) and `pad_*` (iPad Pro 13) are taken by the UI test `StoreShots.swift` in the simulator (`play.json` holds the pictures it paints).

The scripts expect one flat working folder (their `D` path): `blocks/*`, `screens/<name>_<lang>.png` renamed to `c_<name>_<lang>.png`, the Chakra Petch fonts, `logo.png` and `wall.json` (cells of the level pictures behind slide 2).
