"""Build, run, test and take pictures of the app with one short command each.

    python3 tools/dev.py setup [DEVICE ...]              create the emulators that are missing
    python3 tools/dev.py build [debug|release]           build the app and print where the APK is
    python3 tools/dev.py run DEVICE [debug|release]      build the app and open it on a device
    python3 tools/dev.py check                           the tests and checks that need no device
    python3 tools/dev.py test [DEVICE ...]               the tests on devices, all at the same time
    python3 tools/dev.py screenshots [DEVICE ...]        pictures of every screen, in build/screenshots

DEVICE is one of the names in DEVICES below, or "phone" for a real phone that is connected.
Without a device, setup, test and screenshots use all the emulators.

Emulators that are off are started without a window, and stopped again at the end. "run" opens a
window and leaves it open. The tests remove the app from the device, together with its downloads.

Needs Python 3.10 or newer, Java 17 or newer, and ANDROID_HOME set to the folder of an Android SDK
with its Command-line Tools. Works on Linux and Windows.
"""

import argparse
import os
import re
import shutil
import subprocess
import sys
import xml.etree.ElementTree as ET
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
from pathlib import Path

ANDROID = Path(__file__).resolve().parents[1]
PACKAGE = "app.talqeen"
APK = "app/build/outputs/apk/{0}/app-{0}.apk"
TEST_APK = "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
PICTURES_ON_DEVICE = "/data/local/tmp/talqeen-screenshots"
PHONE = "phone"

# Short name: name of the emulator, its hardware, its system. The project riyad uses the same emulators.
DEVICES = {
    "android7": ("Phone_API_24", "Nexus 5X", "system-images;android-24;google_apis;x86_64"),
    "android10": ("Phone_API_29", "small_phone", "system-images;android-29;google_apis;x86_64"),
    "android13": ("Phone_API_33", "pixel_7_pro", "system-images;android-33;google_apis;x86_64"),
    "android17": ("Phone_API_37", "medium_phone", "system-images;android-37.0;google_apis_playstore;x86_64"),
    "tablet": ("Tablet_API_36", "medium_tablet", "system-images;android-36;google_apis;x86_64"),
}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True, metavar="COMMAND")
    variants = ["debug", "release"]
    commands.add_parser("setup").add_argument("devices", nargs="*", choices=[*DEVICES, []])
    commands.add_parser("build").add_argument("variant", nargs="?", default="debug", choices=variants)
    run_parser = commands.add_parser("run")
    run_parser.add_argument("device", choices=[*DEVICES, PHONE])
    run_parser.add_argument("variant", nargs="?", default="debug", choices=variants)
    commands.add_parser("check")
    commands.add_parser("test").add_argument("devices", nargs="*", choices=[*DEVICES, PHONE, []])
    commands.add_parser("screenshots").add_argument("devices", nargs="*", choices=[*DEVICES, PHONE, []])
    args = parser.parse_args()

    match args.command:
        case "setup":
            setup(args.devices or list(DEVICES))
        case "build":
            gradle(f":app:assemble{args.variant.capitalize()}")
            print(ANDROID / APK.format(args.variant))
        case "run":
            run(args.device, args.variant)
        case "check":
            gradle("test", "lint")
        case "test":
            test(args.devices or created_emulators())
        case "screenshots":
            screenshots(args.devices or created_emulators())


# The commands


def setup(devices: list[str]) -> None:
    existing = emulators()
    for device in devices:
        name, hardware, system = DEVICES[device]
        if name in existing:
            print(f"{device}: {name} is already there")
            continue
        print(f"{device}: creating {name}", flush=True)
        if not (sdk() / system.replace(";", "/")).is_dir():
            subprocess.run([tool("cmdline-tools/latest/bin/android"), "sdk", "install", system.replace(";", "/")], check=True)
        # avdmanager is deprecated, but its successor, "android emulator create", can't choose the Android version yet
        command = [tool("cmdline-tools/latest/bin/avdmanager"), "create", "avd"]
        command += ["--name", name, "--device", hardware, "--package", system]
        # Without the quotes, Windows cuts the name of the system at every semicolon
        windows = " ".join(f'"{part}"' for part in command)
        subprocess.run(windows if os.name == "nt" else command, check=True, stdout=subprocess.DEVNULL)


