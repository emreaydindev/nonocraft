# Store images

`play/{en,tr}/`: Google Play feature graphic (1024x500) and 8 phone screenshots (1080x1920), in upload order. `play/icon-512.png`: Play icon.

`source/`: how they were made.
- `blocks/`: the 3D pictures (transparent PNG), rendered from level art by `vox.swift` (SceneKit), with cells picked in `vox.py` / `extra.py`.
- `screens/`: real app screens from a demo account, status bar cleaned by `clean.swift`.
- `gen.py`: texts and layout of every scene as HTML; `render.swift` turns the HTML into PNG (`SCALE=1 ./render <dir> page.html out.png 1080x1920`).

The scripts expect one flat working folder (their `D` path): `blocks/*`, `screens/<name>_<lang>.png` renamed to `c_<name>_<lang>.png`, the Chakra Petch fonts, `logo.png` and `wall.json` (cells of the level pictures behind slide 2).
