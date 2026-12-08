"""Capture the real Android app for the TableTennisAz walkthrough."""

from contextlib import contextmanager
import os
from pathlib import Path
import re
import subprocess
import time
import unicodedata
import xml.etree.ElementTree as ET

OUT = Path("video-captures")
OUT.mkdir(exist_ok=True)
APP = "az.tabletennis"


def adb(*args, timeout=30):
    return subprocess.check_output(["adb", *args], timeout=timeout)


def shell(*args):
    return adb("shell", *map(str, args))


def screen():
    shell("uiautomator", "dump", "/sdcard/capture.xml")
    return ET.fromstring(adb("exec-out", "cat", "/sdcard/capture.xml"))


def compact(value):
    value = value.lower().replace("ı", "i").replace("ə", "e")
    return "".join(c for c in unicodedata.normalize("NFKD", value) if c.isascii() and c.isalnum())


def find(value, limit=22, part=False, editable=False):
    deadline = time.monotonic() + limit
    while True:
        try:
            root = screen()
            for node in root.iter("node"):
                resource = node.get("resource-id", "").rsplit("/", 1)[-1]
                labels = (node.get("text", ""), node.get("content-desc", ""))
                label_match = any(
                    compact(value) in compact(label) if part else compact(value) == compact(label)
                    for label in labels
                )
                if editable and not node.get("class", "").endswith("EditText"):
                    continue
                if value == resource or label_match or (editable and not value):
                    rect = list(map(int, re.findall(r"\d+", node.get("bounds", ""))))
                    if len(rect) == 4 and rect[2] > rect[0] and rect[3] > rect[1]:
                        return (rect[0] + rect[2]) // 2, (rect[1] + rect[3]) // 2
        except (subprocess.SubprocessError, ET.ParseError) as exc:
            print(f"Waiting for UI: {exc}", flush=True)
        if time.monotonic() >= deadline:
            raise RuntimeError(f"Cannot find {value!r} on screen")
        time.sleep(0.4)


def tap(value, **kwargs):
    shell("input", "tap", *find(value, **kwargs))
    time.sleep(0.45)


def back():
    shell("input", "keyevent", 4)
    time.sleep(0.6)


def scroll(amount=1):
    for _ in range(abs(amount)):
        start, end = (1450, 700) if amount > 0 else (650, 1450)
        shell("input", "swipe", 495, start, 495, end, 700)
        time.sleep(0.5)


def scroll_to(value, attempts=5, part=False):
    for index in range(attempts + 1):
        try:
            return find(value, limit=0, part=part)
        except RuntimeError:
            if index == attempts:
                raise
            scroll()


def open_down(value, part=False):
    shell("input", "tap", *scroll_to(value, part=part))
    time.sleep(0.5)


def type_query(query, field=""):
    tap(field, editable=True)
    shell("input", "text", query.replace(" ", "%s"))
    back()


def menu(destination):
    tap("Əsas menyunu aç", part=True)
    tap(destination, part=True)


def reset():
    shell("am", "force-stop", APP)
    shell("am", "start", "-n", APP + "/.RankingsActivity")
    find("Oyunçular")


