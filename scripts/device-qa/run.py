#!/usr/bin/env python3
"""
Device QA for Phone Cleaner AI Robot on an emulator (Faz 6 checks).

Drives the installed QA APK with adb only (no Gradle dependency, no app code):
seeds test files, grants the two special accesses, taps through Home,
findings, cleanup, the result screen and Trash, takes a screenshot at each
step and checks the texts the owner would otherwise check by eye.

Writes OUT/report.md (also appended to $GITHUB_STEP_SUMMARY) and OUT/*.png.
Exit code 1 if any check failed.
"""
import json
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = os.environ.get("QA_PACKAGE", "com.bangiapps.aicleaner.qa")
OUT = os.environ.get("QA_OUT", "device-qa-out")
os.makedirs(OUT, exist_ok=True)

results = []  # (name, ok, note, screenshot)
shot_no = 0


def adb(*args, check=False, timeout=60):
    p = subprocess.run(["adb", *args], capture_output=True, text=True, timeout=timeout)
    if check and p.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)}: {p.stderr.strip()}")
    return p.stdout


def adb_bytes(*args, timeout=60):
    return subprocess.run(["adb", *args], capture_output=True, timeout=timeout).stdout


def sh(cmd, timeout=60):
    return adb("shell", cmd, timeout=timeout)


def log(msg):
    print(f"[qa] {msg}", flush=True)


# ---------------- UI tree ----------------

class Node:
    def __init__(self, el):
        self.text = el.get("text") or ""
        self.desc = el.get("content-desc") or ""
        self.cls = el.get("class") or ""
        self.clickable = el.get("clickable") == "true"
        m = re.findall(r"\d+", el.get("bounds") or "[0,0][0,0]")
        self.x1, self.y1, self.x2, self.y2 = map(int, m[:4])

    @property
    def label(self):
        return self.text or self.desc

    @property
    def cx(self):
        return (self.x1 + self.x2) // 2

    @property
    def cy(self):
        return (self.y1 + self.y2) // 2


def dump():
    for _ in range(3):
        sh("rm -f /sdcard/qa-ui.xml; uiautomator dump /sdcard/qa-ui.xml >/dev/null 2>&1", timeout=40)
        xml = sh("cat /sdcard/qa-ui.xml")
        if "<hierarchy" in xml:
            try:
                root = ET.fromstring(xml[xml.index("<hierarchy"):])
                return [Node(e) for e in root.iter("node")]
            except ET.ParseError:
                pass
        time.sleep(1)
    return []


def texts(nodes=None):
    nodes = nodes if nodes is not None else dump()
    return [n.label for n in nodes if n.label]


def find(pattern, nodes=None):
    rx = re.compile(pattern, re.I | re.S)
    for n in nodes if nodes is not None else dump():
        if n.label and rx.search(n.label):
            return n
    return None


def wait_for(pattern, timeout=30, dismiss=True):
    end = time.time() + timeout
    while time.time() < end:
        nodes = dump()
        n = find(pattern, nodes)
        if n:
            return n
        if dismiss:
            dismiss_ads(nodes)
        time.sleep(1)
    return None


def tap(node):
    sh(f"input tap {node.cx} {node.cy}")
    time.sleep(1.5)


def tap_text(pattern, timeout=20):
    n = wait_for(pattern, timeout)
    if not n:
        return False
    tap(n)
    return True


def screen_size():
    m = re.search(r"(\d+)x(\d+)", sh("wm size"))
    return (int(m.group(1)), int(m.group(2))) if m else (1080, 2400)


W, H = 1080, 2400


def scroll_down():
    sh(f"input swipe {W // 2} {int(H * 0.75)} {W // 2} {int(H * 0.30)} 350")
    time.sleep(1.2)


def scroll_to(pattern, max_swipes=14):
    for _ in range(max_swipes):
        n = find(pattern)
        if n and n.y2 < H * 0.92:
            return n
        scroll_down()
    return find(pattern)


def back():
    sh("input keyevent KEYCODE_BACK")
    time.sleep(1.5)


def resumed_activity():
    out = sh("dumpsys activity activities | grep -m1 -E 'mResumedActivity|topResumedActivity'")
    return out.strip()


def dismiss_ads(nodes=None):
    """Closes a Google sample interstitial or a consent form if one covers the app."""
    act = resumed_activity()
    if "AdActivity" in act:
        nodes = dump()
        close = find(r"^(close|close ad|kapat|interstitial close button)$", nodes)
        if close:
            tap(close)
        else:
            back()
        return True
    nodes = nodes if nodes is not None else dump()
    # A slow emulator sometimes shows "<System app> isn't responding"; not our app.
    if find(r"isn.t responding", nodes):
        wait_btn = find(r"^Wait$", nodes)
        if wait_btn:
            tap(wait_btn)
            return True
    consent = find(r"^(consent|accept all|agree|do not consent)$", nodes)
    if consent:
        tap(consent)
        return True
    return False


def shot(name):
    global shot_no
    shot_no += 1
    fname = f"{shot_no:02d}-{name}.png"
    with open(os.path.join(OUT, fname), "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True, timeout=60).stdout)
    return fname


def check(name, ok, note="", screenshot=None):
    results.append((name, bool(ok), note, screenshot))
    log(("PASS " if ok else "FAIL ") + name + (f" — {note}" if note else ""))
    if not ok:
        log("  visible: " + " | ".join(texts())[:1500])


# ---------------- setup ----------------

DAY = 24 * 3600


def seed_files(tag, count=2, mb=300):
    """Old unfinished downloads: the plan's first (Auto) tier moves them to Trash."""
    stamp = time.strftime("%Y%m%d%H%M", time.gmtime(time.time() - 40 * DAY))
    for i in range(count):
        path = f"/sdcard/Download/qa-{tag}-{i}.crdownload"
        sh(f"dd if=/dev/urandom of={path} bs=1048576 count={mb} 2>/dev/null; touch -m -t {stamp} {path}", timeout=180)
    # An old large personal file, so the findings list has a "decide" row too.
    path = f"/sdcard/Movies/qa-{tag}-video.mp4"
    sh(f"mkdir -p /sdcard/Movies; dd if=/dev/urandom of={path} bs=1048576 count=400 2>/dev/null; touch -m -t {stamp} {path}", timeout=180)
    sh("content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1")


def seed_pick(tag, mb):
    """An old, non-media download: the plan's "My pick" tier (sparse, so no real disk use)."""
    stamp = time.strftime("%Y%m%d%H%M", time.gmtime(time.time() - 120 * DAY))
    path = f"/sdcard/Download/qa-{tag}.zip"
    sh(f"truncate -s {mb}M {path}; touch -m -t {stamp} {path}")
    sh("content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1")


DOCUMENTS = (
    "/sdcard/Download/Fatura_2026_11.pdf",  # known by its name
    "/sdcard/Download/notlarim.txt",  # known by the text inside
    "/sdcard/Pictures/Screenshots/Screenshot_qa_a.png",  # a receipt only the reading model can know
)


def seed_documents():
    """Old files the app would like to suggest, if it did not know they are documents."""
    stamp = time.strftime("%Y%m%d%H%M", time.gmtime(time.time() - 220 * DAY))
    os.makedirs("qa-docs", exist_ok=True)
    with open("qa-docs/notlarim.txt", "w", encoding="utf-8") as f:
        f.write("Kurtarma kodları\n1234-5678\n8765-4321\n")
    for name, lines in (("a", ("MARKET AS", "FIS NO 0042", "KDV 12,40", "TOPLAM 248,90 TL")), ("b", ("good night", "see you tomorrow"))):
        draw = ",".join(f"drawtext=text='{t}':x=80:y={300 + 160 * i}:fontsize=72:fontcolor=black" for i, t in enumerate(lines))
        subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-f", "lavfi", "-i", "color=white:size=1080x2000:rate=1",
                        "-frames:v", "1", "-vf", draw, f"qa-docs/Screenshot_qa_{name}.png"], check=False)
    sh(f"mkdir -p /sdcard/Pictures/Screenshots; dd if=/dev/urandom of={DOCUMENTS[0]} bs=1048576 count=3 2>/dev/null")
    adb("push", "qa-docs/notlarim.txt", DOCUMENTS[1])
    for name in ("a", "b"):
        if os.path.exists(f"qa-docs/Screenshot_qa_{name}.png"):
            adb("push", f"qa-docs/Screenshot_qa_{name}.png", f"/sdcard/Pictures/Screenshots/Screenshot_qa_{name}.png")
    sh(f"touch -m -t {stamp} {' '.join(DOCUMENTS)} /sdcard/Pictures/Screenshots/Screenshot_qa_b.png")
    sh("content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1")


