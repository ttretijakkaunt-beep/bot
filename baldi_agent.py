"""Experimental, local screenshot-driven controller for Baldi's Basics.

The game window is checked before every action. Ollama and all screenshots stay
on the user's machine; this script does not upload frames to a cloud service.
"""
from __future__ import annotations

import argparse
import base64
import io
import json
import re
import sys
import threading
import time
from typing import Any

import mss
import pyautogui
import pygetwindow
import requests
from PIL import Image
from pynput import keyboard


SYSTEM_PROMPT = """You are an experimental game-playing agent controlling Baldi's Basics Classic Remastered.
You receive a screenshot of the game and a short history of your recent actions. Choose one brief action at a time.
Goal: explore the school, collect all seven notebooks, solve the notebook questions when they appear, and reach the exit.
Use the visible scene to infer whether a menu, hallway, notebook quiz, or end screen is shown. Do not assume an action succeeded; use the next screenshot to check.
Typical movement keys are w/a/s/d; shift may sprint. The mouse turns the first-person view. In a quiz, inspect the displayed question and enter an answer with digit keys, then enter. Explore actively: if a hallway is clear, move forward for 2 to 3 seconds to reduce unnecessary model calls; shorten to 0.5 to 1 second near a junction, wall, notebook, or character. At a dead end, turn around; at a junction, choose a branch rather than repeating the same direction. Avoid visible characters when possible. If the screen is unclear, turn slightly and re-check.
Return exactly one compact JSON object with this schema: {"keys":["w"],"seconds":2.5,"look_x":0,"look_y":0,"reason":"short intent"}.
Allowed keys: w, a, s, d, shift, space, enter, 0,1,2,3,4,5,6,7,8,9, backspace. Use at most 3 keys. seconds must be between 0 and 3. look_x/look_y must be integers from -250 to 250. Keep reason brief. No prose or markdown outside JSON."""

ALLOWED_KEYS = {
    "w", "a", "s", "d", "shift", "space", "enter", "backspace",
    *[str(n) for n in range(10)],
}
STOP = threading.Event()


def stop_on_f8(key: keyboard.Key | keyboard.KeyCode | None) -> bool | None:
    if key == keyboard.Key.f8:
        print("\nF8 нажата — останавливаю агента.", flush=True)
        STOP.set()
        return False  # type: ignore[return-value]


def capture_frame(max_width: int = 1280) -> str:
    with mss.MSS() as screen:
        monitor = screen.monitors[1]
        shot = screen.grab(monitor)
        image = Image.frombytes("RGB", shot.size, shot.rgb)
    if image.width > max_width:
        height = round(image.height * max_width / image.width)
        image = image.resize((max_width, height))
    buffer = io.BytesIO()
    image.save(buffer, format="JPEG", quality=82)
    return base64.b64encode(buffer.getvalue()).decode("ascii")


def ask_ollama(base_url: str, model: str, image_b64: str,
               history: list[str], timeout: int) -> dict[str, Any]:
    recent = "\n".join(history[-8:]) if history else "No previous actions."
    response = requests.post(
        f"{base_url.rstrip('/')}/api/chat",
        json={
            "model": model,
            "stream": False,
            "format": "json",
            "messages": [
                {"role": "system", "content": SYSTEM_PROMPT},
                {"role": "user", "content": f"Recent actions:\n{recent}\nChoose the next action.", "images": [image_b64]},
            ],
            "options": {"temperature": 0.2, "num_predict": 128},
        },
        timeout=timeout,
    )
    response.raise_for_status()
    data = response.json()
    content = data.get("message", {}).get("content", "")
    try:
        action = json.loads(content)
    except (json.JSONDecodeError, TypeError) as exc:
        raise ValueError(f"Модель вернула некорректный JSON: {content[:300]!r}") from exc
    if not isinstance(action, dict):
        raise ValueError("Ответ модели должен быть JSON-объектом.")
    return action


def validate_action(action: dict[str, Any]) -> tuple[list[str], float, int, int, str]:
    keys = action.get("keys", [])
    if not isinstance(keys, list) or len(keys) > 3 or any(k not in ALLOWED_KEYS for k in keys):
        raise ValueError(f"Недопустимый список клавиш: {keys!r}")
    seconds = action.get("seconds", 0)
    look_x, look_y = action.get("look_x", 0), action.get("look_y", 0)
    if isinstance(seconds, bool) or not isinstance(seconds, (int, float)) or not 0 <= seconds <= 3.0:
        raise ValueError(f"Недопустимая длительность (ожидается от 0 до 3 секунд): {seconds!r}")
    if any(isinstance(v, bool) or not isinstance(v, int) or abs(v) > 250 for v in (look_x, look_y)):
        raise ValueError("look_x/look_y должны быть целыми числами от -250 до 250.")
    reason = str(action.get("reason", ""))[:240]
    return keys, float(seconds), look_x, look_y, reason