def run(device: str, variant: str) -> None:
    gradle(f":app:assemble{variant.capitalize()}")
    serial = connected_phone() if device == PHONE else start(device, window=True)
    adb(serial, "install", "-r", str(ANDROID / APK.format(variant)))
    adb(serial, "shell", "am", "start", "-n", f"{PACKAGE}/.MainActivity")


def test(devices: list[str]) -> None:
    results = ANDROID / "app/build/outputs/androidTest-results/connected"
    shutil.rmtree(results, ignore_errors=True)
    # Building first keeps the emulators from waiting for it
    gradle(":app:assembleDebug", ":app:assembleDebugAndroidTest")
    with started(devices) as serials:
        # The Android plugin tests on all the devices in this list at the same time
        gradle(
            ":app:connectedDebugAndroidTest",
            f"-Pandroid.testInstrumentationRunnerArguments.notClass={PACKAGE}.ScreenshotsTest",
            env={"ANDROID_SERIAL": ",".join(serials.values())},
            check=False,
        )
    outcomes = read_results(results)
    all_passed = True
    print()
    for device, serial in serials.items():
        passed, failed = outcomes.get(serial, (0, []))
        all_passed &= passed > 0 and not failed
        print(f"{device}: {passed} passed, {len(failed)} failed" if passed or failed else f"{device}: NO TESTS RAN")
        for name in failed:
            print(f"  FAILED {name}")
    if not all_passed:
        sys.exit(f"Report: {ANDROID / 'app/build/reports/androidTests/connected'}")


def screenshots(devices: list[str]) -> None:
    gradle(":app:assembleDebug", ":app:assembleDebugAndroidTest")
    with started(devices) as serials, ThreadPoolExecutor() as pool:
        for folder in pool.map(take_pictures, serials.keys(), serials.values()):
            print(folder)


def take_pictures(device: str, serial: str) -> Path:
    adb(serial, "install", str(ANDROID / APK.format("debug")))
    adb(serial, "install", str(ANDROID / TEST_APK))
    adb(serial, "shell", f"rm -rf {PICTURES_ON_DEVICE} && mkdir {PICTURES_ON_DEVICE}")
    output = adb(
        serial, "shell", "am", "instrument", "-w", "-e", "class", f"{PACKAGE}.ScreenshotsTest",
        "-e", "screenshots", PICTURES_ON_DEVICE, f"{PACKAGE}.test/{PACKAGE}.TalqeenTestRunner",
    )  # fmt: skip
    folder = ANDROID / "build/screenshots" / device
    shutil.rmtree(folder, ignore_errors=True)
    folder.parent.mkdir(parents=True, exist_ok=True)
    adb(serial, "pull", PICTURES_ON_DEVICE, str(folder))
    adb(serial, "shell", "rm", "-rf", PICTURES_ON_DEVICE)
    uninstall(serial)
    if not re.search(r"^OK \(", output, re.MULTILINE):
        sys.exit(f"{device}: {output}")
    return folder


def read_results(folder: Path) -> dict[str, tuple[int, list[str]]]:
    """Return how many tests passed and which failed, by the serial number of the device."""
    outcomes = {}
    for file in folder.rglob("TEST-*.xml"):
        root = ET.parse(file).getroot()
        serial = root.find(".//property[@name='device']").get("value")
        passed, failed = outcomes.get(serial, (0, []))
        for case in root.iter("testcase"):
            name = f"{case.get('classname').rsplit('.', 1)[-1]}.{case.get('name')}"
            if case.find("failure") is not None or case.find("error") is not None:
                failed = [*failed, name]
            elif case.find("skipped") is None:
                passed += 1
        outcomes[serial] = (passed, failed)
    return outcomes


# The devices