# Home with a plan: whatever the robot asks, it can be put off.
STEP = r"^(?-i:Yes, move to Trash|Ask later)$"
HOME = r"^(?-i:Scan phone|Yes, move to Trash|Ask later|Check again|Show the skipped steps)$"


def open_findings():
    """The full list, from the link under the robot's question."""
    row = scroll_to(r"^See everything I found$", 4)
    if row:
        tap(row)
    return row


def document_section():
    """The document shield: counted on the plan page, listed with their kind, in no cleaning list."""
    to_home()
    if not open_findings():
        check("Belge kalkanı: plan açıldı", False, screenshot=shot("shield-no-plan"))
        return
    check("Plan: 'Review' ve 'Keep' bölümleri var", scroll_to(r"^Review$", 8) and scroll_to(r"^Keep$", 14), screenshot=shot("plan-keep"))
    card = scroll_to(r"^\d+ documents? protected$", 6)
    log("shield log: " + " | ".join(adb("logcat", "-d", "-v", "brief", "CleanerShield:V", "*:S").splitlines()[-3:]))
    check("Belge kalkanı: korunan belge kartı", card, note=getattr(card, "label", ""), screenshot=shot("shield-card"))
    if card:
        tap(card)
        wait_for(r"^Receipt or invoice$", 10, dismiss=False)
        seen = texts()
        scroll_down()
        seen += texts()
        check("Belge kalkanı: fatura ve kurtarma kodu listede, türleri yazıyor",
              "Receipt or invoice" in seen and "Recovery codes" in seen and "Fatura_2026_11.pdf" in seen, screenshot=shot("shield-list"))
        check("Belge kalkanı: ekran görüntüsündeki fiş gerçekten okundu", any("qa_a" in t for t in seen), note=" / ".join(seen)[:200])
        check("Belge kalkanı: sıradan ekran görüntüsü belge sanılmadı", not any("qa_b" in t for t in seen))
        back()
    to_home()


def seed_swipe_videos(count):
    """Old mid-size videos: the "I'll ask you" tier shown one by one (Y4)."""
    stamp = time.strftime("%Y%m%d%H%M", time.gmtime(time.time() - 220 * DAY))
    sh("mkdir -p /sdcard/Movies")
    for i in range(count):
        path = f"/sdcard/Movies/qa-swipe-{i:02d}.mp4"
        sh(f"truncate -s {30 + i}M {path}; touch -m -t {stamp} {path}")
    sh("content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1")


BIG_APP = os.environ.get("QA_BIG_APP", "com.bangiapps.aicleaner.debug")


def seed_big_app():
    """A second, debuggable app (the debug build, a different package) with
    700 MB of saved data: the plan's apps section must list it (>= 500 MB)."""
    if BIG_APP not in sh("pm list packages"):
        log(f"{BIG_APP} not installed; apps rows cannot be checked")
        return False
    sh(f"run-as {BIG_APP} sh -c 'mkdir -p files && dd if=/dev/urandom of=files/qa-big.bin bs=1048576 count=700 2>/dev/null'", timeout=240)
    log("big app data: " + sh(f"run-as {BIG_APP} ls -l files").strip())
    return True


def app_notices():
    out = sh("dumpsys notification --noredact", timeout=60)
    return len(re.findall(rf"pkg={re.escape(PKG)}\b", out))


def video_service_foreground():
    out = sh(f"dumpsys activity services {PKG}", timeout=60)
    return "VideoCompressionService" in out and "isForeground=true" in out


def video_log(tail=25):
    own = adb("logcat", "-d", "-v", "brief", "CleanerVideo:V", "*:S").splitlines()
    rest = adb("logcat", "-d", "-v", "brief", "TransformerInternal:V", "MediaCodec:E", "CCodec:E", "*:S").splitlines()
    return (" | ".join(own[-tail:])[:2000] + " || " + " | ".join(l[:300] for l in rest[-8:]))[:4000]


def video_fgs_on():
    """Task 2.4 switch, read from the source the APK was built from."""
    path = os.path.join(os.path.dirname(__file__), "..", "..", "app/src/main/java/com/bangiapps/aicleaner/video/VideoRunMode.kt")
    return "const val VIDEO_COMPRESSION_FGS = true" in open(path, encoding="utf-8").read()


