"""Rule-based Baldi's Basics controller: no Ollama, model weights, or cloud calls.

The controller uses elementary image heuristics to notice the Think Pad, submits
zero on each question, and explores by walking forward, clicking ahead, and
turning right when the view appears blocked. It is an experimental baseline, not
a guaranteed solver or complete maze-mapping algorithm.
"""
from __future__ import annotations

import argparse
import sys
import threading
import time

import mss
import pyautogui
import pygetwindow
from PIL import Image, ImageChops, ImageStat
from pynput import keyboard

from windows_mouse import move_relative

STOP = threading.Event()


def stop_on_f8(key: keyboard.Key | keyboard.KeyCode | None) -> bool | None:
    if key == keyboard.Key.f8:
        print("\nF8: останавливаю скрипт.", flush=True)
        STOP.set()
        return False  # type: ignore[return-value]
    return None


def bring_game_to_front(window_match: str):
    """Find and activate the game window; don't fail just because Search/console has focus."""
    matches = pygetwindow.getWindowsWithTitle(window_match)
    game = next((w for w in matches if window_match.lower() in w.title.lower()), None)
    if game is None:
        raise RuntimeError(f"Не найдено окно игры с заголовком, содержащим {window_match!r}.")
    try:
        if game.isMinimized:
            game.restore()
        game.activate()
        time.sleep(0.15)
    except Exception as exc:
        raise RuntimeError(f"Не удалось активировать окно игры {game.title!r}: {exc}") from exc
    return game


def capture() -> Image.Image:
    with mss.MSS() as sct:
        monitor = sct.monitors[1]
        shot = sct.grab(monitor)
        return Image.frombytes("RGB", shot.size, shot.rgb)


def detect_think_pad(image: Image.Image) -> bool:
    """Recognize the quiz's black backdrop + large saturated-green tablet."""
    small = image.convert("RGB").resize((100, 56))
    px = small.load()
    black = green = center_total = 0
    width, height = small.size
    for y in range(height):
        for x in range(width):
            r, g, b = px[x, y]
            if r < 26 and g < 26 and b < 26:
                black += 1
            if 12 <= x <= 90 and 7 <= y <= 52:
                center_total += 1
                if g > 105 and g > r * 1.35 and g > b * 1.25:
                    green += 1
    return black / (width * height) > 0.16 and green / max(center_total, 1) > 0.18


def answer_think_pad(image: Image.Image) -> bool:
    """Submit one arbitrary answer for each of the three quiz questions, once."""
    width, height = image.size
    zero_xy = (round(width * 0.786), round(height * 0.66))
    ok_xy = (round(width * 0.785), round(height * 0.795))
    for question in range(1, 4):
        if STOP.is_set():
            return False
        current = capture()
        if not detect_think_pad(current):
            break
        print(f"   Think Pad: отправляю ответ 0 на вопрос {question}/3.", flush=True)
        pyautogui.click(*zero_xy)
        time.sleep(0.25)
        pyautogui.click(*ok_xy)
        # Give the game time to swap to the next problem before checking again.
        time.sleep(0.8)
    # Do not re-enter the answer loop on the same still-visible tablet.
    deadline = time.monotonic() + 6.0
    while time.monotonic() < deadline and not STOP.is_set():
        if not detect_think_pad(capture()):
            return True
        time.sleep(0.25)
    return False


def view_change(before: Image.Image, after: Image.Image) -> float:
    """Mean grayscale pixel change in the center of two downscaled frames."""
    def crop(image: Image.Image) -> Image.Image:
        w, h = image.size
        roi = image.crop((int(w * 0.18), int(h * 0.14), int(w * 0.82), int(h * 0.88)))
        return roi.convert("L").resize((80, 45))
    difference = ImageChops.difference(crop(before), crop(after))
    return ImageStat.Stat(difference).mean[0]


def turn(pixels: int) -> None:
    move_relative(pixels, 0, duration=0.12)
    time.sleep(0.3)


