#!/usr/bin/env python3
"""Installs the released app on a connected phone or emulator and uses it like a person would.

Unlike the other tests this runs the real package on real Android: shrunk code, the encrypted key store,
notifications, a stop halfway and the lock of the phone. It erases the app's data and sets the phone code to
1234 for a moment, so only use it on an emulator or a test phone.

    python3 tools/try_android.py cadans-android.apk pictures/
"""

import pathlib
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

APP = "app.cadans"
CODE = "1234"
ROOT = pathlib.Path(__file__).resolve().parent.parent
TEXTS = {}
for line in (ROOT / "i18n/strings.psv").read_text().splitlines():
    if "|" in line and not line.startswith("#"):
        key, english = [part.strip() for part in line.split("|")[:2]]
        TEXTS[key] = english


def adb(*args, check=True, binary=False, seconds=120):
    done = subprocess.run(["adb", *args], capture_output=True, timeout=seconds)
    if check and done.returncode != 0:
        raise RuntimeError(f"adb {' '.join(args)}: {done.stderr.decode()[-500:]}")
    return done.stdout if binary else done.stdout.decode(errors="replace")


def shell(command, check=True):
    return adb("shell", command, check=check)


class Phone:
    def __init__(self, pictures):
        self.pictures = pictures
        pictures.mkdir(parents=True, exist_ok=True)
        size = re.findall(r"(\d+)x(\d+)", shell("wm size"))[-1]
        self.width, self.height = int(size[0]), int(size[1])
        self.sdk = int(shell("getprop ro.build.version.sdk"))

    def nodes(self):
        # While something moves the dump can fail, so an empty answer only means: try again.
        file = "/sdcard/screen.xml"
        raw = shell(f"rm -f {file}; uiautomator dump {file} > /dev/null; cat {file}", check=False)
        found = re.search(r"<\?xml.*</hierarchy>", raw, re.S)
        self.seen = list(ET.fromstring(found.group(0)).iter("node")) if found else []
        stuck = next((w for node in self.seen for w in self.words(node) if "isn't responding" in w or "keeps stopping" in w), None)
        if stuck:
            # A slow virtual phone says this about its own home screen. About this app it is a fault.
            if "Cadans" in stuck:
                raise AssertionError(stuck)
            print(f"Android says: {stuck}", flush=True)
            button = next((self.middle(node) for word in ("Wait", "Close app") for node in self.seen if word in self.words(node)), None)
            if button:
                shell(f"input tap {button[0]} {button[1]}")
                time.sleep(1)
            self.seen = []
        return self.seen

    @staticmethod
    def words(node):
        return [w for w in (node.get("text"), node.get("content-desc")) if w]

    def find(self, wanted, part=False, kind=None):
        for node in self.nodes():
            if kind and kind not in node.get("class", ""):
                continue
            if not wanted or any(wanted in w if part else wanted == w for w in self.words(node)):
                place = self.middle(node)
                if place:
                    return place
        return None

    @staticmethod
    def middle(node):
        box = [int(n) for n in re.findall(r"-?\d+", node.get("bounds"))]
        return ((box[0] + box[2]) // 2, (box[1] + box[3]) // 2) if box[2] > box[0] and box[3] > box[1] else None

    def see(self, wanted, part=False, kind=None, seconds=20, scroll=True):
        end = time.time() + seconds
        passes = 0
        while time.time() < end:
            place = self.find(wanted, part, kind)
            if place:
                return place
            passes += 1 if self.seen else 0
            if scroll and passes > 2:
                self.swipe()
        self.shoot("not-found")
        raise AssertionError(f"Not on screen: {wanted!r}. There is: {[w for n in self.nodes() for w in self.words(n)][:60]}")

    def tap(self, wanted, **options):
        x, y = self.see(wanted, **options)
        shell(f"input tap {x} {y}")
        time.sleep(0.6)

    def tap_one(self, *choices):
        """For buttons of Android itself, which are named differently in every version."""
        end = time.time() + 15
        while time.time() < end:
            for choice in choices:
                place = self.find(choice)
                if place:
                    shell(f"input tap {place[0]} {place[1]}")
                    time.sleep(0.6)
                    return
        self.shoot("not-found")
        raise AssertionError(f"None of {choices} on screen")

    def type(self, text):
        shell(f"input text {text}")
        time.sleep(0.4)

    def fill(self, label, text):
        self.tap(label, part=True)
        self.type(text)

    def swipe(self, back=False):
        middle, low, high = self.width // 2, int(self.height * 0.7), int(self.height * 0.4)
        shell(f"input swipe {middle} {high if back else low} {middle} {low if back else high} 300")
        time.sleep(0.4)

    def gone(self, wanted, part=False):
        for _ in range(10):
            if self.find(wanted, part) is None:
                return
            time.sleep(0.5)
        raise AssertionError(f"Still on screen: {wanted!r}")

    def part(self, name, card=False):
        """Goes to one of the four parts of the app and checks that it was chosen: with the bar, or with a card above it."""
        def places():
            # The bar comes after everything else. Android can put the name of the chosen part in a node inside it.
            return [node for node in self.nodes() if any(name in self.words(inside) for inside in node.iter("node"))]

        def chosen():
            return any(node.get("selected") == "true" for node in places())

        def place():
            named = [node for node in self.nodes() if name in self.words(node)]
            return self.middle(named[0 if card else -1]) if named else None
        self.see(name, scroll=False)
        x, y = place()
        shell(f"input tap {x} {y}")
        for _ in range(8):
            time.sleep(0.5)
            if chosen():
                return
        self.shoot(f"stuck-{name.lower()}")
        there = [(self.words(node), node.get("selected"), node.get("bounds")) for node in self.nodes()][-12:]
        shell(f"input tap {x} {y}")
        time.sleep(2)
        raise AssertionError(f"One tap at {x},{y} did not open {name!r}, a second one {'did' if chosen() else 'did not either'}. {there}")

    def shoot(self, name):
        picture = adb("exec-out", "screencap", "-p", binary=True)
        # Android gives nothing while the app keeps its screens secret, as it does with the app lock on.
        if picture.startswith(b"\x89PNG"):
            (self.pictures / f"android-{self.sdk}-{name}.png").write_bytes(picture)
        else:
            print(f"No picture allowed: {name}", flush=True)

    def start(self):
        """Returns how long it took in ms. The wait has a limit, because Android waits forever for an app that crashes."""
        try:
            answer = adb("shell", f"am start -W -n {APP}/app.cadans.android.MainActivity", check=False, seconds=60)
        except subprocess.TimeoutExpired:
            answer = "no answer within a minute"
        self.alive()
        time_taken = re.search(r"TotalTime: (\d+)", answer)
        if not time_taken:
            raise AssertionError(f"The app did not start: {answer.strip()[-500:]}")
        return int(time_taken.group(1))

    def stop(self):
        shell(f"am force-stop {APP}")

    def alive(self):
        crash = adb("logcat", "-d", "-b", "crash", check=False)
        mine = [part for part in crash.split("FATAL EXCEPTION") if f"Process: {APP}" in part]
        if mine:
            raise AssertionError("The app crashed: FATAL EXCEPTION" + mine[-1][:4000])


def say(step):
    print(f"-- {step}", flush=True)


def introduce(phone, t):
    say("Introduction")
    phone.tap(t["GetStarted"])
    phone.tap(t["DateLabel"], part=True)
    # This field asks for the keyboard itself. A tap while the window moves up for it would land next to it and close it.
    phone.see("", part=True, kind="EditText", scroll=False)
    time.sleep(2)
    phone.type("05171994")
    phone.shoot("born")
    phone.tap(t["Done"], scroll=False)
    phone.tap(t["Continue"])
    phone.tap(t["Goal_BuildMuscle"])
    phone.tap(t["Continue"])
    phone.tap(t["Activity_Gym"])
    phone.tap(t["Continue"])
    phone.tap(t["Experience_Intermediate"])
    phone.tap(t["Continue"])
    phone.tap(t["Continue"])
    phone.tap(t["FullGym"])
    phone.tap(t["Continue"])
    phone.fill(t["Height"], "178")
    phone.fill(t["Metric_Weight"], "76.4")
    phone.shoot("body")
    phone.tap(t["Continue"])
    phone.shoot("health-data")
    phone.tap(t["Continue"])
    phone.tap(t["Permission_Training"])
    phone.tap(t["Continue"])
    phone.see(t["ReadyTitle"])
    phone.shoot("plan")
    phone.tap(t["UsePlan"])
    phone.see(t["StartWorkout"])
    phone.shoot("today")
    # The clock has to stay readable while the cards slide underneath it.
    phone.swipe()
    time.sleep(1)
    phone.shoot("today-scrolled")
    for _ in range(3):
        phone.swipe(back=True)
    phone.see(t["StartWorkout"])


def count(phone, t):
    say("Counting with the camera")
    phone.tap(f"{t['More']}: ", part=True, scroll=False)
    phone.tap(t["CountWithCamera"], scroll=False)
    phone.tap_one("While using the app", "Allow", "ALLOW")
    phone.see(t["CountStepIntoView"], scroll=False)
    time.sleep(4)
    phone.shoot("count")
    phone.alive()
    phone.tap(t["Close"], scroll=False)
    phone.gone(t["CountPrivacy"], part=True)


def train(phone, t):
    say("Workout with a rest timer, interrupted by a stop of the app")
    phone.tap(t["StartWorkout"])
    if phone.sdk >= 33:
        phone.tap_one("Allow")
    first = f"{t['SetLabel'].format(1)}"
    phone.tap(f"{t['WeightKg']}, {first}")
    phone.type("82.5")
    phone.tap(f"{t['Reps']}, {first}")
    phone.type("8")
    phone.tap(t["MarkDone"].format(1), scroll=False)
    phone.see(t["SkipRest"])
    phone.shoot("workout")
    count(phone, t)
    posted = shell("dumpsys notification --noredact")
    assert f"pkg={APP}" in posted, "No notification during the workout"
    assert APP in shell(f"dumpsys activity services {APP}"), "No service during the workout"
    shell("cmd statusbar expand-notifications", check=False)
    time.sleep(1.5)
    phone.shoot("rest-notification")
    shell("cmd statusbar collapse", check=False)
    phone.stop()
    phone.start()
    phone.tap(t["ResumeWorkout"])
    phone.see("82.5", part=True)
    phone.tap(t["Done"])
    phone.tap(t["FinishWorkout"])
    phone.see(t["WorkoutDone"])
    phone.shoot("workout-done")
    shell("input keyevent BACK")


def eat(phone, t):
    say("Finding and logging food")
    phone.part(t["TabFood"], card=True)
    phone.tap(f"{t['AddFood']}: {t['Meal_Breakfast']}")
    phone.tap("", part=True, kind="EditText")
    phone.type("banana")
    phone.see("banana", part=True)
    phone.shoot("search")
    phone.tap("Banan", part=True, kind="TextView")
    phone.fill(t["AmountGrams"], "120")
    phone.shoot("portion")
    phone.tap(t["Add"])
    phone.see("Banan", part=True)
    phone.shoot("food")


def lock(phone, t):
    say("App lock with the real code of the phone")
    phone.part(t["TabTraining"])
    phone.shoot("training")
    phone.part(t["TabHealth"])
    phone.shoot("health")
    shell(f"locksettings set-pin {CODE}")
    try:
        phone.part(t["TabToday"])
        phone.tap(t["Settings"], scroll=False)
        phone.tap(t["AppLock"])
        time.sleep(2)
        phone.type(CODE)
        shell("input keyevent ENTER")
        time.sleep(2)
        phone.shoot("lock-on")
        phone.stop()
        phone.start()
        time.sleep(3)
        shell("input keyevent BACK")
        phone.see(t["LockedTitle"], scroll=False)
        phone.shoot("locked")
        assert phone.find(t["TabToday"]) is None, "The app shows behind the lock"
        phone.tap(t["Unlock"], scroll=False)
        time.sleep(2)
        phone.type(CODE)
        shell("input keyevent ENTER")
        phone.gone(t["LockedTitle"])
        phone.see(t["TabToday"], scroll=False)
    finally:
        shell(f"locksettings clear --old {CODE}", check=False)


def main():
    package, pictures = sys.argv[1], pathlib.Path(sys.argv[2])
    phone = Phone(pictures)
    say(f"Android API {phone.sdk}, {phone.width}x{phone.height}")
    for name in ("window_animation_scale", "transition_animation_scale", "animator_duration_scale"):
        shell(f"settings put global {name} 0")
    shell("svc power stayon true")
    shell("settings put secure show_ime_with_hard_keyboard 0")
    adb("uninstall", APP, check=False)
    print(adb("install", package).strip())
    adb("logcat", "-c", check=False)
    failed = []
    try:
        phone.start()
    except AssertionError as problem:
        print(f"FAILED start: {problem}", flush=True)
        phone.shoot("failed-start")
        print(adb("logcat", "-d", "-t", "300", "*:W", check=False)[-12000:])
        sys.exit(1)
    for step in (introduce, train, eat, lock):
        try:
            step(phone, TEXTS)
            phone.alive()
        except Exception as problem:  # noqa: BLE001 - the other steps still tell something
            failed.append(f"{step.__name__}: {type(problem).__name__}: {problem}")
            print(f"FAILED {failed[-1]}", flush=True)
            phone.shoot(f"failed-{step.__name__}")
            if step is introduce:
                break
            adb("logcat", "-c", "-b", "crash", check=False)
            phone.stop()
            phone.start()
    phone.stop()
    print("Cold start in ms:", phone.start())
    print("Memory:", next((line.strip() for line in shell(f"dumpsys meminfo {APP}").splitlines() if "TOTAL PSS" in line or line.strip().startswith("TOTAL")), "?"))
    if failed:
        print(adb("logcat", "-d", "-t", "300", "*:W", check=False)[-12000:])
        sys.exit(1)
    print("Everything worked")


if __name__ == "__main__":
    main()
