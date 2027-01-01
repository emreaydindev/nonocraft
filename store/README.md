# Store images

`play/{en,tr}/`: Google Play feature graphic (1024x500) and 8 phone screenshots (1080x1920), in upload order. `tablet-7/` (1080x1920) and `tablet-10/` (1920x1080) hold the same 8 scenes with tablet screens. `play/icon-512.png`: Play icon.

**Colourful is fine, childish is not.** On 2027-01-01 Google rejected the app because the page looked made for children while our target age is 13+. So in every store picture, also inside the screenshots: no cute animals, toys, sweets or cartoon faces. Use a lighthouse, samurai helmet, torii gate, compass, mask, record or chess pieces.

`app-store/{en,tr}/iphone/` (1206x2622, used for every iPhone) and `ipad/` (2064x2752): 7 scenes for the App Store, in upload order. No theme scene there: extra themes are part of Pro, and the iPhone app sells no Pro for now. Texts: `app-store.md`.

`source/`: how they were made.
- `gen.py <lang>...`: texts and layout of the Play banner and phone scenes; `gen_tablet.py`: both tablets. Their app screens are `screens/play_*` (rename `play_` to `c_`). `objects.py` picks the cells of the 3D objects. `logo.png` is the app's transparent cube (`ic_neon_cube_logo.png`).
- `blocks/`: the 3D pictures (transparent PNG), rendered from level art by `vox.swift` (SceneKit), with cells picked in `vox.py` / `extra.py`.
- `screens/`: real app screens from a demo account, status bar cleaned by `clean.swift`; `p7_*` and `t10_*` are the tablets (1200x1920 and 2560x1600 at 320 dpi, `clean_tablet.swift`).
- `render.swift` turns the HTML into PNG (`SCALE=1 ./render <dir> page.html out.png 1080x1920`).
- `gen_ios.py <lang>...`: the App Store sizes. Screens `ip_*` (iPhone 18 Pro Max) and `pad_*` (iPad Pro 13) are taken by the UI test `StoreShots.swift` in the simulator (`play.json` holds the pictures it paints).
- `demo.py` fills a local database with the demo players and posts, `run.sh` runs the UI test on one simulator, `pics_ios.sh` renders the App Store set. They need a copy of the app that talks to `http://localhost:8787` and a local server; the iPad's Explore page shows a test ad when it lists more than five posts.

The scripts expect one flat working folder (their `D` path): `blocks/*`, `screens/<name>_<lang>.png` renamed to `c_<name>_<lang>.png`, the Chakra Petch fonts, `logo.png` and `wall.json` (`wall_play.json`, the level pictures behind slide 2).
