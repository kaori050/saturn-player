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
    result = shell("uiautomator", "dump", "/sdcard/xx.xml")
    if "dumped" not in result:
        print("UI dump failed",result)
    nodes = ET.fromstring(adb("exec-out", "cat", "/sdcard/xx.xml")).iter("node")
    return [(label, e.get("bounds", "")) for e in nodes
            for label in (e.get("text"),e.get("content-desc")) if label]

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

def playlists(version="0.2-beta"):
    launch()
    tap("Настройки")
    expect(version)
    if version=="0.2-beta":
        expect("Saturn Player")
        screenshot("settings")
    tap("Закрыть")
    tap("Стримминг")
    if version=="0.2-beta":
        screenshot("streaming")
    tap("+ Плейлист")
    tap("Название")
    shell("input", "text", "OfflineMix")
    shell("input", "keyevent", "4")
    tap("Создать")
    launch()
    tap("Стримминг")
    check_mix()

def check_mix():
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

def expand():
    nodes = screen()
    print("Mini player", nodes[-20:])
    session=shell("dumpsys", "media_session")
    print([x.strip() for x in session.splitlines() if "state=PlaybackState" in x or "SaturnSample" in x][:5])
    if "state=3" not in session:
        raise RuntimeError("Not playing")
    bounds=next((b for t,b in nodes if "Пауза" in t),None)
    if bounds:
        x1,y1,x2,y2 = map(int,re.findall(r"\d+",bounds))
        shell("input","tap",str(x1//2),str((y1+y2)//2))
    else:
        width,height=map(int,re.findall(r"([0-9]+)x([0-9]+)",shell("wm","size"))[-1])
        density=int(re.findall(r"[0-9]+",shell("wm","density"))[-1])/160
        shell("input","tap",str(width//3),str(int(height-90*density)))
    time.sleep(1)

def playback():
    launch()
    with tempfile.TemporaryDirectory() as temp:
        for i in [1, 2]:
            name = f"SaturnSample{i}.wav"
            path = str(Path(temp) / name)
            with wave.open(path, "wb") as w:
                w.setparams((1, 2, 16000, 0, "NONE", "NONE"))
                w.writeframes(bytes(32000*210))
            adb("push", path, "/sdcard/Download/" + name)
            shell("am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
                  "-d", "file:///sdcard/Download/" + name)
    screenshot("home")
    tap("Выбрать папку")
    if not any("SaturnSample" in t for t, _ in screen()):
        tap("Show roots", "Open navigation drawer")
        tap("Downloads")
    tap('ALLOW ACCESS TO "DOWNLOADS"', "Allow access to Download", "Allow access to Downloads", "Use this folder", "Select")
    tap("Allow")
    expect("SaturnSample1")
    expect("SaturnSample2")
    print("PASS: SAF folder permission and track scan")
    screenshot("library")
    tap("Слушать всё")
    time.sleep(4)
    screenshot("mini")
    expand()
    screenshot("player")
    expect("Меню")
    width,height=map(int,re.findall(r"([0-9]+)x([0-9]+)",shell("wm","size"))[-1])
    shell("input","tap",str(width//2),str(round(height*.665)))
    time.sleep(2)
    if not re.search(r"state=3, position=1[01]\d{4}",shell("dumpsys","media_session")):
        raise RuntimeError("Arc seek did not reach midpoint")
    print("PASS: arc seek")
    tap("Меню")
    tap("В избранное")
    tap("Меню")
    expect("Убрать из избранного")
    shell("input","keyevent","4")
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
    try:
        shell("input","keyevent","223")
        time.sleep(4)
        session = shell("dumpsys", "media_session")
        if "SaturnSample1" not in session or "state=3" not in session:
            raise RuntimeError("Playback stopped while screen off")
        print("PASS: screen-off media session playing")
    finally:
        shell("input","keyevent","224")
        shell("wm","dismiss-keyguard")
        shell("input","keyevent","82")
        time.sleep(2)
    shell("input", "keyevent", "87")
    time.sleep(4)
    sessions = shell("dumpsys", "media_session")
    print([x.strip() for x in sessions.splitlines() if "state=PlaybackState" in x or "SaturnSample" in x][:5])
    if "SaturnSample2" not in sessions or "state=3" not in sessions:
        raise RuntimeError("Could not confirm background skip and playback")
    print("PASS: playback, notification, background and media next")
    shell("input", "keyevent", "127")
    launch()
    expect("SaturnSample2")
    tap("Слушать всё")
    time.sleep(2)
    expand()
    tap("Меню")
    tap("Эквалайзер")
    expect("Bass Boost")
    print("PASS: audio preset restored after force-stop")

if __name__=="__main__" and "upgrade" in __import__("sys").argv:
    playlists("0.1-beta")
    adb("install","-r","Saturn-Player-v0.2-beta.apk")
    launch()
    tap("Настройки")
    expect("Saturn Player")
    expect("0.2-beta")
    tap("Закрыть")
    tap("Стримминг")
    check_mix()
    print("PASS: signed in-place upgrade from Beta 0.1 with OfflineMix retained")
    raise SystemExit(0)

failed=False
for check in (playback, playlists):
    try:
        check()
        print("PASS:", check.__name__)
    except Exception as error:
        failed=True
        print("::error::Inconclusive", check.__name__, str(error)[:450])
        screenshot("failed-"+check.__name__)
        print(screen()[-30:])
        print(adb("logcat","-d","-s","ExoPlayerImplInternal:E","AndroidRuntime:E")[-3000:])
    if not shell("pidof", APP).strip():
        raise RuntimeError("Player exited")

if failed:
    raise SystemExit(1)
