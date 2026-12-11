"""Shortest hallway route planner for Classic Style's fixed Schoolhouse map.

Coordinates are pixels in assets/schoolhouse-floorplan.png. The image is a
reference floor plan, not a live localization source: this module computes a
real path through its visible hallway/classroom regions, but does not pretend
that a screenshot-to-map pose estimate or game controls have been calibrated.
"""
from __future__ import annotations

import argparse
import heapq
import itertools
import math
import threading
import time
from collections import deque
from dataclasses import dataclass
from pathlib import Path
from typing import Iterable

from PIL import Image

from windows_mouse import move_relative

# Palette sampled from the source plan. Thick dark lines are walls; the small
# gaps in those lines are doors. Keep traversal inside hall + classroom pixels.
HALL = (205, 200, 185)
CLASSROOM = (150, 200, 255)
CAFETERIA = (200, 255, 180)
OUTDOORS = (170, 225, 150)
WALKABLE = {HALL, CLASSROOM, CAFETERIA, OUTDOORS}
Point = tuple[int, int]

# Explicitly join tiny breaks where this simplified published diagram draws a
# thick outline across a doorway. Each pair bridges only a known room/exit door
# to the connected hallway area; these are not inferred from arbitrary walls.
DOOR_BRIDGES: tuple[tuple[Point, Point], ...] = (
    ((223, 441), (221, 441)),  # Class 2
    ((235, 332), (235, 330)),  # Class 3
    ((174, 198), (174, 196)),  # Class 4
    ((75, 150), (77, 150)),    # Class 5
    ((342, 113), (344, 113)),  # Class 6
    ((342, 283), (344, 283)),  # Class 7
    ((89, 126), (87, 126)),    # Cafeteria
    ((63, 247), (77, 247)),    # West exterior exit
    ((168, 63), (168, 77)),    # North exterior exit
    ((368, 259), (354, 259)),  # East exterior exit
    ((210, 502), (210, 488)),  # South exterior exit
)

# Doorway/interior targets digitized from the plan (420x566). Start is the
# documented starting intersection at the south end of the school.
START = (210, 480)
NOTEBOOKS: tuple[tuple[str, tuple[int, int]], ...] = (
    ("1 Math / Class 1", (172, 448)),
    ("2 Spelling / Class 2", (248, 448)),
    ("3 Science / Class 3", (250, 354)),
    ("4 English / Class 4", (167, 221)),
    ("5 History / Class 5", (46, 156)),
    ("6 Geography / Class 6", (301, 119)),
    ("7 Geology / Class 7", (301, 286)),
)
EXITS: tuple[tuple[str, tuple[int, int]], ...] = (
    ("West exit", (34, 250)),
    ("North exit", (168, 22)),
    ("East exit", (390, 250)),
    ("South exit", (212, 535)),
)



@dataclass(frozen=True)
class Route:
    name: str
    points: tuple[Point, ...]
    cost: float