def main() -> int:
    parser = argparse.ArgumentParser(description="Rule-based Baldi's Basics controller (no AI model)")
    parser.add_argument("--steps", type=int, default=300, help="maximum exploration moves")
    parser.add_argument("--forward-seconds", type=float, default=1.6, help="length of each forward move")
    parser.add_argument("--turn-pixels", type=int, default=320, help="mouse movement used for a quarter-turn")
    parser.add_argument("--turn-after", type=int, default=3, help="turn after this many forward moves even if the path is open")
    parser.add_argument("--calibrate-turn", action="store_true", help="rotate in place once, without walking")
    parser.add_argument("--window-match", default="Baldi", help="text expected in the game window title")
    args = parser.parse_args()
    if not 1 <= args.steps <= 5000:
        parser.error("--steps must be between 1 and 5000")
    if not 0.2 <= args.forward_seconds <= 5:
        parser.error("--forward-seconds must be between 0.2 and 5")
    if not 50 <= args.turn_pixels <= 1000:
        parser.error("--turn-pixels must be between 50 and 1000")
    if not 1 <= args.turn_after <= 20:
        parser.error("--turn-after must be between 1 and 20")

    pyautogui.FAILSAFE = True
    pyautogui.PAUSE = 0.05
    if args.calibrate_turn:
        print("Baldi — калибровка управления (без ходьбы и без модели)")
        print(f"Будет один поворот вправо на {args.turn_pixels} пикселей.")
    else:
        print("Baldi rule-based explorer — без Ollama и загрузки моделей")
        print(f"Логика: идти вперёд, кликать перед собой, отвечать 0; каждые {args.turn_after} шага менять направление поворотом.")
        print("Важно: это простой исследователь, он не знает карту и не гарантирует победу.")
        print("Остановка: F8, Ctrl+C или мышь в левый верхний угол.")
    confirmation = input("Открой игру. Для запуска введи PLAY: ").strip()
    if confirmation != "PLAY":
        print("Запуск отменён.")
        return 0
    print("Через 8 секунд попробую сам активировать окно игры.", flush=True)
    time.sleep(8)
    bring_game_to_front(args.window_match)
    if args.calibrate_turn:
        print("Калибрую поворот; движения вперёд не будет.", flush=True)
        turn(args.turn_pixels)
        print("Готово. Сделай скрин игры и сравни направление с исходным кадром.", flush=True)
        return 0

    listener = keyboard.Listener(on_press=stop_on_f8)
    listener.start()
    forward_count = 0
    turn_right_next = True
    try:
        before = capture()
        for step in range(1, args.steps + 1):
            if STOP.is_set():
                break
            bring_game_to_front(args.window_match)
            if detect_think_pad(before):
                if not answer_think_pad(before):
                    raise RuntimeError("Think Pad не закрылся после трёх ответов; прекращаю, чтобы не спамить кликами.")
                before = capture()
                continue

            print(f"[{step}/{args.steps}] Вперёд {args.forward_seconds:.1f} с + попытка подобрать предмет.", flush=True)
            pyautogui.keyDown("w")
            try:
                time.sleep(args.forward_seconds)
            finally:
                pyautogui.keyUp("w")
            # Clicking the center crosshair can collect an item directly ahead.
            pyautogui.click()
            time.sleep(0.15)
            after = capture()
            if detect_think_pad(after):
                if not answer_think_pad(after):
                    raise RuntimeError("Think Pad не закрылся после трёх ответов; прекращаю, чтобы не спамить кликами.")
                before = capture()
                continue

            change = view_change(before, after)
            if change < 2.0:
                print(f"   Похоже, впереди стена (изменение кадра {change:.1f}); поворачиваю направо.", flush=True)
                turn(args.turn_pixels)
                forward_count = 0
                after = capture()
            else:
                forward_count += 1
                if forward_count >= args.turn_after:
                    direction = args.turn_pixels if turn_right_next else -args.turn_pixels
                    side = "направо" if turn_right_next else "налево"
                    print(f"   Исследовательский поворот {side} после {forward_count} прямых шагов.", flush=True)
                    turn(direction)
                    turn_right_next = not turn_right_next
                    forward_count = 0
                    after = capture()
            before = after
    except KeyboardInterrupt:
        print("\nОстановлено через Ctrl+C.")
    except pyautogui.FailSafeException:
        print("\nСработала аварийная остановка PyAutoGUI.")
    except RuntimeError as exc:
        print(f"\nОстановка: {exc}", file=sys.stderr)
        return 1
    finally:
        STOP.set()
        listener.stop()
        pyautogui.keyUp("w")
    print("Скрипт завершил работу.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
