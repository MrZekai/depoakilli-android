#!/usr/bin/env python3
"""
Faz 4.3: clean store screenshots of 2.0 in every app language (debug build,
demo data, demo status bar): Home, scan result, video candidates, before/after
(a real shrink), and Storage Watch
(plans still "loading" from Play).
Usage: capture_store.py <video.mp4> <out dir>  ->  <out>/<locale>/<NN-name>.png
"""
import os
import sys
import time

sys.path.insert(0, os.path.dirname(__file__))
import capture_video as cv  # noqa: E402

qa = cv.qa
PKG = cv.PKG
OUT = cv.OUT
results = []


def check(name, ok):
    results.append((name, bool(ok)))
    cv.log(("PASS " if ok else "FAIL ") + name)


def start(tag, *extras):
    qa.sh(f"am force-stop {PKG}")
    qa.sh(f"cmd locale set-app-locales {PKG} --locales {tag}")
    time.sleep(1)
    qa.sh(f"am start -n {PKG}/com.mrzekai.depoakilli.MainActivity " + " ".join(extras))
    time.sleep(4)
    cv.clear_system_dialogs()


def seed_junk():
    """Old unfinished downloads and an old big file: Home has something to clear."""
    stamp = time.strftime("%Y%m%d%H%M", time.gmtime(time.time() - 40 * 86400))
    for i in range(3):
        path = f"/sdcard/Download/movie-part-{i}.crdownload"
        qa.sh(f"dd if=/dev/urandom of={path} bs=1048576 count=350 2>/dev/null; touch -m -t {stamp} {path}", timeout=240)
    # An old big archive in Downloads: the "ask me" layer, so the scan result has rows.
    old = time.strftime("%Y%m%d%H%M", time.gmtime(time.time() - 150 * 86400))
    qa.sh(f"truncate -s 1400M /sdcard/Download/photos-backup-2025.zip; touch -m -t {old} /sdcard/Download/photos-backup-2025.zip")
    qa.sh("content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1", timeout=120)


def capture(listing, tag, vdir, index):
    s = cv.strings(vdir)
    out = os.path.join(OUT, listing)
    os.makedirs(out, exist_ok=True)
    # 1. Home after the scan, 2. what it found — from a clean state each time
    # (no Watch, no Trash left from the language before).
    qa.sh(f"am force-stop {PKG}")
    qa.sh(f"pm clear {PKG}")
    qa.sh("rm -rf /sdcard/.SmartCleanerTrash")
    qa.sh(f"appops set {PKG} MANAGE_EXTERNAL_STORAGE allow")
    qa.sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    time.sleep(2)
    start(tag)
    cta = qa.wait_for(cv.rx(s["home_cta_clean"]) + "|" + cv.rx(s["home_cta_clean"].upper()), 150, dismiss=False)
    time.sleep(2)
    cv.shot(out, "01-home")
    check(f"{listing}: Home", cta)
    more = qa.scroll_to(cv.rx(s["home_review_rest"]), 3)
    if more:
        qa.tap(more)
        time.sleep(3)
        cv.shot(out, "02-scan-result")
    check(f"{listing}: scan result", more)
    # 3./4. video candidates and before/after: a real shrink (capture_video).
    sub = os.path.join(OUT, "_video", listing)
    cv.OUT = os.path.join(OUT, "_video")
    ok = cv.capture(listing, tag, vdir, index)
    for src, dst in (("01-z5-list", "03-video-candidates"), ("03-z7-compare", "04-before-after")):
        p = os.path.join(sub, src + ".png")
        if os.path.exists(p):
            os.replace(p, os.path.join(out, dst + ".png"))
    check(f"{listing}: video candidates and before/after",
          all(os.path.exists(os.path.join(out, n + ".png")) for n in ("03-video-candidates", "04-before-after")))
    # 5. Storage Watch with a demo week.
    start(tag, "--es demo_watch seed --es watch_target watch")
    time.sleep(4)
    watch = qa.wait_for(cv.rx(s["watch_screen_title"]), 20, dismiss=False)
    cv.shot(out, "05-watch")
    check(f"{listing}: Watch", watch)
    # The paywall is not in the store set (Fable 2.0-b: a "loading plans" frame does not sell).

def main():
    qa.adb("wait-for-device", timeout=300)
    qa.W, qa.H = qa.screen_size()
    qa.sh("settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0")
    time.sleep(15)
    qa.sh(f"appops set {PKG} MANAGE_EXTERNAL_STORAGE allow")
    qa.sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    cv.demo_status_bar()
    seed_junk()
    for index, (listing, tag, vdir) in enumerate(cv.LOCALES):
        cv.log(f"=== {listing}")
        try:
            capture(listing, tag, vdir, index)
        except Exception as e:  # one language must not stop the rest
            cv.log(f"{listing} failed: {e!r}")
            check(f"{listing}: no exception", False)
    cv.log(f"{sum(1 for _, r in results if r)}/{len(results)} PASS")
    return 0


if __name__ == "__main__":
    sys.exit(main())
