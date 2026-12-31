"""配布する jar そのものを、本物の専用サーバーと PrismLauncher のクライアントに入れて確認する。

使い方: python tools/prism_e2e.py <loader> [<loader> ...]
インスタンスは SL-E2E-<mc>-<loader> を毎回作り直す。他のインスタンスには触らない。
"""
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import time
import urllib.request
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from e2e_run import CONFIG, PORT, RCON, ROOT, java_home, offline_uuid, stop_server, wait  # noqa: E402

APPDATA = Path(os.environ["APPDATA"])
PRISM = Path(os.environ["LOCALAPPDATA"]) / "Programs" / "PrismLauncher" / "prismlauncher.exe"
SERVERS = ROOT / "runs" / "servers"
RUNTIMES = {"17": "java-runtime-gamma", "21": "java-runtime-delta", "25": "java-runtime-epsilon"}


def props():
    result = {}
    for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines():
        if "=" in line and not line.startswith("#"):
            key, value = line.split("=", 1)
            result[key.strip()] = value.strip()
    result["build_mc"] = result["minecraft_version"]
    # ビルドした版とは別の版で、同じ jar を確かめるとき
    for env, key in (("SL_MC", "minecraft_version"), ("SL_NEOFORGE", "neoforge_version"), ("SL_FABRIC_API", "fabric_version")):
        if os.environ.get(env):
            result[key] = os.environ[env]
    return result


def download(url, target):
    target.parent.mkdir(parents=True, exist_ok=True)
    request = urllib.request.Request(url, headers={"User-Agent": "mod-e2e"})
    with urllib.request.urlopen(request, timeout=120) as response:
        target.write_bytes(response.read())


def fabric_api(version):
    cache = Path.home() / ".gradle/caches/modules-2/files-2.1/net.fabricmc.fabric-api/fabric-api" / version
    found = list(cache.glob("*/fabric-api-%s.jar" % version))
    if found:
        return found[0]
    jar = ROOT / "runs" / ("fabric-api-%s.jar" % version)
    if not jar.exists():
        download("https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{0}/fabric-api-{0}.jar".format(version), jar)
    return jar


def install_server(loader, p):
    """公式の配布元からサーバーを用意し、起動する java の引数を返す"""
    mc = p["minecraft_version"]
    home = SERVERS / (loader if mc == p["build_mc"] else "%s-%s" % (loader, mc))
    home.mkdir(parents=True, exist_ok=True)
    java = str(Path(java_home()) / "bin" / "java.exe")
    if loader == "fabric":
        jar = home / "fabric-server.jar"
        if not jar.exists():
            meta = "https://meta.fabricmc.net/v2/versions/installer"
            installer = next(v for v in json.loads(urllib.request.urlopen(meta, timeout=60).read()) if v["stable"])
            download("https://meta.fabricmc.net/v2/versions/loader/%s/%s/%s/server/jar"
                     % (mc, p["fabric_loader_version"], installer["version"]), jar)
        return home, [java, "-jar", "fabric-server.jar", "nogui"]
    if loader == "forge":
        version = "%s-%s" % (mc, p["forge_version"])
        url = "https://maven.minecraftforge.net/net/minecraftforge/forge/{0}/forge-{0}-installer.jar".format(version)
        args_file = "libraries/net/minecraftforge/forge/%s/win_args.txt" % version
    else:
        version = p["neoforge_version"]
        url = "https://maven.neoforged.net/releases/net/neoforged/neoforge/{0}/neoforge-{0}-installer.jar".format(version)
        args_file = "libraries/net/neoforged/neoforge/%s/win_args.txt" % version
    installed = home / "installed"
    if not installed.exists():
        download(url, home / "installer.jar")
        subprocess.check_call([java, "-jar", "installer.jar", "--installServer"], cwd=str(home),
                              stdout=subprocess.DEVNULL)
        installed.write_text("ok")
    if (home / args_file).exists():
        return home, [java, "@" + args_file, "nogui"]
    jar = next(p_ for p_ in home.glob("forge-*.jar") if "installer" not in p_.name)
    return home, [java, "-jar", jar.name, "nogui"]


def prepare_server(home, mods):
    for name in ("world", "config", "mods", "logs", "crash-reports"):
        if (home / name).exists():
            shutil.rmtree(str(home / name))
    (home / "config").mkdir()
    (home / "mods").mkdir()
    for jar in mods:
        shutil.copy(str(jar), str(home / "mods"))
    (home / "config" / "settingslocker.yml").write_text(CONFIG, encoding="utf-8")
    (home / "eula.txt").write_text("eula=true\n")
    (home / "server.properties").write_text(
        "online-mode=false\nenforce-secure-profile=false\nserver-port=%d\nlevel-type=flat\ndifficulty=peaceful\nspawn-monsters=false\nspawn-protection=0\n" % PORT + RCON)
    (home / "ops.json").write_text(
        '[{"uuid": "%s", "name": "Test-1", "level": 4, "bypassesPlayerLimit": false}]' % offline_uuid("Test-1"))