class FloorPlan:
    """Pixel-grid A* on the floor plan's hallway/classroom/exit floor colors."""

    def __init__(self, image_path: str | Path):
        self.image = Image.open(image_path).convert("RGB")
        self.width, self.height = self.image.size
        self.pixels = self.image.load()
        self._door_pixels: set[Point] = set()
        for first, last in DOOR_BRIDGES:
            dx, dy = last[0] - first[0], last[1] - first[1]
            count = max(abs(dx), abs(dy), 1)
            for i in range(count + 1):
                self._door_pixels.add((round(first[0] + dx * i / count), round(first[1] + dy * i / count)))
        # Ignore tiny isolated antialiased/text pixels when snapping targets.
        self._components: dict[Point, int] = {}
        self._component_sizes: dict[int, int] = {}
        component_id = 0
        for y in range(self.height):
            for x in range(self.width):
                origin = (x, y)
                if origin in self._components or not self.walkable(origin):
                    continue
                queue = deque([origin])
                self._components[origin] = component_id
                size = 0
                while queue:
                    point = queue.popleft()
                    size += 1
                    px, py = point
                    for neighbor in ((px+1,py),(px-1,py),(px,py+1),(px,py-1)):
                        if neighbor not in self._components and self.walkable(neighbor):
                            self._components[neighbor] = component_id
                            queue.append(neighbor)
                self._component_sizes[component_id] = size
                component_id += 1

    def walkable(self, p: Point) -> bool:
        x, y = p
        return 0 <= x < self.width and 0 <= y < self.height and (
            self.pixels[x, y] in WALKABLE or p in self._door_pixels
        )

    def snap(self, point: Point, radius: int = 24) -> Point:
        x0, y0 = point
        candidates: list[tuple[int, Point]] = []
        for y in range(max(0, y0-radius), min(self.height, y0+radius+1)):
            for x in range(max(0, x0-radius), min(self.width, x0+radius+1)):
                p = (x, y)
                component = self._components.get(p)
                if component is not None and self._component_sizes[component] >= 100:
                    candidates.append(((x-x0)**2 + (y-y0)**2, p))
        if not candidates:
            raise ValueError(f"No substantial walkable region close to waypoint {point}")
        return min(candidates)[1]

    def path(self, start: Point, goal: Point) -> Route:
        start, goal = self.snap(start), self.snap(goal)
        if start == goal:
            return Route("segment", (start,), 0.0)
        counter = itertools.count()
        queue: list[tuple[float, int, Point]] = [(0.0, next(counter), start)]
        came_from: dict[Point, Point] = {}
        distance = {start: 0.0}
        while queue:
            _, _, current = heapq.heappop(queue)
            if current == goal:
                break
            base = distance[current]
            x, y = current
            for dx, dy, step_cost in ((1,0,1.0),(-1,0,1.0),(0,1,1.0),(0,-1,1.0),
                                      (1,1,1.41421356),(1,-1,1.41421356),
                                      (-1,1,1.41421356),(-1,-1,1.41421356)):
                nxt = (x+dx, y+dy)
                if not self.walkable(nxt):
                    continue
                # Prevent diagonal corner-cutting across wall pixels.
                if dx and dy and (not self.walkable((x+dx,y)) or not self.walkable((x,y+dy))):
                    continue
                alt = base + step_cost
                if alt >= distance.get(nxt, float("inf")):
                    continue
                distance[nxt] = alt
                came_from[nxt] = current
                heuristic = ((goal[0]-nxt[0])**2 + (goal[1]-nxt[1])**2) ** 0.5
                heapq.heappush(queue, (alt+heuristic, next(counter), nxt))
        if goal not in came_from:
            raise ValueError(f"No walkable map path from {start} to {goal}; map doors/palette may differ")
        points = [goal]
        while points[-1] != start:
            points.append(came_from[points[-1]])
        points.reverse()
        return Route("segment", tuple(points), distance[goal])

    def route_through(self, targets: Iterable[tuple[str, Point]], start: Point) -> list[Route]:
        routes: list[Route] = []
        current = start
        for name, target in targets:
            segment = self.path(current, target)
            routes.append(Route(name, segment.points, segment.cost))
            current = segment.points[-1]
        return routes


def simplify(points: tuple[Point, ...], floorplan: FloorPlan | None = None) -> list[Point]:
    """String-pull the pixel path without crossing walls in the reference map."""
    if len(points) < 3:
        return list(points)

    def line(a: Point, b: Point) -> list[Point]:
        x0, y0 = a
        x1, y1 = b
        dx, dy = abs(x1-x0), abs(y1-y0)
        sx, sy = (1 if x0 < x1 else -1), (1 if y0 < y1 else -1)
        err = dx-dy
        out = []
        while True:
            out.append((x0, y0))
            if (x0, y0) == (x1, y1):
                return out
            twice = 2*err
            if twice > -dy:
                err -= dy
                x0 += sx
            if twice < dx:
                err += dx
                y0 += sy

    def clear(a: Point, b: Point) -> bool:
        return floorplan is None or all(floorplan.walkable(p) for p in line(a, b))

    result = [points[0]]
    current = 0
    while current < len(points)-1:
        target = len(points)-1
        while target > current+1 and not clear(points[current], points[target]):
            target -= 1
        result.append(points[target])
        current = target
    return result


