"""Build the WristTube APK without Gradle (aapt2 + javac + d8 + apksigner)."""
import os
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

BASE = Path(__file__).resolve().parent
ROOT = BASE.parent
APP = ROOT / "wristtube-app"
SDK = BASE / "android-sdk"
JDK = BASE / "jdk17"
BUILD_TOOLS = SDK / "build-tools" / "34.0.0"
ANDROID_JAR = SDK / "platforms" / "android-34" / "android.jar"
OUT = BASE / "out"
OUT.mkdir(exist_ok=True)
GEN = BASE / "gen"
CLASSES = BASE / "classes"
RES_ZIP = BASE / "out" / "res.zip"
APP_JAR = BASE / "out" / "app.jar"
DEX = BASE / "out" / "dex"
UNSIGNED = OUT / "wristtube-unsigned.apk"
ALIGNED = OUT / "wristtube-aligned.apk"
_manifest = (APP / "AndroidManifest.xml").read_text(encoding="utf-8")
_version = re.search(r'android:versionName="([^"]+)"', _manifest)
VERSION_NAME = _version.group(1) if _version else "dev"
SIGNED = OUT / f"WristTube-v{VERSION_NAME}-debug.apk"
KEYSTORE = OUT / "debug.keystore"


def run(cmd, cwd=None, env=None, capture=True, timeout=600):
    print(">>", " ".join(str(c) for c in cmd[:6]), "..." if len(cmd) > 6 else "", flush=True)
    p = subprocess.run(cmd, cwd=cwd, env=env, stdout=subprocess.PIPE if capture else None,
                       stderr=subprocess.STDOUT, timeout=timeout)
    if capture:
        out = p.stdout.decode("utf-8", "replace") if isinstance(p.stdout, (bytes, bytearray)) else str(p.stdout)
        if out.strip():
            print(out[-3000:], flush=True)
    if p.returncode != 0:
        raise SystemExit(f"command failed ({p.returncode}): {cmd[0]}")
    return p


env = os.environ.copy()
env["JAVA_HOME"] = str(JDK)
env["PATH"] = str(JDK / "bin") + os.pathsep + env.get("PATH", "")

# tool paths
AAPT2 = str(BUILD_TOOLS / "aapt2.exe")
ZIPALIGN = str(BUILD_TOOLS / "zipalign.exe")
D8_JAR = str(BUILD_TOOLS / "lib" / "d8.jar")
APKSIGNER_JAR = str(BUILD_TOOLS / "lib" / "apksigner.jar")
JAVA = str(JDK / "bin" / "java.exe")
JAVAC = str(JDK / "bin" / "javac.exe")
JAR = str(JDK / "bin" / "jar.exe")
KEYTOOL = str(JDK / "bin" / "keytool.exe")

if not Path(D8_JAR).exists():
    # fall back to d8.bat
    D8_JAR = None
if not Path(APKSIGNER_JAR).exists():
    APKSIGNER_JAR = None
print("tools:", AAPT2, D8_JAR, APKSIGNER_JAR, flush=True)

for d in [GEN, CLASSES, DEX]:
    if d.exists():
        shutil.rmtree(d)
    d.mkdir(parents=True, exist_ok=True)
GEN.mkdir(exist_ok=True)

# 1. compile resources
if RES_ZIP.exists():
    RES_ZIP.unlink()
run([AAPT2, "compile", "--dir", str(APP / "res"), "-o", str(RES_ZIP)], env=env)

# 2. link resources + generate R.java
run([
    AAPT2, "link", "-o", str(UNSIGNED), "-I", str(ANDROID_JAR),
    "--manifest", str(APP / "AndroidManifest.xml"),
    "-R", str(RES_ZIP), "-A", str(APP / "assets"),
    "--java", str(GEN), "--auto-add-overlay",
], env=env)

# 3. javac
sources = []
for base in [APP / "src", GEN]:
    for p in base.rglob("*.java"):
        sources.append(str(p))
sources_file = OUT / "sources.txt"
sources_file.write_text("\n".join('"' + s.replace('\\', '/') + '"' for s in sources), encoding="utf-8")
run([
    JAVAC, "-source", "8", "-target", "8", "-encoding", "UTF-8", "-Xlint:-options",
    "-bootclasspath", str(ANDROID_JAR), "-classpath", str(ANDROID_JAR),
    "-d", str(CLASSES), "@" + str(sources_file),
], env=env)

# 4. jar + d8
if APP_JAR.exists():
    APP_JAR.unlink()
run([JAR, "cf", str(APP_JAR), "-C", str(CLASSES), "."], env=env)
if D8_JAR:
    run([JAVA, "-cp", D8_JAR, "com.android.tools.r8.D8", "--lib", str(ANDROID_JAR),
         "--min-api", "27", "--output", str(DEX), str(APP_JAR)], env=env)
else:
    run(["cmd", "/c", "d8.bat", "--lib", str(ANDROID_JAR), "--min-api", "27", "--output", str(DEX), str(APP_JAR)],
        cwd=str(BUILD_TOOLS), env=env)
dexfile = DEX / "classes.dex"
if not dexfile.exists():
    raise SystemExit("classes.dex not produced")

# 5. add classes.dex to APK
with zipfile.ZipFile(UNSIGNED, "a", zipfile.ZIP_DEFLATED) as zf:
    zf.write(dexfile, "classes.dex")

# 6. zipalign
if ALIGNED.exists():
    ALIGNED.unlink()
run([ZIPALIGN, "-f", "4", str(UNSIGNED), str(ALIGNED)], env=env)

# 7. keystore
if not KEYSTORE.exists():
    run([KEYTOOL, "-genkeypair", "-keystore", str(KEYSTORE), "-alias", "androiddebugkey",
         "-storepass", "android", "-keypass", "android", "-keyalg", "RSA", "-keysize", "2048",
         "-validity", "10000", "-dname", "CN=WristTube Debug,O=WristTube,C=US"], env=env)
if SIGNED.exists():
    SIGNED.unlink()
if APKSIGNER_JAR:
    run([JAVA, "-jar", APKSIGNER_JAR, "sign", "--ks", str(KEYSTORE), "--ks-pass", "pass:android",
         "--key-pass", "pass:android", "--ks-key-alias", "androiddebugkey", "--out", str(SIGNED), str(ALIGNED)], env=env)
else:
    run(["cmd", "/c", "apksigner.bat", "sign", "--ks", str(KEYSTORE), "--ks-pass", "pass:android",
         "--key-pass", "pass:android", "--ks-key-alias", "androiddebugkey", "--out", str(SIGNED), str(ALIGNED)],
        cwd=str(BUILD_TOOLS), env=env)
print("BUILT", SIGNED, SIGNED.stat().st_size, "bytes", flush=True)