def create_instance(loader, p, mods, jvm_args, record, suffix=""):
    mc = p["minecraft_version"]
    # 起動中のランチャーは読み込み済みの設定を上書き保存するので、画面に出さない実行は別名にする
    name = "SL-E2E-%s-%s%s%s" % (mc, loader, suffix, "" if os.environ.get("SL_VISIBLE") else "-bg")
    instance = APPDATA / "PrismLauncher" / "instances" / name
    if instance.exists():
        shutil.rmtree(str(instance))
    game = instance / "minecraft"
    (game / "mods").mkdir(parents=True)
    components = [{"uid": "net.minecraft", "version": mc, "important": True}]
    if loader == "fabric":
        if mc.startswith("1."):
            components.append({"uid": "net.fabricmc.intermediary", "version": mc, "dependencyOnly": True})
        components.append({"uid": "net.fabricmc.fabric-loader", "version": p["fabric_loader_version"]})
    elif loader == "forge":
        components += [{"uid": "net.minecraftforge", "version": p["forge_version"]}]
    else:
        components += [{"uid": "net.neoforged", "version": p["neoforge_version"]}]
    (instance / "mmc-pack.json").write_text(json.dumps({"components": components, "formatVersion": 1}))
    java = APPDATA / "PrismLauncher" / "java" / RUNTIMES[p["java_version"]] / "bin" / "javaw.exe"
    (instance / "instance.cfg").write_text(
        "[General]\nConfigVersion=1.3\nInstanceType=OneSix\nname=%s\nOverrideMemory=true\nMaxMemAlloc=2048\n"
        "MinMemAlloc=512\nOverrideJavaLocation=true\nJavaPath=%s\nOverrideJavaArgs=true\nJvmArgs=%s\n"
        "OverrideCommands=true\nWrapperCommand=%s\n"
        % (name, java.as_posix(), jvm_args, wrapper(record)), encoding="utf-8")
    (game / "options.txt").write_text(
        "onboardAccessibility:false\nskipMultiplayerWarning:true\njoinedFirstServer:true\n"
        "tutorialStep:none\npauseOnLostFocus:false\nsoundCategory_master:0.0\n")
    for jar in mods:
        shutil.copy(str(jar), str(game / "mods"))
    return name, game


def wrapper(record):
    """ゲームを画面に出ないデスクトップで起動するコマンド。画面で見たいときは SL_VISIBLE=1"""
    if os.environ.get("SL_VISIBLE"):
        return ""
    parts = [Path(sys.executable), Path(__file__).resolve().parent / "hidden_desktop.py", record]
    assert not any(" " in str(x) for x in parts), "WrapperCommand のパスに空白がある: %s" % parts
    return " ".join(x.as_posix() for x in parts)


def game_processes(name):
    """このインスタンスのゲーム本体の PID"""
    out = subprocess.check_output(["powershell", "-NoProfile", "-Command",
                                   "Get-CimInstance Win32_Process -Filter \"Name='javaw.exe'\" | Where-Object "
                                   "{ $_.CommandLine -match 'instances[/\\\\]%s[/\\\\]' } | "
                                   "ForEach-Object ProcessId" % name.replace(".", "[.]")])
    return out.decode("ascii", "ignore").split()


def require_hidden(name, record):
    """ランチャーが WrapperCommand を使わなかったら、画面に出たゲームをすぐ止める"""
    if os.environ.get("SL_VISIBLE"):
        return
    end = time.time() + 180
    while time.time() < end:
        if record.exists():
            return
        pids = game_processes(name)
        if pids and not record.exists():
            for pid in pids:
                subprocess.call(["taskkill", "/F", "/T", "/PID", pid])
            sys.exit("%s started without the hidden desktop wrapper, stopped it" % name)
        time.sleep(1)
    sys.exit("%s did not start" % name)


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def stop_game(name):
    """失敗してゲームが残った場合に、このインスタンスのゲームだけを終了する"""
    script = ("Start-Sleep 20; Get-CimInstance Win32_Process -Filter \"Name='javaw.exe'\" | "
              "Where-Object { $_.CommandLine -match 'instances[/\\\\]%s[/\\\\]' } | "
              "ForEach-Object { Stop-Process -Id $_.ProcessId -Force; 'stopped leftover game ' + $_.ProcessId }"
              % name.replace(".", "\\."))
    subprocess.call(["powershell", "-NoProfile", "-Command", script])