def screenshot(name):
    (OUT / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p"))


@contextmanager
def record(name, hold=2.6):
    remote = "/sdcard/tabletennisaz-" + name + ".mp4"
    shell("rm", "-f", remote)
    proc = subprocess.Popen(
        ["adb", "shell", "screenrecord", "--size", "720x1560",
         "--bit-rate", "7000000", "--time-limit", "150", remote],
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
    )
    try:
        time.sleep(0.8)
        yield
        screenshot(name)
        time.sleep(hold)
    finally:
        shell("pkill", "-2", "screenrecord")
        try:
            proc.wait(timeout=12)
        except subprocess.TimeoutExpired:
            proc.terminate()
        time.sleep(0.3)
        try:
            adb("pull", remote, str(OUT / (name + ".mp4")))
        except subprocess.CalledProcessError:
            print(f"Clip {name} could not be pulled", flush=True)
        shell("rm", "-f", remote)


def still(name):
    with record(name):
        pass


def attempt(name, capture):
    print(f"Recording {name}", flush=True)
    try:
        capture()
    except (RuntimeError, subprocess.SubprocessError) as exc:
        print(f"{name}: {exc}", flush=True)
        screenshot("diagnostic-" + name)


def ilqar():
    reset()
    find("İlqar Həsənov", part=True, limit=65)
    still("singles-ranking")
    with record("singles-search"):
        type_query("Hesenov Ilqar")
        find("İlqar Həsənov", part=True)
    with record("singles-profile"):
        tap("İlqar Həsənov", part=True)
        find("Xal tarixçəsi", limit=40)


def singles():
    ilqar()
    with record("singles-chart"):
        tap("Xal tarixçəsi")
        find("Müşahidələr", part=True, limit=25)
        scroll()
    back()
    attempt("singles-achievements", singles_achievements)
    reset()
    menu("Şəxsi turnirlər")
    find("Ping Pong Club", part=True, limit=50)
    still("singles-tournaments")


def singles_achievements():
    with record("singles-achievements"):
        open_down("Nailiyyətlər")
        find("Ping Pong Club", part=True, limit=42)
        scroll()
    tap("Ping Pong Club", part=True)
    find("Final", part=True, limit=40)
    still("singles-event")


def doubles():
    reset()
    tap("Qoşalar")
    find("Erhan Əliyev", part=True, limit=455)
    still("doubles-ranking")
    with record("doubles-search"):
        type_query("Mustafayev Erhan")
        find("Elçin Mustafayev", part=True, limit=30)
    with record("doubles-profile"):
        tap("Elçin Mustafayev", part=True)
        find("Erhan Əliyev", part=True, limit=60)
    attempt("doubles-chart", doubles_chart)
    reset()
    menu("Qoşa turnirlər")
    find("Ping Pong Club", part=True, limit=45)
    still("doubles-tournaments")


def doubles_chart():
    with record("doubles-chart"):
        open_down("Mövqe")
        scroll()
    scroll(-4)
    with record("doubles-achievements"):
        open_down("Nailiyyətlər")
        find("Ping Pong Club", part=True, limit=45)


def season():
    reset()
    with record("season-picker"):
        menu("Mövsümüm")
        type_query("Mustafayev")
        tap("Axtar")
        find("Elçin Mustafayev", part=True, limit=35)
    with record("season-poster"):
        tap("Elçin Mustafayev", part=True)
        find("Paylaş", limit=70)
    attempt("sharing", sharing)
    try:
        find("Paylaşım kartı", limit=0)
    except RuntimeError:
        pass
    else:
        back()
    with record("season-partners"):
        open_down("season_doubles_record")
        scroll_to("Qoşa tərəfdaşları")
        open_down("Erhan Əliyev", part=True)
    back()
    with record("season-year"):
        open_down("season_year_selector")
        tap("2025", part=True)
        find("Paylaş", limit=40)


def sharing():
    with record("season-share"):
        open_down("season_share_action")
        find("Paylaşım kartı", limit=22)
    with record("season-handoff"):
        tap("Paylaş")
        time.sleep(2)
    back()


def direct(destination):
    shell("am", "force-stop", APP)
    shell("am", "start", "-n", APP + "/.WalkthroughCaptureActivity",
          "--es", "destination", destination)


def named():
    def example(name, ready, follow=None):
        print(f"Opening {name}", flush=True)
        direct(name)
        find(ready, part=True, limit=75)
        still(name + "-verified" if name.endswith("-profile") else name)
        if follow is not None:
            attempt(name + "-extra", follow)

    def extrapolate_singles():
        with record("singles-chart-verified"):
            tap("Xal tarixçəsi")
            time.sleep(2.6)
            scroll()

    attempt("singles-final", lambda: example("singles-final", "İlqar Həsənov"))
    attempt("doubles-final", lambda: example("doubles-final", "Elçin Mustafayev"))
    attempt("singles-event", lambda: example("singles-event", "Final"))
    attempt("doubles-event", lambda: example("doubles-event", "Final"))
    attempt("singles-profile", lambda: example("singles-profile", "İlqar Həsənov", extrapolate_singles))
    attempt("doubles-profile", lambda: example("doubles-profile", "Elçin Mustafayev", doubles_chart))


def paste_query(text, field):
    tap(field, editable=True)
    shell("am", "start", "-n", APP + "/.WalkthroughCaptureActivity",
          "--es", "destination", "clipboard-name", "--es", "name", text)
    time.sleep(1)
    shell("input", "keyevent", "KEYCODE_PASTE")
    time.sleep(2)


def compare_singles():
    reset()
    menu("Üz-üzə")
    with record("comparison-singles-form"):
        paste_query("İlqar", "head_to_head_first")
        tap("İlqar Həsənov", part=True)
        type_query("Erhan", "head_to_head_second")
        tap("Erhan Əliyev", part=True)
    with record("comparison-singles"):
        tap("Axtar")
        find("Qələbə sayı", part=True, limit=42)


def comparison():
    attempt("comparison-singles", compare_singles)
    reset()
    menu("Üz-üzə")
    tap("head_to_head_doubles")
    with record("comparison-pair-picker"):
        tap("head_to_head_left_pair")
        type_query("Erhan Mustafayev")
        tap("Elçin Mustafayev", part=True)
        tap("head_to_head_right_pair")
        type_query("Hesimli")
        tap("Xəyal Həşimli", part=True)
    with record("comparison-doubles"):
        tap("Axtar")
        find("Qələbə sayı", part=True, limit=60)


def leagues():
    reset()
    menu("Liqalar")
    find("Liqa haqqında", limit=60)
    still("league-standings")
    with record("league-about"):
        tap("Liqa haqqında")
        scroll()
    back()
    with record("league-results"):
        tap("Nəticələr")
        find("Növbəti matçlar", limit=45)
    with record("league-upcoming"):
        tap("Növbəti matçlar", part=True)
        time.sleep(2)


def extras():
    attempt("leagues", leagues)
    reset()
    with record("duels"):
        menu("Duellər")
        time.sleep(2)
        scroll()
    reset()
    with record("alerts"):
        menu("Turnir bildirişləri")
        find("tournament_alerts_switch", limit=10)
    offline()


def offline():
    direct("singles-profile")
    find("Xal tarixçəsi", limit=55)
    with record("offline"):
        shell("svc", "wifi", "disable")
        shell("svc", "data", "disable")
        direct("singles-profile")
        find("Xal tarixçəsi", limit=28)


def final_pickups():
    def doubles_final():
        direct("doubles-final")
        find("Elçin Mustafayev", part=True, limit=50)
        still("doubles-final")

    def doubles_event():
        direct("doubles-event")
        find("Final", part=True, limit=55)
        still("doubles-event")

    attempt("doubles-final", doubles_final)
    attempt("doubles-event", doubles_event)
    attempt("offline", offline)


def main():
    adb("install", "-r", "app/build/outputs/apk/debug/app-debug.apk", timeout=90)
    shell("wm", "size", "1080x2340")
    shell("wm", "density", "420")
    shell("cmd", "uimode", "night", "no")
    shell("settings", "put", "system", "show_touches", "1")
    shell("settings", "put", "global", "sysui_demo_allowed", "1")
    shell("am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command", "clock", "-e", "hhmm", "0900")
    capture = {
        "singles": singles,
        "doubles": doubles,
        "comparison": comparison,
        "season": season,
        "extras": extras,
        "named": named,
        "final-pickups": final_pickups,
    }[os.environ["CAPTURE_JOURNEY"]]
    attempt(os.environ["CAPTURE_JOURNEY"], capture)
    if not list(OUT.glob("*.mp4")):
        raise SystemExit("No app video was captured.")


if __name__ == "__main__":
    main()