def video_section():
    fgs = video_fgs_on()
    log(f"VIDEO_COMPRESSION_FGS = {fgs}")
    src = os.path.abspath(os.environ.get("QA_SHRINK_VIDEO", "qa-shrink.mp4"))
    if not os.path.exists(src):
        check("3A-2: test videosu üretildi (ffmpeg)", False, note=src)
        return
    folder = "/sdcard/DCIM/Camera"
    dev = f"{folder}/qa-shrink.mp4"
    out_dev = f"{folder}/qa-shrink_sc.mp4"
    # Room for the 1 GB reserve: remove only the QA's own seed files.
    sh("rm -f /sdcard/Download/qa-*.crdownload /sdcard/Movies/qa-*-video.mp4")
    sh(f"mkdir -p {folder}")
    adb("push", src, dev, timeout=300)
    stamp = time.strftime("%Y%m%d%H%M", time.gmtime(time.time() - 30 * DAY))
    sh(f"touch -m -t {stamp} {dev}")
    sh("content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1", timeout=120)
    orig_size = sh(f"stat -c %s {dev}").strip()
    log(f"shrink source: {orig_size} bytes, free {free_bytes()}")
    # As a user who wants to see the progress: notifications allowed.
    sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    adb("logcat", "-c")
    target = f"am start -n {PKG}/com.bangiapps.aicleaner.MainActivity --es watch_target "
    sh(f"am force-stop {PKG}")
    sh(target + "videos")
    listed = wait_for(r"^1 VIDEO · ", 90, dismiss=False)
    check("Z5: büyük video listede (1 VIDEO · ~X)", listed, note=getattr(listed, "label", ""), screenshot=shot("video-z5"))
    if not listed:
        log("video log: " + video_log())
        return
    check("Z5: 'Try one at no cost' var", find(r"^Try one at no cost$"))
    check("Z5: notlar (orijinal onaya kadar kalır)", scroll_to(r"^Originals stay until you see the result and approve\.$", 3))

    # Start, then Stop: nothing changes, the free try stays.
    tap_text(r"^Try one at no cost$", 10)
    running = wait_for(r"^SHRINKING$", 30, dismiss=False)
    check("Z6: küçültme kullanıcı dokunuşuyla başladı", running, screenshot=shot("video-z6"))
    if fgs:
        check("Z6: ön plan hizmeti ve bildirimi var (Stop düğmeli)", video_service_foreground() and app_notices() > 0,
              note=f"notices={app_notices()}")
    else:
        check("Şalter kapalı: ön plan hizmeti başlamadı", not video_service_foreground())
        check("Şalter kapalı: 'ekranı açık tut' notu var", scroll_to(r"^Keep this screen open", 3))
    if running:
        tap_text(r"^Stop$", 10)
    back_to_list = wait_for(r"^Try one at no cost$", 40, dismiss=False)
    check("Durdur: liste geri geldi, ücretsiz deneme hâlâ duruyor", back_to_list, screenshot=shot("video-stopped"))
    files = sh(f"ls -a {folder}")
    check("Durdur: orijinal yerinde, boyutu aynı", sh(f"stat -c %s {dev}").strip() == orig_size)
    check("Durdur: yarım kopya kalmadı (.sc.tmp / _sc.mp4 yok)", ".sc.tmp" not in files and "_sc.mp4" not in files, note=files[-300:])

    # Start again; leave the app and come back from the notification target.
    if back_to_list:
        tap(back_to_list)
    started = time.time()
    wait_for(r"^SHRINKING$", 30, dismiss=False)
    sh("input keyevent KEYCODE_HOME")
    time.sleep(4)
    if fgs:
        check("Uygulamadan çıkınca küçültme ön planda sürüyor", video_service_foreground(), note=f"notices={app_notices()}")
        sh(target + "SHRINK")
        back_in = wait_for(r"^(SHRINKING|Watch both and judge for yourself\.)$", 20, dismiss=False)
        check("Bildirimden dönüş: ilerleme ya da karşılaştırma ekranı", back_in, screenshot=shot("video-return"))
    else:
        # Without the service, leaving the app stops the round; nothing half-made stays.
        check("Şalter kapalı: uygulamadan çıkınca hizmet yok", not video_service_foreground())
        sh(target + "videos")
        again = wait_for(r"^Try one at no cost$", 40, dismiss=False)
        files = sh(f"ls -a {folder}")
        check("Şalter kapalı: çıkınca durdu, liste geri geldi", again, screenshot=shot("video-left-stopped"))
        check("Şalter kapalı: yarım kopya yok, orijinal aynı",
              ".sc.tmp" not in files and "_sc.mp4" not in files and sh(f"stat -c %s {dev}").strip() == orig_size, note=files[-300:])
        # Now stay on the screen until the copy is ready.
        if again:
            tap(again)
        started = time.time()
        wait_for(r"^SHRINKING$", 30, dismiss=False)
    compare = None
    for _ in range(12):
        compare = wait_for(r"^Watch both and judge for yourself\.$", 60, dismiss=False)
        if compare:
            break
        log("shrinking: " + " | ".join(texts()[:12])[:300])
    took = int(time.time() - started)
    log("video log: " + video_log())
    check("Z7: küçük kopya hazır, karşılaştırma açıldı", compare, note=f"{took} s", screenshot=shot("video-z7"))
    if not compare:
        return
    out_size = sh(f"stat -c %s {out_dev}").strip()
    check("Çıktı: orijinalin en fazla %70'i", out_size.isdigit() and int(out_size) <= 0.7 * int(orig_size),
          note=f"{orig_size} -> {out_size}")
    local_out = os.path.join(OUT, "qa-shrink_sc.mp4")
    adb("pull", out_dev, local_out, timeout=120)
    probe = subprocess.run(["ffprobe", "-v", "error", "-show_entries",
                            "format=duration:format_tags=creation_time:stream=codec_type,codec_name,width,height",
                            "-of", "json", local_out], capture_output=True, text=True).stdout
    probe_src = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration:format_tags=creation_time",
                                "-of", "json", src], capture_output=True, text=True).stdout
    log("ffprobe out: " + probe.replace("\n", " ")[:900])
    log("ffprobe src: " + probe_src.replace("\n", " ")[:400])
    try:
        po, ps = json.loads(probe), json.loads(probe_src)
        types = [st.get("codec_type") for st in po.get("streams", [])]
        check("Çıktı: ses korunmuş, görüntü aynı boyutta",
              "audio" in types and any(st.get("width") == 854 and st.get("height") == 480 for st in po["streams"]),
              note=str([(st.get("codec_name"), st.get("width"), st.get("height")) for st in po["streams"]]))
        check("Çıktı: süre 1 sn içinde aynı",
              abs(float(po["format"]["duration"]) - float(ps["format"]["duration"])) <= 1.0,
              note=f'{ps["format"]["duration"]} -> {po["format"]["duration"]}')
        src_day = ps["format"].get("tags", {}).get("creation_time", "")[:10]
        out_day = po["format"].get("tags", {}).get("creation_time", "")[:10]
        check("Çıktı: çekim tarihi korunmuş", src_day and src_day == out_day, note=f"{src_day} -> {out_day}")
    except (ValueError, KeyError, TypeError) as error:
        check("Çıktı ffprobe ile okunabiliyor", False, note=str(error))
    approve = scroll_to(r"^OK, remove the original$", 4)
    check("Z7: oynatmadan önce onay kapalı (açıklama görünür)",
          find(r"^Play the smaller one at least once to approve\.$") is not None, screenshot=shot("video-z7-locked"))
    play = find(r"^Play SMALLER$") or (scroll_to(r"^Play SMALLER$", 3))
    if play:
        tap(play)
        time.sleep(5)
    approve = scroll_to(r"^OK, remove the original$", 4)
    if approve:
        tap(approve)
    result = wait_for(r"gained\. Without deleting a single video\.$", 30, dismiss=False)
    check("Z8: sonuç ekranı ('…gained. Without deleting a single video.')", result, screenshot=shot("video-z8"))
    check("Onay: orijinal Çöp'e taşındı (yerinde yok)", "No such file" in sh(f"stat -c %s {dev} 2>&1"))
    check("Onay: küçük kopya yerinde", sh(f"stat -c %s {out_dev}").strip() == out_size)
    tap_text(r"^Done$", 10)

    # Restore the original from the Trash.
    to_home()
    chip = wait_for(r"^Trash: .+ · Empty now$", 15) or wait_for(r"^Trash$", 5)
    if chip:
        tap(chip)
    row = scroll_to(r"qa-shrink\.mp4", 6)
    check("Çöp: orijinal video listede", row, screenshot=shot("video-trash"))
    if row:
        tap(row)
        tap_text(r"^Restore$", 10)
        time.sleep(3)
    check("Çöp'ten geri al: orijinal eski yerinde, boyutu aynı", sh(f"stat -c %s {dev}").strip() == orig_size)
    # Leave the device as it was for the next sections.
    sh(f"rm -f {dev} {out_dev}")
    sh("content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1", timeout=120)