def session(loader, p, server_mods, client_mods, out, mode):
    """サーバーを立て、クライアントを 1 回動かす。mode は空か without-mod"""
    out.mkdir(parents=True)
    result = out / "result.txt"
    home, command = install_server(loader, p)
    prepare_server(home, server_mods)
    jvm = " ".join("-Dslk.e2e.%s=%s" % (k, v.as_posix() if isinstance(v, Path) else v) for k, v in (
        ("out", result), ("server", "localhost:%d" % PORT), ("serverConfig", home / "config" / "settingslocker.yml"),
        ("mode", mode or "normal")))
    record = out / "hidden.txt"
    name, game = create_instance(loader, p, client_mods, jvm, record, "-nomod" if mode else "")

    server_log = out / "server.log"
    with server_log.open("wb") as log:
        server = subprocess.Popen(command, cwd=str(home), stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
    try:
        wait(lambda: b"Done (" in server_log.read_bytes(), server, 600, "server start")
        time.sleep(10)  # 起動中のランチャーが、作り直した instance.cfg を読み直すのを待つ
        bat = out / "client.bat"
        bat.write_text('@echo off\r\nstart "" "%s" --launch "%s" -a Test-1\r\n' % (PRISM, name), encoding="mbcs")
        subprocess.call(["explorer.exe", str(bat)])
        try:
            require_hidden(name, record)
            # クラッシュしたら結果は出ないので、時間切れを待たない
            crashed = lambda: any((game / "crash-reports").glob("*.txt"))
            wait(lambda: result.exists() or crashed(), server, 900, "client run")
            if crashed():
                print(loader, "client crashed: see", game / "crash-reports")
            stop_server()
            server.wait(timeout=120)
        except (SystemExit, subprocess.TimeoutExpired) as e:
            print(loader, e)
    finally:
        if server.poll() is None:
            subprocess.call(["taskkill", "/F", "/T", "/PID", str(server.pid)])
        stop_game(name)
    client_log = game / "logs" / "latest.log"
    if client_log.exists():
        shutil.copy(str(client_log), str(out / "client.log"))
    if (game / "screenshots").exists():
        shutil.copytree(str(game / "screenshots"), str(out / "screenshots"))
    errors = []
    for log in (server_log, out / "client.log"):
        if log.exists():
            errors += [log.name + ": " + line.strip() for line in log.read_text(encoding="utf-8", errors="replace").splitlines()
                       if ("Mixin" in line and "ERROR" in line) or "NoClassDefFoundError" in line or "InvalidInjectionException" in line]
    # Windows で Linux / Mac 用の通信部品を試したときのバニラ側の記録
    errors = [e for e in errors if "io.netty.channel.epoll.Native" not in e and "io.netty.channel.kqueue.Native" not in e]
    crashes = list((game / "crash-reports").glob("*.txt")) + list((home / "crash-reports").glob("*.txt"))
    errors += ["crash report: %s" % c for c in crashes]
    if mode:
        # 参加できなかった理由が、この MOD がないことであること
        logs = server_log.read_text(encoding="utf-8", errors="replace")
        if (out / "client.log").exists():
            logs += (out / "client.log").read_text(encoding="utf-8", errors="replace")
        if not re.search("requires the SettingsLocker mod|settingslocker:(main|sync_)|mismatched mod channel list", logs):
            errors.append("without mod: rejected for another reason")
    text = result.read_text(encoding="utf-8") if result.exists() else "no result"
    print(text)
    print("\n".join(errors[:10]))
    return "DONE failed=0" in text and not errors


def run(loader):
    p = props()
    mc = p["minecraft_version"]
    dist = ROOT / "jars" / ("settingslocker-%s-%s-%s.jar" % (loader, p["build_mc"], p["version"]))
    subprocess.check_call([str(ROOT / "gradlew.bat"), "--console=plain", "-q", "build"], cwd=str(ROOT),
                          env=dict(os.environ, JAVA_HOME=java_home()), stdout=subprocess.DEVNULL)
    tested = sha256(dist)
    subprocess.check_call([str(ROOT / "gradlew.bat"), "-Pe2e", "--console=plain", "-q", ":%s:e2eDist" % loader],
                          cwd=str(ROOT), env=dict(os.environ, JAVA_HOME=java_home()), stdout=subprocess.DEVNULL)
    harness = next((ROOT / "build" / "e2e" / "jar").glob("slk-e2e-%s*.jar" % loader)) \
        if (ROOT / "build" / "e2e" / "jar").exists() else next((ROOT / loader / "build" / "libs").glob("*-e2e*.jar"))
    extra = [fabric_api(p["fabric_version"])] if loader == "fabric" else []
    out = ROOT / "build" / "e2e" / ("prism-" + (loader if mc == p["build_mc"] else "%s-%s" % (loader, mc)))
    if out.exists():
        shutil.rmtree(str(out))
    server_mods = [dist] + extra
    ok = session(loader, p, server_mods, [dist, harness] + extra, out, "")
    ok = session(loader, p, server_mods, [harness] + extra, out / "without-mod", "without-mod") and ok
    print("tested", dist.name, "sha256", tested)
    return ok and sha256(dist) == tested


if __name__ == "__main__":
    results = {loader: run(loader) for loader in sys.argv[1:]}
    print(results)
    sys.exit(0 if results and all(results.values()) else 1)
