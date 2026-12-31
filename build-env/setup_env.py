import os
import shutil
import ssl
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path

BASE = Path(__file__).resolve().parent
BASE.mkdir(exist_ok=True)
ctx = ssl.create_default_context()
UA = {"User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64)"}


def download(url, dest, timeout=300):
    if dest.exists() and dest.stat().st_size > 1_000_000:
        print("already downloaded", dest.name, dest.stat().st_size, flush=True)
        return
    print("downloading", url, "->", dest.name, flush=True)
    tmp = dest.with_suffix(dest.suffix + ".part")
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, context=ctx, timeout=timeout) as r, open(tmp, "wb") as f:
        total = int(r.headers.get("Content-Length") or 0)
        done = 0
        last = -1
        while True:
            chunk = r.read(1024 * 1024)
            if not chunk:
                break
            f.write(chunk)
            done += len(chunk)
            pct = int(done * 100 / total) if total else 0
            if pct >= last + 10:
                print(f"  {pct}% ({done // (1024 * 1024)} MB)", flush=True)
                last = pct
    tmp.replace(dest)
    print("downloaded", dest.name, dest.stat().st_size, flush=True)


# 1. JDK 17 (Temurin) from Adoptium
jdk_zip = BASE / "jdk17.zip"
jdk_dir = BASE / "jdk17"
if not (jdk_dir / "bin" / "javac.exe").exists():
    download("https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse", jdk_zip)
    print("extracting JDK...", flush=True)
    with zipfile.ZipFile(jdk_zip) as zf:
        zf.extractall(jdk_dir)
    inner = [p for p in jdk_dir.iterdir() if p.is_dir()]
    if inner and (inner[0] / "bin" / "javac.exe").exists():
        # flatten
        for p in list(inner[0].iterdir()):
            shutil.move(str(p), str(jdk_dir / p.name))
        inner[0].rmdir()
    print("JDK ready", flush=True)
jdk_home = jdk_dir
JAVA = str(jdk_home / "bin" / "java.exe")
print("JAVA", JAVA, flush=True)

# 2. Android command line tools
sdk = BASE / "android-sdk"
cmdline_zip = BASE / "cmdline-tools.zip"
tools_dir = sdk / "cmdline-tools" / "latest"
if not (tools_dir / "bin" / "sdkmanager.bat").exists():
    download("https://dl.google.com/android/repository/commandlinetools-win-11076708_latest.zip", cmdline_zip)
    tmp = BASE / "cmdline-extract"
    if tmp.exists():
        shutil.rmtree(tmp)
    with zipfile.ZipFile(cmdline_zip) as zf:
        zf.extractall(tmp)
    src = tmp / "cmdline-tools"
    tools_dir.parent.mkdir(parents=True, exist_ok=True)
    if tools_dir.exists():
        shutil.rmtree(tools_dir)
    shutil.move(str(src), str(tools_dir))
    print("cmdline-tools ready", flush=True)

env = os.environ.copy()
env["JAVA_HOME"] = str(jdk_home)
env["ANDROID_HOME"] = str(sdk)
env["ANDROID_SDK_ROOT"] = str(sdk)
env["ANDROID_USER_HOME"] = str(BASE / ".android")
env["PATH"] = str(jdk_home / "bin") + os.pathsep + env.get("PATH", "")
sdkmanager = str(tools_dir / "bin" / "sdkmanager.bat")

# 3. accept licenses then install platform + build tools
print("accepting licenses...", flush=True)
p = subprocess.run(["cmd", "/c", sdkmanager, "--sdk_root=" + str(sdk), "--licenses"],
                   input=("y\n" * 40), text=True, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
print(p.stdout[-2000:], flush=True)
print("installing packages...", flush=True)
p = subprocess.run(["cmd", "/c", sdkmanager, "--sdk_root=" + str(sdk),
                    "platforms;android-34", "build-tools;34.0.0"],
                   input=("y\n" * 20), text=True, env=env, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
print(p.stdout[-3000:], flush=True)
print("sdkmanager exit", p.returncode, flush=True)

for name in ["platforms/android-34/android.jar", "build-tools/34.0.0/aapt2.exe", "build-tools/34.0.0/d8.bat",
             "build-tools/34.0.0/apksigner.bat", "build-tools/34.0.0/zipalign.exe"]:
    pth = sdk / name
    print(name, "OK" if pth.exists() else "MISSING", pth.stat().st_size if pth.exists() else "", flush=True)
print("DONE", flush=True)