def emulators() -> dict[str, str | None]:
    """Return the serial number of every emulator on this computer, or None if it is off."""
    # If the next command started adb's server itself, reading its output would never end on Windows
    subprocess.run([tool("platform-tools/adb"), "start-server"], capture_output=True)
    found = {}
    for line in android("emulator", "list", "--long").splitlines()[1:]:
        name, _, _, status, *serial = re.split(r"\s{2,}", line.strip())
        found[name] = serial[0] if status == "Online" else None
    return found


def created_emulators() -> list[str]:
    existing = emulators()
    created = [device for device, (name, _, _) in DEVICES.items() if name in existing]
    missing = [device for device in DEVICES if device not in created]
    if missing:
        print(f"Without {', '.join(missing)}: create them with \"dev.py setup\"", flush=True)
    return created or sys.exit(1)


def connected_phone() -> str:
    listed = subprocess.run([tool("platform-tools/adb"), "devices"], capture_output=True, encoding="utf-8").stdout
    phones = [line.split("\t")[0] for line in listed.splitlines() if line.endswith("\tdevice")]
    phones = [serial for serial in phones if not serial.startswith("emulator-")]
    return phones[0] if phones else sys.exit("No phone is connected.")


def start(device: str, window: bool = False) -> str:
    """Start an emulator if it is off, wait until it is ready, and return its serial number."""
    name = DEVICES[device][0]
    existing = emulators()
    if name not in existing:
        sys.exit(f'{device} is missing. Create it with "dev.py setup {device}".')
    if existing[name]:
        return existing[name]
    # The emulator keeps the output of this command open, so waiting for the end of it would never end
    command = [tool("cmdline-tools/latest/bin/android"), "emulator", "start", *([] if window else ["--headless"]), name]
    subprocess.run(command, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    return emulators()[name] or sys.exit(f"{name} didn't start.")


@contextmanager
def started(devices: list[str]):
    """Provide the serial number of each device, clean and awake, and stop what was started for it."""
    were_running = {name for name, serial in emulators().items() if serial}
    try:
        # One after the other, because emulators that start together can get the same port
        serials = {device: connected_phone() if device == PHONE else start(device) for device in devices}
        for serial in serials.values():
            uninstall(serial)
            for key in ("KEYCODE_WAKEUP", "KEYCODE_MENU"):
                adb(serial, "shell", "input", "keyevent", key)
        yield serials
    finally:
        ours = {DEVICES[device][0] for device in devices if device != PHONE} - were_running
        for name, serial in emulators().items():
            if name in ours and serial:
                android("emulator", "stop", serial)


def uninstall(serial: str) -> None:
    for package in (PACKAGE, f"{PACKAGE}.test"):
        adb(serial, "uninstall", package, check=False)  # it fails when there is nothing to remove


# The programs


def sdk() -> Path:
    folder = Path(os.environ.get("ANDROID_HOME", ""))
    return folder if (folder / "platform-tools").is_dir() else sys.exit("Set ANDROID_HOME to the Android SDK.")


def tool(name: str) -> str:
    for extension in ("", ".exe", ".bat"):
        if (file := sdk() / (name + extension)).is_file():
            return str(file)
    sys.exit(f"{sdk() / name} is missing. Install it with the SDK Manager.")


def android(*args: str) -> str:
    """Use Google's Android CLI, see https://developer.android.com/tools/agents/android-cli."""
    command = [tool("cmdline-tools/latest/bin/android"), *args]
    return succeed(command)


def adb(serial: str, *args: str, check: bool = True) -> str:
    return succeed([tool("platform-tools/adb"), "-s", serial, *args], check)


def succeed(command: list[str], check: bool = True) -> str:
    result = subprocess.run(command, capture_output=True, encoding="utf-8", errors="replace")
    if check and result.returncode:
        sys.exit(f"{' '.join(command)}\n{result.stdout}{result.stderr}")
    return result.stdout


def gradle(*args: str, env: dict[str, str] | None = None, check: bool = True) -> None:
    wrapper = ANDROID / ("gradlew.bat" if os.name == "nt" else "gradlew")
    result = subprocess.run([str(wrapper), *args], cwd=ANDROID, env={**os.environ, **(env or {})})
    if check and result.returncode:
        sys.exit(result.returncode)


if __name__ == "__main__":
    main()