def check_game_focus(window_match: str) -> str:
    active = pygetwindow.getActiveWindow()
    title = active.title if active else ""
    if not title or re.search(window_match, title, re.IGNORECASE) is None:
        raise RuntimeError(
            f"Фокус не на окне игры (активное окно: {title!r}). "
            "Переключитесь в игру и запустите агента снова."
        )
    return title


def perform_action(keys: list[str], seconds: float, look_x: int, look_y: int) -> None:
    if look_x or look_y:
        pyautogui.moveRel(look_x, look_y, duration=0.08)
    for key in keys:
        pyautogui.keyDown(key)
    try:
        if seconds:
            time.sleep(seconds)
    finally:
        for key in reversed(keys):
            pyautogui.keyUp(key)


def main() -> int:
    parser = argparse.ArgumentParser(description="Локальный экспериментальный ИИ-игрок для Baldi's Basics")
    parser.add_argument("--model", default="qwen2.5vl:7b", help="имя vision-модели, установленной в Ollama")
    parser.add_argument("--ollama", default="http://127.0.0.1:11434", help="адрес локального Ollama")
    parser.add_argument("--window-match", default="Baldi", help="regex для заголовка окна игры")
    parser.add_argument("--steps", type=int, default=200, help="максимум решений модели")
    parser.add_argument("--timeout", type=int, default=120, help="таймаут запроса к Ollama в секундах")
    args = parser.parse_args()

    if args.steps < 1 or args.steps > 5000:
        parser.error("--steps должен быть от 1 до 5000")
    if args.timeout < 1:
        parser.error("--timeout должен быть положительным")

    pyautogui.FAILSAFE = True  # Перемещение мыши в левый верхний угол аварийно прерывает ввод.
    pyautogui.PAUSE = 0.05
    print("Baldi local agent — экспериментальный прототип")
    print(f"Модель: {args.model} | Ollama: {args.ollama} | максимум шагов: {args.steps}")
    print("Убедись, что Ollama запущен, модель поддерживает изображения, игра открыта и находится в фокусе.")
    print("Чтобы остановить: F8 в любом окне, Ctrl+C или мышь в левый верхний угол.")
    confirmation = input("Агент будет нажимать клавиши в активном окне. Для старта введи PLAY: ").strip()
    if confirmation != "PLAY":
        print("Запуск отменён.")
        return 0
    print("Переключись в окно игры сейчас; старт через 8 секунд.")
    time.sleep(8)
    check_game_focus(args.window_match)

    listener = keyboard.Listener(on_press=stop_on_f8)
    listener.start()
    history: list[str] = []
    try:
        for step in range(1, args.steps + 1):
            if STOP.is_set():
                break
            check_game_focus(args.window_match)
            print(f"[{step}/{args.steps}] Снимаю экран...", flush=True)
            image = capture_frame()
            print(f"[{step}/{args.steps}] Модель {args.model} анализирует кадр...", flush=True)
            action = ask_ollama(args.ollama, args.model, image, history, args.timeout)
            if STOP.is_set():
                break
            keys, seconds, look_x, look_y, reason = validate_action(action)
            # Focus is verified again immediately before sending any input.
            check_game_focus(args.window_match)
            print(f"[{step}/{args.steps}] keys={keys} t={seconds:.1f}s look=({look_x},{look_y}) — {reason}")
            perform_action(keys, seconds, look_x, look_y)
            history.append(f"{step}: keys={keys}, {seconds:.1f}s, look=({look_x},{look_y}); {reason}")
            time.sleep(0.25)
    except KeyboardInterrupt:
        print("\nОстановлено пользователем.")
    except pyautogui.FailSafeException:
        print("\nСработал аварийный стоп PyAutoGUI.")
    except requests.RequestException as exc:
        response = getattr(exc, "response", None)
        detail = response.text.strip() if response is not None and response.text else str(exc)
        print(f"\nОшибка Ollama: {detail[:2000]}", file=sys.stderr)
        print("Проверь вывод `ollama run` и доступную системную память.", file=sys.stderr)
        return 1
    except (RuntimeError, ValueError) as exc:
        print(f"\nОстановка: {exc}", file=sys.stderr)
        return 1
    finally:
        STOP.set()
        listener.stop()
    print("Агент завершил работу.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
