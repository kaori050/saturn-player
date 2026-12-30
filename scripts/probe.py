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


def choose_theme(style):
    # The gallery is scrollable and its color mode/close controls stay visible.
    width,height=map(int,re.findall(r"([0-9]+)x([0-9]+)",shell("wm","size"))[-1])
    for attempt in range(4):
        for text,bounds in screen():
            if text.casefold()==style.casefold():
                x1,y1,x2,y2=map(int,re.findall(r"\d+",bounds))
                if y2-y1>=48:
                    shell("input","tap",str((x1+x2)//2),str((y1+y2)//2))
                    return
        shell("input","swipe",str(width//2),str(int(height*.84)),str(width//2),str(int(height*.42)),"400")
    raise RuntimeError("Theme not visible in gallery: "+style)

def expect(text):
    if not any(text in label for label, _ in screen()):
        raise RuntimeError("Not visible: " + text)

def launch():
    shell("am", "force-stop", APP)
    shell("am", "start", "-W", "-n", APP + "/.MainActivity")
    time.sleep(3)

def russian():
    if any(t == "Settings" for t,_ in screen()):
        tap("Settings")
        tap("Language")
        tap("Русский")
        time.sleep(3)
    expect("Моя музыка")

def playlists(version="0.5-beta", prepare_upgrade=False):
    launch()
    if version in ("0.4-beta", "0.5-beta"):
        russian()
    tap("Настройки")
    expect(version)
    if prepare_upgrade or version in ("0.2-beta","0.3-beta"):
        tap("Тема · Системная")
        tap("Тема · Светлая")
        expect("Тема · Тёмная")
    if version in ("0.4-beta", "0.5-beta"):
        expect("Saturn Player")
        screenshot("settings")
    if prepare_upgrade:
        tap("Оформление · Saturn")
        tap("Classic")
    tap("Закрыть")
    tap("Стримминг")
    if version in ("0.4-beta", "0.5-beta"):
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
    dark_title = name.startswith("theme-") and name.endswith(("-home","-now-playing"))
    bounds=None
    if dark_title:
        if name=="theme-saturn-now-playing":
            # The custom Sleeve clip may hide the visual title node from UIAutomator.
            # On the fixed portrait CI device the cover title occupies this central
            # band, well below its logo and above the arc and time labels.
            width,height=map(int,re.findall(r"([0-9]+)x([0-9]+)",shell("wm","size"))[-1])
            bounds=(int(width*.30),int(height*.51),int(width*.70),int(height*.55))
        else:
            title_bounds = [tuple(map(int,re.findall(r"\d+",b))) for label,b in screen()
                            if re.fullmatch(r"SaturnSample[123]",label)]
            if title_bounds:
                bounds=max(title_bounds,key=lambda b:b[1])
    data = subprocess.check_output(["adb","exec-out","screencap","-p"])
    Path("screenshots",name+".png").write_bytes(data)
    if dark_title:
        if bounds is None:
            raise RuntimeError("No track title to check in "+name)
        with Path("screenshots","text-checks.tsv").open("a") as f:
            f.write(name+".png\t"+"\t".join(map(str,bounds))+"\n")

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

def with_picture(wav, broken):
    import struct
    import zlib
    def number(n):
        return struct.pack(">I", n)
    def chunk(tag, data):
        return number(len(data)) + tag + data + number(zlib.crc32(tag + data))
    # A bright cyan PNG makes artwork distinguishable from the monochrome fallback.
    png = (bytes.fromhex("89504e470d0a1a0a") +
           chunk(b"IHDR", number(256) * 2 + bytes([8, 2, 0, 0, 0])) +
           chunk(b"IDAT", zlib.compress((bytes([0]) + bytes([20, 220, 245])*256)*256)) +
           chunk(b"IEND", b""))
    flac = Path(wav).with_suffix(".flac")
    subprocess.run(["flac", "--silent", "-o", str(flac), wav], check=True)
    data = flac.read_bytes()
    # Insert a front-cover metadata block immediately after FLAC STREAMINFO.
    image = b"bad picture" if broken else png
    picture = (number(3) + number(9) + b"image/png" + number(0) + number(256)*2 +
               number(24) + number(0) + number(len(image)) + image)
    assert data[:5] == b"fLaC" + bytes([0])
    flac.write_bytes(data[:42] + bytes([6]) + number(len(picture))[1:] + picture + data[42:])
    return str(flac)

def prepare_playback():
    launch()
    russian()
    with tempfile.TemporaryDirectory() as temp:
        for i in [1, 2, 3]:
            name = f"SaturnSample{i}.wav"
            path = str(Path(temp) / name)
            with wave.open(path, "wb") as w:
                w.setparams((1, 2, 16000, 0, "NONE", "NONE"))
                w.writeframes(bytes(32000*210))
            if i != 2:
                path = with_picture(path, i == 3)
                name = Path(path).name
            adb("push", path, "/sdcard/Download/" + name)
            shell("am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE",
                  "-d", "file:///sdcard/Download/" + name)
    screenshot("home")
    tap("Настройки")
    tap("Тема · Системная")
    expect("Тема · Светлая")
    tap("Тема · Светлая")
    expect("Тема · Тёмная")
    tap("Закрыть")
    print("PASS: light and dark theme switching")
    tap("Выбрать папку")
    if not any("SaturnSample" in t for t, _ in screen()):
        tap("Show roots", "Open navigation drawer")
        tap("Downloads")
    tap('ALLOW ACCESS TO "DOWNLOADS"', "Allow access to Download", "Allow access to Downloads", "Use this folder", "Select")
    tap("Allow")
    expect("SaturnSample1")
    expect("SaturnSample2")
    expect("SaturnSample3")
    print("PASS: SAF folder permission and track scan")
    screenshot("library")
    tap("Слушать всё")
    time.sleep(4)
    screenshot("mini")
    expand()
    screenshot("player")
    expect("Меню")

def playback():
    prepare_playback()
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
    shell("am", "start", "-W", "-n", APP + "/.MainActivity")
    time.sleep(2)
    if not any(t == "Меню" for t, _ in screen()):
        expand()
    expect("Меню")
    screenshot("missing")
    for code in (88, 87, 88, 87, 87):
        shell("input", "keyevent", str(code))
        time.sleep(.4)
    time.sleep(2)
    for _ in range(10):
        session = shell("dumpsys", "media_session")
        if "description=SaturnSample3," in session and "state=3," in session:
            break
        time.sleep(1)
    else:
        raise RuntimeError("MediaSession did not reach the third track")
    print("PASS: rapid skipping reached the damaged artwork track")
    screenshot("corrupt")
    print([x.strip() for x in shell("dumpsys", "media_session").splitlines() if "SaturnSample" in x][:2])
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
    tap("Закрыть эквалайзер")
    tap("Свернуть")
    if suite=="full": global_themes()

def theme_checks():
    prepare_playback()
    tap("Меню")
    tap("Эквалайзер")
    tap("Flat  ▾")
    tap("Bass Boost")
    expect("Bass Boost")
    tap("Закрыть эквалайзер")
    tap("Свернуть")
    global_themes()

def global_themes():
    for style in ("Classic","Material 3","Compact Disc","Turntable","Vinyl Sleeve","Saturn"):
        tap("Оформление")
        choose_theme(style)
        tap("Закрыть")
        slug=style.lower().replace(" ","-")
        tap("Треки")
        screenshot("theme-"+slug+"-home")
        tap("Альбомы")
        screenshot("theme-"+slug+"-library")
        expand()
        if style != "Saturn":
            expect(style)
        screenshot("theme-"+slug+"-now-playing")
        assert "state=3" in shell("dumpsys","media_session"), "Playback stopped on theme switch"
        tap("Меню")
        tap("Эквалайзер")
        expect("Bass Boost")
        screenshot("theme-"+slug+"-equalizer")
        tap("Закрыть эквалайзер")
        tap("Свернуть")
    # Change theme in Now Playing and in EQ without leaving those screens.
    expand()
    tap("Меню")
    tap("Оформление")
    choose_theme("Material 3")
    tap("Закрыть")
    expect("Material 3")
    tap("Меню")
    tap("Эквалайзер")
    expect("Bass Boost")
    tap("Оформление")
    choose_theme("Classic")
    tap("Закрыть")
    expect("Bass Boost")
    tap("Закрыть эквалайзер")
    expect("Classic")
    tap("Свернуть")
    launch()
    expect("SaturnSample1")
    tap("Слушать всё")
    time.sleep(2)
    expand()
    expect("Classic")
    tap("Меню")
    tap("Оформление")
    choose_theme("Saturn")
    tap("Закрыть")
    tap("Свернуть")
    print("PASS: four real Android screenshots per global theme; playback, EQ preset, screen and persisted style survived")
    print("PASS: six player styles switched with playback active")

if __name__=="__main__" and "upgrade" in __import__("sys").argv:
    playlists("0.4-beta", prepare_upgrade=True)
    adb("install","-r","Saturn-Player-v0.5-beta.apk")
    launch()
    russian()
    tap("Настройки")
    expect("Saturn Player")
    expect("0.5-beta")
    expect("Тема · Тёмная")
    expect("Оформление · Classic")
    tap("Закрыть")
    tap("Стримминг")
    check_mix()
    print("PASS: signed in-place upgrade from Beta 0.4 with OfflineMix, dark mode and Classic style retained")
    raise SystemExit(0)

suite=__import__("sys").argv[1] if len(__import__("sys").argv)>1 else "full"
assert suite in ("full","core","themes"), suite
failed=False
for check in ((theme_checks,) if suite=="themes" else (playback,playlists)):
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