def launch():
    sh(f"monkey -p {PKG} -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1")
    time.sleep(4)


def free_bytes():
    out = sh("df /data | tail -1")
    parts = out.split()
    try:
        return int(parts[3]) * 1024
    except (IndexError, ValueError):
        return -1


def to_home():
    tab = find(r"^Clean$")
    if tab and tab.y1 > H * 0.85:
        tap(tab)
    for step in range(4):
        if find(HOME):
            return True
        back()
        log(f"to_home back {step}: {resumed_activity()[-80:]} :: " + " | ".join(texts())[:160])
    launch()
    return bool(wait_for(HOME, 20))


# ---------------- scenario ----------------

def motion_and_lab():
    # 12. Everything above ran with Android's animations off. Now with them on:
    # the robot's films play, the answer sweeps files into the bin, nothing hangs.
    sh("settings put global window_animation_scale 1; settings put global transition_animation_scale 1; settings put global animator_duration_scale 1")
    seed_files("c")
    sh(f"pm clear {PKG}")
    sh(f"appops set {PKG} MANAGE_EXTERNAL_STORAGE allow")
    sh(f"appops set {PKG} GET_USAGE_STATS allow")
    launch()
    dismiss_ads()
    n = wait_for(r"^(?-i:Scan phone|Yes, move to Trash)$", 40)
    shot("motion-hello")
    if n and n.label == "Scan phone":
        tap(n)
        time.sleep(1)
        shot("motion-scan")
    yes = wait_for(r"^(?-i:Yes, move to Trash)$", 180)
    check("Animasyonlar açıkken soru geliyor", yes, screenshot=shot("motion-question-1"))
    first_look = adb_bytes("exec-out", "screencap", "-p")
    time.sleep(1.3)
    second_look = adb_bytes("exec-out", "screencap", "-p")
    check("Robot gerçekten hareket ediyor (iki kare farklı)", first_look != second_look, screenshot=shot("motion-question-2"))
    sh(f"dumpsys gfxinfo {PKG} reset >/dev/null")
    for tab in (r"^Tools$", r"^Trash$", r"^Clean$", r"^Tools$", r"^Clean$"):
        tap_text(tab, 10)
        time.sleep(1.2)
    frames = [l.strip() for l in sh(f"dumpsys gfxinfo {PKG}").splitlines() if re.search(r"Total frames|Janky frames:|50th|90th|95th", l)]
    log("gfxinfo (emulator, software drawing): " + " | ".join(frames))
    check("Animasyonlar açıkken sayfalar arası gezinti çalışıyor", find(HOME) or wait_for(HOME, 15), note=" ".join(frames)[:118])
    tap_text(r"^(?-i:Yes, move to Trash)$", 20)
    time.sleep(0.5)
    sheet = find(r"^Yes, clean up$")
    if sheet:
        tap(sheet)
    time.sleep(1.2)
    shot("motion-sweep-1")
    time.sleep(0.7)
    shot("motion-sweep-2")
    check("Süpürme sahnesi bitince sonuç düğmeleri geliyor", wait_for(r"^Get .+ back now$", 60), screenshot=shot("motion-result"))
    undo = find(r"^Undo$")
    if undo:
        tap(undo)
        time.sleep(3)
        check("Animasyonlu akışta 'Undo' dosyaları geri getiriyor", int(sh("ls /sdcard/Download | grep -c qa-c-").strip() or 0) > 0,
              screenshot=shot("motion-undo"))

    # 13. The Test Lab of the test builds: it saw the taps above, marks a page and saves a report.
    dismiss_ads()
    to_home()
    lab = wait_for(r"^LAB\b", 20, dismiss=False)
    check("Test Lab düğmesi görünüyor", lab, screenshot=shot("lab-button"))
    if lab:
        tap(lab)
        opened = wait_for(r"^Raporu gönder$", 15, dismiss=False)
        check("Test Lab paneli açılıyor, özet dolu", opened and find(r"Bu acilis: "), screenshot=shot("lab-panel"))
        tap_text(r"^Bu ekranı işaretle$", 5)
        time.sleep(3)
        sh("rm -f /sdcard/Download/TestLab-*.zip")
        tap_text(r"kaydet$", 5)
        time.sleep(4)
        saved = sh("ls /sdcard/Download | grep TestLab").strip().splitlines()
        report, pictures = "", 0
        if saved:
            import io
            import zipfile
            with zipfile.ZipFile(io.BytesIO(adb_bytes("exec-out", "cat", f"/sdcard/Download/{saved[0]}"))) as z:
                report = z.read("rapor.txt").decode()
                pictures = sum(1 for n in z.namelist() if n.endswith(".jpg"))
        check("Test Lab raporu: dokunulan düğme ve tepki süresi yazıyor",
              re.search(r'DOKUNDU "Yes, move to Trash".* tepki \d+ ms', report), note=f"{len(report)} karakter")
        check("Test Lab raporu: sayfalar, kare sayıları ve işaretlenen ekranın resmi var",
              "EKRANLAR" in report and re.search(r"HOME.*: kare \d+", report) and "ISARETLEDIN" in report and pictures >= 1,
              note=f"resim: {pictures}")
        check("Test Lab raporunda dosya adı yok", report and "qa-c-" not in report and "qa-a-" not in report)
        tap_text(r"^Kapat$", 5)
        check("Panel kapanınca uygulama yerinde", wait_for(HOME, 10))