STOP = threading.Event()


def detect_think_pad(image) -> bool:
    small = image.convert("RGB").resize((100, 56))
    px = small.load()
    black = green = center = 0
    for y in range(56):
        for x in range(100):
            r, g, b = px[x, y]
            black += r < 26 and g < 26 and b < 26
            if 12 <= x <= 90 and 7 <= y <= 52:
                center += 1
                green += g > 105 and g > r * 1.35 and g > b * 1.25
    return black / (100 * 56) > 0.16 and green / max(center, 1) > 0.18


def answer_visible_think_pad(pyautogui, screen_size: tuple[int, int]) -> bool:
    """Bounded legacy fallback: submit 0 at most three times, then stop."""
    width, height = screen_size
    zero_xy = (round(width * 0.786), round(height * 0.66))
    ok_xy = (round(width * 0.785), round(height * 0.795))
    for question in range(1, 4):
        if STOP.is_set():
            return False
        if not detect_think_pad(pyautogui.screenshot()):
            return True
        print(f"Think Pad: резервно отправляю 0, вопрос {question}/3. Это может быть неверно.", flush=True)
        pyautogui.click(*zero_xy)
        time.sleep(0.25)
        pyautogui.click(*ok_xy)
        time.sleep(0.8)
    deadline = time.monotonic() + 6
    while time.monotonic() < deadline and not STOP.is_set():
        if not detect_think_pad(pyautogui.screenshot()):
            return True
        time.sleep(0.3)
    return False


def execute_route(plan: FloorPlan, route: list[Route], window_match: str,
                  turn_pixels: int, seconds_per_map_pixel: float) -> int:
    """Execute the map route open-loop; stop on an unresponsive screen or F8."""
    import pyautogui
    import pygetwindow
    from pynput import keyboard

    STOP.clear()
    pyautogui.FAILSAFE = True
    pyautogui.PAUSE = 0.04

    def stop_key(key):
        if key == keyboard.Key.f8:
            print("\\nF8: остановка.", flush=True)
            STOP.set()
            return False
        return None

    windows = [w for w in pygetwindow.getWindowsWithTitle(window_match)
               if window_match.casefold() in w.title.casefold()]
    if not windows:
        raise RuntimeError(f"Не найдено окно игры с заголовком {window_match!r}.")
    game = windows[0]
    if game.isMinimized:
        game.restore()
    game.activate()
    time.sleep(0.6)
    active = pygetwindow.getActiveWindow()
    if active is not None and window_match.casefold() not in active.title.casefold():
        game.activate()
        time.sleep(0.6)
        active = pygetwindow.getActiveWindow()
    if active is not None and window_match.casefold() not in active.title.casefold():
        raise RuntimeError(f"Не удалось передать фокус окну игры: активно {active.title!r}.")
    listener = keyboard.Listener(on_press=stop_key)
    listener.start()
    heading = 0.0  # assume the documented start view faces toward the north of the map
    screen_width, screen_height = pyautogui.size()

    def go_to(a: Point, b: Point, label: str) -> None:
        nonlocal heading
        if STOP.is_set():
            return
        dx, dy = b[0]-a[0], a[1]-b[1]  # map y grows south; game yaw grows right/east
        target_heading = math.degrees(math.atan2(dx, dy))
        turn = (target_heading - heading + 180) % 360 - 180
        if abs(turn) >= 2:
            delta = round(turn * turn_pixels / 90)
            move_relative(delta, 0, duration=max(0.08, min(0.6, abs(turn) / 240)))
            time.sleep(0.2)
        heading = target_heading
        distance = math.hypot(b[0]-a[0], b[1]-a[1])
        duration = distance * seconds_per_map_pixel
        if duration > 0.02:
            print(f"  {label}: map {a} -> {b}, ходьба {duration:.2f} с", flush=True)
            pyautogui.keyDown("w")
            try:
                time.sleep(duration)
            finally:
                pyautogui.keyUp("w")

    try:
        print("Маршрутный режим: управление открытым циклом по фиксированной карте; "
              "локализация игрока и масштаб движения не проверены. F8 — остановка.", flush=True)
        for segment in route:
            if STOP.is_set():
                break
            points = simplify(segment.points, plan)
            print(f"Цель: {segment.name}", flush=True)
            for a, b in zip(points, points[1:]):
                go_to(a, b, segment.name)
                if STOP.is_set():
                    break
            if STOP.is_set():
                break
            if segment.name[0].isdigit():
                # Interact once at the planned classroom center, then handle the
                # tablet conservatively. No math OCR/answer solver is available.
                pyautogui.click()
                time.sleep(0.5)
                if detect_think_pad(pyautogui.screenshot()):
                    if not answer_visible_think_pad(pyautogui, (screen_width, screen_height)):
                        raise RuntimeError("Think Pad не закрылся; маршрут остановлен без повторных кликов.")
        print("Маршрутные действия завершены. Это не подтверждает победу в игре.", flush=True)
        return 0
    finally:
        STOP.set()
        listener.stop()
        pyautogui.keyUp("w")


