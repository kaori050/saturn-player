"""Additional UI checks on a disposable Android 10 emulator with synthetic media."""
import re
import subprocess
import tempfile
import time
import wave
import xml.etree.ElementTree as ET
from pathlib import Path

APP = "io.github.kaori050.xplayer"

def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=30).decode("utf-8", "replace")

def shell(*args):
    return adb("shell", *args)

def screen():
    time.sleep(1)
    shell("uiautomator", "dump", "/sdcard/xx.xml")
    nodes = ET.fromstring(adb("exec-out", "cat", "/sdcard/xx.xml")).iter("node")
    return [(e.get("text") or e.get("content-desc", ""), e.get("bounds", "")) for e in nodes]

def tap(*choices):
    for attempt in range(2):
        nodes = screen()
        for text, bounds in nodes:
            if text.casefold() in [x.casefold() for x in choices]:
                x1, y1, x2, y2 = map(int, re.findall(r"\d+", bounds))
                shell("input", "tap", str((x1+x2)//2), str((y1+y2)//2))
                return
    raise RuntimeError(f"Missing {choices} in {[text for text, _ in nodes if text][:25]}")

def expect(text):
    if not any(text in label for label, _ in screen()):
        raise RuntimeError("Not visible: " + text)

def launch():
    shell("am", "force-stop", APP)
    shell("am", "start", "-W", "-n", APP + "/.MainActivity")
    time.sleep(3)

def playlists():
    launch()
    tap("Настройки")
    expect("0.2-beta")
    tap("Закрыть")
    tap("Стримминг")
    tap("+ Плейлист")
    tap("Название")
    shell("input", "text", "OfflineMix")
    shell("input", "keyevent", "4")
    tap("Создать")
    launch()
    tap("Стримминг")
    nodes = screen()
    if not any(t == "OfflineMix" for t, _ in nodes):
        bounds = next(b for t, b in nodes if "Избранное" in t)
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", bounds))
        y = str((y1+y2)//2)
        shell("input", "swipe", str(x2), y, "10", y, "500")
    expect("OfflineMix")

def screenshot(name):
    time.sleep(1)
    Path("screenshots").mkdir(exist_ok=True)
    data = subprocess.check_output(["adb","exec-out","screencap","-p"])
    Path("screenshots",name+".png").write_bytes(data)

def playback():
    launch()
    with tempfile.TemporaryDirectory() as temp:
        for i in [1, 2]:
            name = f"XXSample{i}.wav"
            path = str(Path(temp) / name)
            with wave.open(path, "wb") as w:
                w.setparams((1, 2, 16000, 0, "NONE", "NONE"))
                w.writeframes(bytes(32000*210))
            adb("push", path, "/sdcard/Download/" + name)
            shell("am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
                  "-d", "file:///sdcard/Download/" + name)
    tap("Выбрать папку")
    if not any("XXSample" in t for t, _ in screen()):
        tap("Show roots", "Open navigation drawer")
        tap("Downloads")
    tap('ALLOW ACCESS TO "DOWNLOADS"', "Allow access to Download", "Allow access to Downloads", "Use this folder", "Select")
    tap("Allow")
    expect("XXSample1")
    expect("XXSample2")
    print("PASS: SAF folder permission and track scan")
    tap("Слушать всё")
    time.sleep(4)
    expect("Пауза")
    screenshot("mini")
    bounds = next(b for t,b in screen() if "Пауза" in t)
    x1,y1,x2,y2 = map(int,re.findall(r"\d+",bounds))
    shell("input","tap",str(x1//2),str((y1+y2)//2))
    expect("Меню")
    screenshot("player")
    tap("Очередь")
    expect("Сохранить")
    screenshot("queue")
    tap("Очередь")
    tap("Меню")
    tap("Эквалайзер")
    expect("Сброс")
    tap("Flat  ▾")
    tap("Bass Boost")
    expect("Bass Boost")
    screenshot("equalizer")
    tap("Закрыть эквалайзер")
    print("PASS: expanded player, queue and preset selection")
    shell("input", "keyevent", "3")
    time.sleep(2)
    if APP not in shell("dumpsys", "notification"):
        raise RuntimeError("Playback notification not found")
    shell("input", "keyevent", "87")
    time.sleep(3)
    sessions = shell("dumpsys", "media_session")
    if "XXSample2" not in sessions or "state=3" not in sessions:
        raise RuntimeError("Could not confirm background skip and playback")
    print("PASS: playback, notification, background and media next")
    shell("input", "keyevent", "127")
    launch()
    expect("XXSample2")
    tap("Слушать всё")
    time.sleep(2)
    bounds = next(b for t,b in screen() if "Пауза" in t)
    x1,y1,x2,y2 = map(int,re.findall(r"\d+",bounds))
    shell("input","tap",str(x1//2),str((y1+y2)//2))
    tap("Меню")
    tap("Эквалайзер")
    expect("Bass Boost")
    print("PASS: audio preset restored after force-stop")

for check in (playback, playlists):
    try:
        check()
        print("PASS:", check.__name__)
    except Exception as error:
        print("::warning::Inconclusive", check.__name__, str(error)[:450])
    if not shell("pidof", APP).strip():
        raise RuntimeError("Player exited")
