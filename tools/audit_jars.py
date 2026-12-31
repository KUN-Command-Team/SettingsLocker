"""jars/ の配布物を検査する。使い方: python tools/audit_jars.py"""
import hashlib
import io
import sys
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PACKAGE = "com/github/tacowasa059/settingslocker/"
SHADED = PACKAGE + "shaded/snakeyaml/"


def prop(name):
    for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines():
        if line.startswith(name + "="):
            return line.split("=", 1)[1].strip()
    raise SystemExit(name + " not found")


def official_snakeyaml(version):
    """Gradle が取得した jar を Maven Central の公開ハッシュと照合して返す"""
    url = "https://repo1.maven.org/maven2/org/yaml/snakeyaml/{0}/snakeyaml-{0}.jar.sha1".format(version)
    expected = urllib.request.urlopen(url, timeout=30).read().decode().split()[0]
    cache = Path.home() / ".gradle/caches/modules-2/files-2.1/org.yaml/snakeyaml" / version
    for jar in cache.glob("*/snakeyaml-%s.jar" % version):
        if hashlib.sha1(jar.read_bytes()).hexdigest() == expected:
            return zipfile.ZipFile(str(jar))
    raise SystemExit("snakeyaml %s does not match Maven Central (%s)" % (version, expected))


def audit(path, library_classes):
    problems = []
    # Forge は 1.20.6 より前だけ、難読化された名前に変換して配布する
    srg = tuple(int(n) for n in prop("minecraft_version").split(".")) < (1, 20, 6)
    with zipfile.ZipFile(str(path)) as jar:
        names = set(jar.namelist())
        outside = [n for n in names if n.endswith((".class", ".jar")) and not n.startswith(PACKAGE)]
        if outside:
            problems.append("classes or jars outside the mod package: %s" % outside[:3])
        shaded = {n[len(SHADED):] for n in names if n.startswith(SHADED) and n.endswith(".class")}
        if shaded != library_classes:
            problems.append("bundled classes differ from snakeyaml: missing %d, extra %d"
                            % (len(library_classes - shaded), len(shaded - library_classes)))
        unrelocated = [n for n in names if n.endswith(".class")
                       and (b"org/yaml/snakeyaml" in jar.read(n) or b"Lorg.yaml.snakeyaml" in jar.read(n))]
        if unrelocated:
            problems.append("references to the original package: %s" % unrelocated[:3])
        for required in ("settingslocker.mixins.json", "data/settingslocker/settingslocker.yml",
                         "META-INF/services/com.github.tacowasa059.settingslocker.platform.IPlatformHelper") \
                + (("settingslocker.refmap.json",) if srg or b'"refmap"' in jar.read("settingslocker.mixins.json") and "-fabric-" in path.name else ()):
            if required not in names:
                problems.append("missing " + required)
        meta = "fabric.mod.json" if "-fabric-" in path.name \
            else "META-INF/neoforge.mods.toml" if "-neoforge-" in path.name else "META-INF/mods.toml"
        if meta not in names or prop("version").encode() not in jar.read(meta):
            problems.append("metadata is missing or has another version")
        if "-forge-" in path.name and b"MixinConfigs: settingslocker.mixins.json" not in jar.read("META-INF/MANIFEST.MF"):
            problems.append("manifest has no MixinConfigs")
        if "-forge-" in path.name and srg:
            if b"m_" not in jar.read("settingslocker.refmap.json"):
                problems.append("refmap is not obfuscated names")
            if b"m_91087_" not in jar.read(PACKAGE + "client/KeyLocks.class"):
                problems.append("classes are not reobfuscated")
        if any(n.startswith(("slke2e/", "org/junit")) for n in names):
            problems.append("test code is included")
    return problems


def main():
    version = prop("snakeyaml_version")
    with official_snakeyaml(version) as library:
        classes = {n[len("org/yaml/snakeyaml/"):] for n in library.namelist()
                   if n.startswith("org/yaml/snakeyaml/") and n.endswith(".class")}
    print("snakeyaml %s matches Maven Central, %d classes" % (version, len(classes)))
    failed = False
    jars = sorted((ROOT / "jars").glob("*.jar"))
    for path in jars:
        problems = audit(path, classes)
        failed = failed or bool(problems)
        print(path.name, "OK" if not problems else problems)
        print("  sha256", hashlib.sha256(path.read_bytes()).hexdigest())
    sys.exit(1 if failed or not jars else 0)


if __name__ == "__main__":
    main()
