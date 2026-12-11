# Baldi's Basics Classic Remastered — map-based controller

## What is implemented

- `baldi_route.py` extracts traversable floor-plan pixels, plans the documented notebook order (Math, Spelling, Science, English, History, Geography, Geology), and calculates a short route to visit all four exits.
- `baldi_route.py --execute` can send mouse/keyboard input to the game along that fixed plan. It activates the game window itself, so it does not require typing `PLAY` or manually switching focus during the run.
- No Ollama, cloud service, or AI model is used.

## Important limitations — this is not yet a reliable autonomous solver

The executor is open-loop: it estimates movement time from map pixels, assumes a starting direction, and does **not** localize the player from live gameplay or correct route drift. The default scale (`0.012` seconds per map pixel) and mouse turn scale (`320` relative counts per 90 degrees) are unverified estimates. On Windows it now sends relative mouse deltas through `SendInput` instead of repositioning the desktop cursor, which is the important distinction for games that lock/recenter the pointer. The controller still does not OCR/solve Think Pad problems; it uses the old bounded fallback of answering `0` at most three times, which can be wrong and makes Baldi faster. It cannot reliably detect a win or decide when an exit has succeeded. Therefore, do not interpret “route actions completed” as a completed game.

The game window must already be running in **Classic Style**, at a fresh start/intersection, on the primary monitor (preferably fullscreen and unobscured). The script activates it automatically, but it does not launch the game or navigate the game's title menus.

## Try the route (experimental)

1. Install Python 3.10+ on Windows.
2. Start a fresh Classic Style game and leave it at the starting intersection.
3. Run `run_baldi_agent.bat`. It creates `.venv`, installs dependencies, activates the Baldi window, and starts route actions without an interactive `PLAY` prompt.
4. Press **F8** to stop.

To inspect the planned route without touching the game:

```bat
.venv\Scripts\python.exe .\baldi_route.py --exits
```

Experimental controls can be adjusted manually:

```bat
.venv\Scripts\python.exe .\baldi_route.py --execute --turn-pixels 320 --seconds-per-map-pixel 0.012
```

Do **not** use the old scheduled-turn explorer in `baldi_scripted.py` as a map route. `baldi_scripted.py --calibrate-turn` remains available for separate mouse sensitivity checks.

## If the camera still does not turn

The controller now uses Windows `SendInput` relative mouse motion rather than `pyautogui.moveRel`'s desktop-cursor repositioning. Keep the Baldi window focused and run the game and launcher at the same Windows privilege level (both normal, or both elevated). If `SendInput` returns an error, the controller stops instead of pretending the turn succeeded. This change has unit-tested delta handling, but has not yet been verified against a live Windows game session.

## Tests

The map planner has offline tests for reachability of all notebook rooms and exits, plus checks that simplified route segments do not cross walls:

```bash
python -m unittest discover -s tests -v
```

## Map source

`assets/schoolhouse-floorplan.png` is the published Schoolhouse floor plan from [Baldi's Basics Classic Remastered Wiki — Schoolhouse](https://baldisbasics.wiki.fextralife.com/Schoolhouse). Room coordinates and the small doorway bridges are digitized in `baldi_route.py`. The diagram is a route-planning reference, not a live map feed or a localization sensor.