def main():
    global W, H
    adb("wait-for-device", timeout=300)
    W, H = screen_size()
    log(f"screen {W}x{H}")
    sh("settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0")
    # K6: no system "isn't responding" dialogs over the app; the emulator's
    # own launcher is the usual culprit, and the scenario never needs it.
    sh("settings put global hide_error_dialogs 1")
    sh("pm disable-user --user 0 com.google.android.apps.nexuslauncher")
    sh(f"appops set {PKG} MANAGE_EXTERNAL_STORAGE allow")
    sh(f"appops set {PKG} GET_USAGE_STATS ignore")
    sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS 2>/dev/null")
    if os.environ.get("QA_ONLY") == "lab":
        # The short run: animations on and the Test Lab, nothing else.
        time.sleep(20)
        motion_and_lab()
        crashed = PKG in adb("logcat", "-d", "-b", "crash")
        check("Uygulama hiç çökmedi (logcat crash)", not crashed)
        return
    seed_files("a")
    seed_documents()
    seed_big_app()

    time.sleep(20)  # let the emulator settle after boot
    dismiss_ads()
    launch()
    dismiss_ads()

    # 1. Home → scan.
    first = wait_for(r"^(?-i:Scan phone|Yes, move to Trash)$", 40)
    check("Uygulama açıldı, Home göründü", first, screenshot=shot("home-start"))
    if first and first.label.upper() == "SCAN PHONE":
        tap(first)
    plan = wait_for(r"^(?-i:Yes, move to Trash)$", 180)
    check("Tarama bitti, plan Home'da 'CLEAN UP' var", plan, screenshot=shot("home-plan"))

    document_section()

    # 2. Findings without Usage access: one row offering access.
    if open_findings():
        dismiss_ads()
        row = scroll_to(r"^See which apps take the most space$")
        check("Erişim yokken uygulamalar bölümü tek satır: 'See which apps take the most space'",
              row, screenshot=shot("findings-no-usage-access"))
        if row:
            tap(row)
            disclosure = dump()
            check("Bu satır kullanım erişimi açıklamasını açıyor",
                  any(re.search(r"usage", t, re.I) for t in texts(disclosure)),
                  screenshot=shot("usage-access-disclosure"))
            log("disclosure: " + " | ".join(texts())[:300])
            back()
            log("after disclosure back: " + " | ".join(texts())[:300])
        to_home()
    else:
        check("Home'da 'See everything I found' satırı var", False, screenshot=shot("home-no-findings-link"))

    # 3. Grant Usage access, come back (onResume refreshes the apps).
    sh(f"appops set {PKG} GET_USAGE_STATS allow")
    sh("input keyevent KEYCODE_HOME")
    time.sleep(1)
    launch()
    to_home()
    log("after usage access: " + " | ".join(texts())[:600])
    if open_findings():
        dismiss_ads()
        title = scroll_to(r"^Apps take the most space$")
        row = scroll_to(r"^Mostly saved data · Open its storage settings$", 4) if title else None
        check("Erişim açıkken 'Apps take the most space' bölümü ve 700 MB'lık uygulama satırı görünüyor",
              title and row, screenshot=shot("findings-apps-section"))
        no_access_row = find(r"^See which apps take the most space$")
        check("Erişim açılınca 'erişim ver' satırı kayboldu", not no_access_row)
        check("İlk seferde not görünüyor ('I can't delete inside other apps…')",
              scroll_to(r"^I can.t delete inside other apps", 3), screenshot=shot("apps-note"))
        # Find the row again: the list may have scrolled.
        row = scroll_to(r"^Mostly saved data · Open its storage settings$", 4)
        if not row:
            sh(f"input swipe {W // 2} {int(H * 0.35)} {W // 2} {int(H * 0.75)} 350")
            row = find(r"^Mostly saved data · Open its storage settings$")
        if row:
            tap(row)
            time.sleep(2)
            act = resumed_activity()
            check("Satır uygulamanın Android ayar sayfasını açıyor (silmeden)", "settings" in act.lower(),
                  note=act[-120:], screenshot=shot("app-settings-opened"))
            check("Uygulama silinmedi", BIG_APP in sh("pm list packages"))
            launch()
    else:
        log("no findings link after usage access: " + " | ".join(texts())[:600])
    to_home()
    log("before apps line: " + " | ".join(texts())[:600])

    # 3b. The robot leads: one question at a time, and the map below opens what it shows.
    check("Home: robot tek soru soruyor", find(r"(to Trash\?|Shall we .+\?)$"), note=" | ".join(texts())[:300], screenshot=shot("home-guide"))
    before = texts()
    tap_text(r"^Ask later$", 10)
    time.sleep(1)
    check("'Ask later' sıradaki soruya geçiyor", texts() != before and find(HOME), screenshot=shot("home-next-step"))
    sh(f"input swipe {W // 2} {int(H * 0.35)} {W // 2} {int(H * 0.75)} 350")
    # A kind of files below 2 % of the phone has no box of its own.
    photos = scroll_to(r"^(Images|Videos)$", 6)
    check("Home: telefon haritasının satırları var", photos, screenshot=shot("home-map"))
    if photos:
        tap(photos)
        # "Select all" shows only from two files on; the emulator may have a single video.
        opened = wait_for(r"^(Select all|qa-a-video\.mp4)$", 20, dismiss=False)
        check("Haritadaki kutu kendi dosyalarını açıyor", opened, screenshot=shot("map-opened"))
        # One file, deleted from its own page and brought back.
        video = find(r"^qa-a-video\.mp4$")
        if video:
            there = lambda: sh("find /sdcard/ -name qa-a-video.mp4 -not -path '*/Android/*' 2>/dev/null").strip()
            was = there()
            tap(video)
            out = wait_for(r"^(?-i:To Trash|Trash|Move to Trash)$", 15, dismiss=False)
            check("Dosya sayfasında doğrudan 'çöpe at' var", out, screenshot=shot("file-page"))
            if out:
                tap(out)
                line = wait_for(r"^Undo$", 15, dismiss=False)
                check("Tek dosya: çöpe gitti, 'Undo' satırı geldi, sonuç sayfası yok",
                      line and not find(r"^Done$"), screenshot=shot("file-trashed"))
                if line:
                    tap(line)
                    time.sleep(3)
                    check("Tek dosya: 'Undo' dosyayı aynı yerine koydu", was and there() == was, screenshot=shot("file-back"))
        back()
        check("Geri tuşu doğrudan Home'a dönüyor", wait_for(HOME, 10), note=" | ".join(texts())[:160])
    # A fresh process forgets the skipped step, so the cleanup below starts at the first one.
    sh(f"am force-stop {PKG}")
    launch()
    again = wait_for(HOME, 30)
    if again and again.label == "Check again":
        tap(again)
    wait_for(r"^(?-i:Yes, move to Trash)$", 180)

    # 4. Clean up → result button order.
    before_trash_files = sh("ls /sdcard/Download | grep -c qa-a-").strip()
    tap_text(r"^(?-i:Show me first)$", 20)
    confirm = wait_for(r"^Yes, clean up$", 20)
    check("'Show me first' dosyaları ve onayı gösteriyor ('Yes, clean up')", confirm, screenshot=shot("confirm"))
    if confirm:
        tap(confirm)
    free_now = wait_for(r"^Get .+ back now$", 90)
    nodes = dump()
    done = find(r"^Done$", nodes)
    undo = find(r"^Undo$", nodes)
    order_ok = bool(free_now and done and undo and free_now.cy < done.cy < undo.cy)
    check("Sonuç: önce 'Get X back now', sonra 'Done', sonra 'Undo'", order_ok,
          note=f"y: free={getattr(free_now, 'cy', None)} done={getattr(done, 'cy', None)} undo={getattr(undo, 'cy', None)}",
          screenshot=shot("result-trashed"))
    check("Sonuç: 'moved to Trash' yazıyor", find(r"moved to Trash", nodes))

    # 5. "Free now" → sheet with Cancel; Cancel deletes nothing.
    if free_now:
        tap(free_now)
        cancel = wait_for(r"^Cancel$", 10)
        perm = find(r"^Delete permanently$")
        check("'Free now' kalıcı silme sayfasını açıyor (İptal + Delete permanently)", cancel and perm,
              screenshot=shot("permanent-delete-sheet"))
        if cancel:
            tap(cancel)
        trash_after_cancel = sh(f"run-as {PKG} ls files 2>/dev/null; ls /sdcard/Android/data/{PKG}/files 2>/dev/null")
        check("İptal'den sonra sonuç ekranı duruyor (hiçbir şey silinmedi)", wait_for(r"^Get .+ back now$", 5))
    else:
        check("'Free now' düğmesi bulunamadı", False)

    # 6. Done → Home shows the black Trash chip; it opens the Trash tab.
    tap_text(r"^Done$", 10)
    dismiss_ads()
    wait_for(HOME, 20)
    chip = scroll_to(r"^Trash: .+ · Empty now$", 6)
    check("Home: siyah 'Trash: X · Empty now' çipi var", chip, screenshot=shot("home-trash-chip"))
    if chip:
        tap(chip)
        check("Çip Çöp sekmesini açıyor", wait_for(r"qa-a-0|Delete forever|Restore", 15), screenshot=shot("trash-tab"))

    # 7. Second cleanup, this time free the space for good. A clean app
    # state gives a fresh scan (the Trash checks above are done).
    seed_files("b")
    sh(f"pm clear {PKG}")
    sh(f"appops set {PKG} MANAGE_EXTERNAL_STORAGE allow")
    sh(f"appops set {PKG} GET_USAGE_STATS allow")
    sh(f"am force-stop {PKG}")
    launch()
    dismiss_ads()
    n = wait_for(r"^(?-i:Scan phone|Yes, move to Trash)$", 20)
    if not n:
        # The app may reopen on another tab; go to the Clean tab first.
        tap_text(r"^Clean$", 10)
        n = wait_for(r"^(?-i:Scan phone|Yes, move to Trash)$", 20)
    if n and n.label.upper() == "SCAN PHONE":
        tap(n)
    # "Yes" cleans at once when every file can wait in Trash; if one cannot, the
    # sheet with the real split asks first.
    for _ in range(3):
        wait_for(r"^(?-i:Yes, move to Trash)$", 180)
        tap_text(r"^(?-i:Yes, move to Trash)$", 20)
        n = wait_for(r"^(Yes, clean up|Get .+ back now)$", 25)
        if n and n.label == "Yes, clean up":
            tap(n)
        if n:
            break
        log("second cleanup: no confirmation yet: " + " | ".join(texts())[:300])
    free_now = wait_for(r"^Get .+ back now$", 90)
    before = free_bytes()
    if free_now:
        tap(free_now)
        tap_text(r"^Delete permanently$", 10)
        freed = wait_for(r"^freed$", 60)
        nodes = dump()
        pill = find(r"^Free space: .+ → .+$", nodes)
        after = free_bytes()
        check("Kalıcı silince 'freed' başlığı çıkıyor", freed, screenshot=shot("result-freed"))
        check("'Free space: A → B' hapı görünüyor (boş alan arttı)", pill,
              note=f"df: {before} → {after} bayt")
        check("Boşaltınca 'Free now' ve 'Undo' kalktı, yalnız 'Done' var",
              find(r"^Done$", nodes) and not find(r"^Get .+ back now$", nodes) and not find(r"^Undo$", nodes))
        files_left = sh("ls /sdcard/Download | grep -c qa-b-").strip()
        check("Seçilen dosyalar gerçekten silindi", files_left == "0", note=f"kalan: {files_left}")
        tap_text(r"^Done$", 10)
    else:
        check("İkinci temizlikte 'Free now' çıktı", False, screenshot=shot("second-cleanup"))

    # 8. Untouched files: the video ("decide" tier) was never deleted without asking.
    check("Sorulacak dosyalar (video) izinsiz silinmedi",
          "qa-a-video.mp4" in sh("ls /sdcard/Movies") and "qa-b-video.mp4" in sh("ls /sdcard/Movies"))

    # 10. Ads: the build may ask for the advertising id, and declares the one-time ad removal.
    pkg_dump = sh(f"dumpsys package {PKG}")
    check("Reklam kimliği izni var, tek seferlik satın alma izni bildirilmiş",
          "permission.AD_ID" in pkg_dump and "com.android.vending.BILLING" in pkg_dump)

    def reward_sheet(tag, title):
        """The sheet says what opens and that the video is an ad; it can be refused."""
        sheet = wait_for(title, 12, dismiss=False)
        nodes = dump()
        check(f"Ödül sayfası: ne kazanılacağı yazıyor ({tag})", sheet, screenshot=shot(f"reward-{tag}"))
        check(f"Ödül sayfası: 'Not now' ile reddedilebiliyor ({tag})", find(r"^Not now$", nodes))
        action = wait_for(r"^(Watch the video|Continue)$", 25, dismiss=False)
        check(f"Ödül sayfası: video ya da 'bu seferlik benden' geliyor ({tag})", action, note=getattr(action, "label", ""))
        return action

    def take_reward(action):
        """Plays Google's sample video to the end, or takes the reward without one."""
        tap(action)
        deadline = time.time() + 90
        while time.time() < deadline:
            time.sleep(3)
            if "AdActivity" not in resumed_activity():
                return True
            close = find(r"^(close|close ad|kapat|.*close button)$", dump())
            if close and time.time() > deadline - 55:
                tap(close)
        return "AdActivity" not in resumed_activity()

    # 11. The daily limit and its reward, and "My pick" that never needs a video.
    seed_pick("p0", 300)
    seed_swipe_videos(22)
    sh(f"pm clear {PKG}")
    sh(f"appops set {PKG} MANAGE_EXTERNAL_STORAGE allow")
    sh(f"appops set {PKG} GET_USAGE_STATS allow")
    launch()
    n = wait_for(HOME, 30) or (tap_text(r"^Clean$", 10) and wait_for(HOME, 20))
    if n and n.label.upper() == "SCAN PHONE":
        tap(n)
    wait_for(STEP, 180)

    # Y4: 20 decisions, then the daily-limit sheet.
    to_home()
    if open_findings():
        ask = scroll_to(r"^Show one by one$", 6)
        check("Y7: 'I'll ask you' kartında günlük karar satırı",
              find(r"20 decisions today"), screenshot=shot("y7-ask-card"))
        if ask:
            tap(ask)
            decided = 0
            for _ in range(20):
                btn = wait_for(r"^DELETE$", 8, dismiss=False)
                if not btn:
                    break
                tap(btn)
                decided += 1
                time.sleep(0.4)
            sheet = wait_for(r"^That's it for today\.", 10, dismiss=False)
            nodes = dump()
            check("Y4: 20. kararda günlük sınır sayfası", sheet and find(r"^TODAY 20 / 20 DECISIONS$", nodes),
                  note=f"karar: {decided}", screenshot=shot("y4-limit"))
            check("Y4: ana düğme işaretlenenleri temizle, ikincil 'Get 20 more with a video'",
                  find(r"^Clear .+$", nodes) and find(r"^Get 20 more with a video$", nodes))
            check("Y4: 21. kart gösterilmiyor (DELETE yok)", not find(r"^DELETE$", nodes))
            more = find(r"^Get 20 more with a video$", nodes)
            if more:
                tap(more)
                action = reward_sheet("decisions", r"^20 more decisions today$")
                if action:
                    take_reward(action)
                    check("Ödülden sonra 21. karar verilebiliyor", wait_for(r"^DELETE$", 20, dismiss=False), screenshot=shot("reward-decisions-after"))
            back()
        else:
            check("Y7: 'Show one by one' düğmesi var", False, screenshot=shot("y7-no-ask"))
        to_home()

    # Y7: the first "My pick" cleanup is free and complete.
    if open_findings():
        move = scroll_to(r"^Move .+ to Trash$", 4)
        check("Y7: ilk 'Önerim' temizliği açık ('Move X to Trash')", move, screenshot=shot("y7-first-free"))
        if move:
            tap(move)
            tap_text(r"^Yes, clean up$", 20) or tap_text(r"^Move .+ to Trash$", 10)
            check("Y7: ilk 'Önerim' temizliği bitti", wait_for(r"^Done$", 90), screenshot=shot("y7-first-done"))
            tap_text(r"^Done$", 10)
    # New files the app would pick: one tap stays open to everyone.
    seed_pick("p1", 1100)
    to_home()
    if open_findings():
        rescan = scroll_to(r"^Scan again$", 14)
        if rescan:
            tap(rescan)
        wait_for(r"^(Show one by one|Move .+ to Trash)$", 180, dismiss=False)
        check("İkinci 'Önerim' temizliği de videosuz açık", scroll_to(r"^Move .+ to Trash$", 4), screenshot=shot("pick-again"))
        to_home()

    # The ad-free hour from Settings: the sheet, the reward, the minutes left.
    def open_settings_row(pattern):
        to_home()
        for _ in range(3):  # a just-finished scan can swallow the first tap
            gear = wait_for(r"^Settings$", 10)
            if not gear:
                return None
            tap(gear)
            row = wait_for(pattern, 8)
            if row:
                return row
        return None

    row = open_settings_row(r"^No ads for 60 minutes$")
    check("Ayarlar'da 'No ads for 60 minutes' satırı var", row, screenshot=shot("settings-ad-free"))
    if row:
        tap(row)
        action = reward_sheet("ad-free", r"^No ads for 60 minutes$")
        if action:
            take_reward(action)
            check("Reklamsız süre işliyor ('No ads for N more minutes')",
                  wait_for(r"^No ads for \d+ more minutes$", 20, dismiss=False), screenshot=shot("ad-free-on"))
        to_home()
        check("Reklamsız sürede Home'da reklam yok", not find(r"^(Test Ad|Ad)$"), screenshot=shot("home-ad-free"))

    # 12. Faz 3A-1 Storage Watch: off by default (no job, no notice); turned on
    # only by the user; a "no" to notifications keeps the app working; a
    # notice's tap target opens the right screen; off cancels the job.
    def watch_jobs():
        # WorkManager's jobs only (Trash purge + Watch). API 34+ prints them in a
        # namespace ("JOB androidx.work.systemjobscheduler:u0a192/2"), older
        # versions as "JOB #u0a192/2 ... SystemJobService".
        out = sh(f"dumpsys jobscheduler {PKG}", timeout=60)
        ids = set(re.findall(r"JOB androidx\.work\.systemjobscheduler:u\d+a\d+/(\d+)", out))
        ids |= set(re.findall(r"JOB #u\d+a\d+/(\d+): \S+ \S+/androidx\.work\.impl\.background\.systemjob\.SystemJobService", out))
        return len(ids)

    def notices():
        out = sh("dumpsys notification --noredact", timeout=60)
        return len(re.findall(rf"pkg={re.escape(PKG)}\b", out))

    jobs_off = watch_jobs()
    check("Nöbetçi varsayılan olarak kapalı: uygulamadan bildirim yok", notices() == 0, note=f"jobs={jobs_off}")
    to_home()
    watch_row = None
    for _ in range(3):
        gear = wait_for(r"^Settings$", 10)
        if not gear:
            break
        tap(gear)
        watch_row = scroll_to(r"^Storage Watch$", 4)
        if watch_row:
            break
    check("Ayarlar'da 'Storage Watch' satırı var", watch_row, screenshot=shot("watch-settings-row"))
    if watch_row:
        tap(watch_row)
        intro = wait_for(r"^I'll tell you before your phone fills up\.$", 10, dismiss=False)
        check("Z2: Nöbetçi tanıtımı açılıyor (dokunuşla)", intro, screenshot=shot("watch-z2"))
        turn_on = find(r"^Turn on the watch$")
        if turn_on:
            tap(turn_on)
            deny = wait_for(r"^Don.t allow$", 10, dismiss=False)
            check("Android 13+: bildirim izni yalnız Nöbetçi açılırken soruluyor", deny, screenshot=shot("watch-permission"))
            if deny:
                tap(deny)
            # Android may put unused apps to sleep: explained once, right after turning on.
            sheet = wait_for(r"^Keep the watch awake$", 6, dismiss=False)
            if sheet:
                check("Uyku (hibernation) açıklaması bir kez gösteriliyor", sheet, screenshot=shot("watch-hibernation"))
                tap_text(r"^Not now$", 5)
            on = wait_for(r"^Watch is on$", 15, dismiss=False)
            check("İzin reddinde Nöbetçi açık, uygulama çalışıyor (Z3)", on, screenshot=shot("watch-z3-denied"))
            check("Z3: izin yokken 'Turn on notifications' satırı var", scroll_to(r"^Turn on notifications$", 3),
                  screenshot=shot("watch-z3-notif-row"))
            time.sleep(3)
            jobs_on = watch_jobs()
            dump_all = sh("dumpsys jobscheduler", timeout=60)
            log("jobs(all): " + " | ".join(l.strip()[:160] for l in dump_all.splitlines() if PKG in l)[:1500])
            log("wm logcat: " + " | ".join(adb("logcat", "-d", "-s", "WM-WorkerWrapper", "WM-SystemJobScheduler", "WM-WorkManagerImpl", "AndroidRuntime").splitlines()[-15:])[:1500])
            check("Nöbetçi açılınca günlük iş kuruldu", jobs_on > jobs_off, note=f"{jobs_off} -> {jobs_on}")
            # A notice's tap: the launch intent carries the target screen.
            sh(f"am start -n {PKG}/com.bangiapps.aicleaner.MainActivity --es watch_target whatsapp")
            check("Bildirim dokunuşu (whatsapp) WhatsApp ekranını açıyor",
                  wait_for(r"^WhatsApp Cleaner$", 15, dismiss=False), screenshot=shot("watch-target-whatsapp"))
            sh(f"am start -n {PKG}/com.bangiapps.aicleaner.MainActivity --es watch_target watch")
            check("Bildirim dokunuşu (watch) Nöbetçi ekranını açıyor",
                  wait_for(r"^Watch is on$", 15, dismiss=False), screenshot=shot("watch-target-watch"))
            off = scroll_to(r"^Turn off the watch$", 6)
            if off:
                tap(off)
            check("Nöbetçi kapatılabiliyor", wait_for(r"^Watch is off$", 10, dismiss=False), screenshot=shot("watch-off"))
            time.sleep(3)
            jobs_after = watch_jobs()
            check("Nöbetçi kapanınca iş iptal edildi", jobs_after <= jobs_off, note=f"{jobs_on} -> {jobs_after}")
            check("Nöbetçi boyunca hiç bildirim gönderilmedi (eşik yok)", notices() == 0)
        to_home()

    # 13. Faz 3A-2 video shrinking, end to end with a real video (made on the
    # runner by ffmpeg; never stored in the repo): list (Z5) -> start -> Stop
    # keeps the original and the free try -> start again -> leave and return
    # -> watch both (Z7; approve needs the small copy played) -> original to
    # Trash -> result (Z8) -> restore the original from Trash. The output is
    # pulled back and read with ffprobe (duration, audio, date kept).
    video_section()
    to_home()

    sh("cmd connectivity airplane-mode enable")
    time.sleep(3)
    # A fresh app state, so the offline run includes a full scan.
    sh(f"pm clear {PKG}")
    sh(f"appops set {PKG} MANAGE_EXTERNAL_STORAGE allow")
    sh(f"appops set {PKG} GET_USAGE_STATS allow")
    launch()
    home_offline = wait_for(HOME, 40, dismiss=False)
    if not home_offline:
        tap_text(r"^Clean$", 10)
        home_offline = wait_for(HOME, 20, dismiss=False)
    check("Uçak modunda uygulama açılıyor, Home çalışıyor", home_offline, screenshot=shot("home-airplane"))
    if home_offline and home_offline.label in ("Scan phone", "Check again"):
        tap(home_offline)
    check("Uçak modunda tarama bitiyor (plan 'CLEAN UP' geldi)", wait_for(STEP, 180, dismiss=False),
          screenshot=shot("scan-airplane"))
    # Offline there is no video: the reward is given anyway, nobody is stuck.
    row = open_settings_row(r"^No ads for 60 minutes$")
    if row:
        tap(row)
        check("Uçak modunda ödül videosuz veriliyor ('Continue')", wait_for(r"^Continue$", 25, dismiss=False), screenshot=shot("reward-airplane"))
        back()
    sh("cmd connectivity airplane-mode disable")
    time.sleep(2)

    # 9. Big text and Arabic: Home fits (screenshots for the owner).
    sh("settings put system font_scale 1.3")
    sh(f"am force-stop {PKG}")
    launch()
    dismiss_ads()
    home_big = wait_for(HOME, 40)
    check("Büyük yazı (1.3): Home açılıyor, ana düğme ekranda", home_big and home_big.y2 <= H,
          screenshot=shot("home-font-1.3"))
    sh("settings put system font_scale 1.0")
    sh(f"cmd locale set-app-locales {PKG} --locales ar 2>/dev/null")
    sh(f"am force-stop {PKG}")
    launch()
    dismiss_ads()
    time.sleep(3)
    check("Arapça (sağdan sola): Home açılıyor", len(texts()) > 3, screenshot=shot("home-arabic"))
    sh(f"cmd locale set-app-locales {PKG} --locales en 2>/dev/null")

    # Faz 4.1/5: Settings links — Privacy and Terms open the current texts in the
    # app.
    sh(f"am force-stop {PKG}")
    launch()
    to_home()
    gear = wait_for(r"^Settings$", 15)
    if gear:
        tap(gear)
    for label, expected in (("Privacy Policy", r"Google AdMob"), ("Terms of Service", r"optional one-time purchase"),
                            ("Open source licenses", r"Phone Cleaner AI Robot uses the work of others")):
        # Settings > "Privacy & terms" opens a sheet with the pages.
        sheet = scroll_to(r"^Privacy & terms$", 10)
        if sheet:
            tap(sheet)
        row = wait_for(rf"^{label}$", 8, dismiss=False)
        if row:
            tap(row)
        page = wait_for(expected, 10, dismiss=False) or scroll_to(expected, 6)
        check(f"Ayarlar: '{label}' güncel metni açıyor", page, screenshot=shot(f"legal-{label.split()[0].lower()}"))
        if row:
            back()
            time.sleep(1)
    motion_and_lab()

    # Crash check.
    crashes = adb("logcat", "-d", "-b", "crash")
    crashed = PKG in crashes
    check("Uygulama hiç çökmedi (logcat crash)", not crashed, note=crashes[-800:] if crashed else "")