def shortest_exit_order(plan: FloorPlan, start: Point) -> list[tuple[str, Point]]:
    """Choose the shortest order that visits all four candidate exits once."""
    nodes = [start] + [point for _, point in EXITS]
    costs: dict[tuple[int, int], float] = {}
    for i in range(len(nodes)):
        for j in range(i + 1, len(nodes)):
            cost = plan.path(nodes[i], nodes[j]).cost
            costs[(i, j)] = costs[(j, i)] = cost
    best_order: tuple[tuple[str, Point], ...] | None = None
    best_cost = float("inf")
    for order in itertools.permutations(EXITS):
        current_index, cost = 0, 0.0
        for _, target in order:
            target_index = nodes.index(target)
            cost += costs[(current_index, target_index)]
            current_index = target_index
        if cost < best_cost:
            best_cost, best_order = cost, order
    assert best_order is not None
    return list(best_order)


def main() -> int:
    parser = argparse.ArgumentParser(description="Plan a map-based Classic Style notebook route")
    parser.add_argument("--map", default=str(Path(__file__).parent / "assets" / "schoolhouse-floorplan.png"))
    parser.add_argument("--exits", action="store_true", help="append all four candidate exits after the notebooks")
    parser.add_argument("--execute", action="store_true", help="send keyboard/mouse input to the game (experimental open-loop mode)")
    parser.add_argument("--window-match", default="Baldi", help="substring in the game window title")
    parser.add_argument("--turn-pixels", type=int, default=320, help="mouse pixels per 90-degree turn")
    parser.add_argument("--seconds-per-map-pixel", type=float, default=0.012,
                        help="estimated in-game walking seconds per floor-plan pixel")
    args = parser.parse_args()
    if not 50 <= args.turn_pixels <= 1000:
        parser.error("--turn-pixels must be between 50 and 1000")
    if not 0.001 <= args.seconds_per_map_pixel <= 0.1:
        parser.error("--seconds-per-map-pixel must be between 0.001 and 0.1")
    plan = FloorPlan(args.map)
    targets = list(NOTEBOOKS)
    if args.exits or args.execute:
        start_after_notebooks = plan.path(START, NOTEBOOKS[-1][1]).points[-1]
        targets += shortest_exit_order(plan, start_after_notebooks)
    route = plan.route_through(targets, START)
    if args.execute:
        try:
            return execute_route(plan, route, args.window_match, args.turn_pixels,
                                 args.seconds_per_map_pixel)
        except RuntimeError as exc:
            parser.exit(1, f"Маршрут остановлен: {exc}\\n")
    print("Classic Style Schoolhouse route (map pixels; planning only, not game automation):")
    for number, segment in enumerate(route, 1):
        points = simplify(segment.points, plan)
        turns = " -> ".join(map(str, points))
        print(f"{number:02d}. {segment.name}: {segment.cost:.1f} map px; "
              f"{len(segment.points)} path pixels; waypoints: {turns}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
