"""Mouse-delta injection for Unity's locked-cursor relative input on Windows.

PyAutoGUI's moveRel generally repositions the desktop cursor. Games that lock
and recenter the cursor can discard that as view rotation, even though the
pointer visibly moves. SendInput emits relative WM_INPUT-compatible deltas.
"""
from __future__ import annotations

import ctypes
import math
import os
import time
from ctypes import wintypes


def _split_delta(total: int, parts: int) -> list[int]:
    """Split a signed integer without losing/adding any mouse counts."""
    if parts <= 0:
        raise ValueError("parts must be positive")
    sign = -1 if total < 0 else 1
    amount = abs(total)
    result = []
    previous = 0
    for index in range(1, parts + 1):
        current = round(amount * index / parts)
        result.append(sign * (current - previous))
        previous = current
    return result


def _windows_relative_input(dx: int, dy: int) -> None:
    ULONG_PTR = ctypes.c_size_t

    class MOUSEINPUT(ctypes.Structure):
        _fields_ = [
            ("dx", wintypes.LONG),
            ("dy", wintypes.LONG),
            ("mouseData", wintypes.DWORD),
            ("dwFlags", wintypes.DWORD),
            ("time", wintypes.DWORD),
            ("dwExtraInfo", ULONG_PTR),
        ]

    class INPUT_UNION(ctypes.Union):
        _fields_ = [("mi", MOUSEINPUT)]

    class INPUT(ctypes.Structure):
        _anonymous_ = ("u",)
        _fields_ = [("type", wintypes.DWORD), ("u", INPUT_UNION)]

    event = INPUT(type=0, mi=MOUSEINPUT(dx, dy, 0, 0x0001, 0, 0))  # INPUT_MOUSE, MOUSEEVENTF_MOVE
    user32 = ctypes.WinDLL("user32", use_last_error=True)
    send_input = user32.SendInput
    send_input.argtypes = (wintypes.UINT, ctypes.POINTER(INPUT), ctypes.c_int)
    send_input.restype = wintypes.UINT
    if send_input(1, ctypes.byref(event), ctypes.sizeof(INPUT)) != 1:
        error = ctypes.get_last_error()
        raise OSError(error, "Windows SendInput rejected the relative mouse event")


def move_relative(dx: int, dy: int = 0, duration: float = 0.12) -> None:
    """Move by raw relative counts; use short batches so Unity samples them.

    On Windows, this does not reposition the desktop cursor. On other systems,
    PyAutoGUI provides a best-effort fallback for development/testing.
    """
    dx, dy = int(dx), int(dy)
    duration = max(0.0, float(duration))
    if os.name != "nt":
        import pyautogui
        pyautogui.moveRel(dx, dy, duration=duration)
        return
    if dx == 0 and dy == 0:
        return
    parts = max(1, min(80, math.ceil(max(abs(dx), abs(dy)) / 16),
                       math.ceil(duration * 120) if duration else 1))
    x_parts, y_parts = _split_delta(dx, parts), _split_delta(dy, parts)
    delay = duration / parts if duration else 0.0
    for index, (part_x, part_y) in enumerate(zip(x_parts, y_parts)):
        if part_x or part_y:
            _windows_relative_input(part_x, part_y)
        if delay and index + 1 < parts:
            time.sleep(delay)