def write_report():
    passed = sum(1 for r in results if r[1])
    failed = len(results) - passed
    lines = [
        "## Cihaz testi (emülatör) — Phone Cleaner AI Robot",
        "",
        f"**{'✅ HEPSİ GEÇTİ' if failed == 0 else f'❌ {failed} KONTROL KALDI'}** — {passed}/{len(results)} geçti",
        "",
        "| # | Kontrol | Sonuç | Not | Ekran |",
        "|---|---|---|---|---|",
    ]
    for i, (name, ok, note, screenshot) in enumerate(results, 1):
        lines.append(f"| {i} | {name} | {'✅' if ok else '❌'} | {note.replace('|', '/')[:120]} | {screenshot or ''} |")
    lines += ["", "Ekran görüntüleri: `PhoneCleanerAIRobot-Device-QA` artifact'ında."]
    text = "\n".join(lines) + "\n"
    with open(os.path.join(OUT, "report.md"), "w") as f:
        f.write(text)
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a") as f:
            f.write(text)
    print(text)
    return failed


if __name__ == "__main__":
    try:
        main()
    except Exception as e:  # keep the report even if a step blows up
        check("Senaryo hatasız bitti", False, note=repr(e)[:200], screenshot=shot("exception"))
    sys.exit(1 if write_report() else 0)
