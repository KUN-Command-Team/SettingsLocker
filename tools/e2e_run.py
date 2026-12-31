"""専用サーバーとクライアントを起動して e2e/java/slke2e/Scenario.java を実行する。

使い方: python tools/e2e_run.py <loader> [<loader> ...]   (Windows)
クライアントは画面に表示するため explorer.exe 経由でバッチから起動する。
"""
import hashlib
import os
import shutil
import socket
import struct
import subprocess
import sys
import time
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PORT = 25599
RCON_PORT = 25598
RCON = "enable-rcon=true\nrcon.port=%d\nrcon.password=slk\n" % RCON_PORT
CONFIG = """\
key.jump: {unlock: false, key: J}
key.togglePerspective: {unlock: false, key: Unknown, cameraType: FIRST_PERSON}
options.fov: {unlock: false, value: 90}
options.chat.visibility: {unlock: false, value: system}
options.gamma: {unlock: false, value: 10}
options.renderClouds: {unlock: false, value: "off"}
soundCategory.music: {unlock: false, value: 0.25}
key.sneak.toggle: {unlock: false, value: true}
key.sprint.toggle: {unlock: false, value: true}
options.mainHand: {unlock: false, value: LEFT}
options.attackIndicator: {unlock: false, value: hotbar}
options.graphics: {unlock: false, value: fast}
options.renderDistance: {unlock: false, value: 6}
key.debugF1: {unlock: false}
key.debugF3: {unlock: false}
key.debugF3+B: {unlock: false, value: true}
key.debugF3+H: {unlock: true, value: false}
key.debugF3+G: {active: false}
key.debugF3+C: {active: false}
key.debugF3+I: {active: false}
options.video: {unlock: false}
chat.editBox: {unlock: false}
options.fullscreen: {unlock: false, value: false}
options.narrator: {unlock: false, value: "off"}
options.invertMouse: {unlock: false, value: true}
broken.entry: 1
"""


def offline_uuid(name):
    digest = bytearray(hashlib.md5(("OfflinePlayer:" + name).encode("utf-8")).digest())
    digest[6] = digest[6] & 0x0F | 0x30
    digest[8] = digest[8] & 0x3F | 0x80
    return str(uuid.UUID(bytes=bytes(digest)))


def java_home():
    for line in (ROOT / "gradle.properties").read_text(encoding="utf-8").splitlines():
        if line.startswith("java_version="):
            version = line.split("=")[1].strip()
            return str(next(Path("C:/Program Files/Java").glob("jdk-" + version + ".*")))
    raise SystemExit("java_version not found")


def prepare(loader):
    base = ROOT / loader / "run"
    server, client = base / "e2e-server", base / "e2e-client"
    for directory in (server / "world", server / "config", client / "screenshots", server / "logs", client / "logs"):
        if directory.exists():
            shutil.rmtree(str(directory))
    (server / "config").mkdir(parents=True)
    client.mkdir(parents=True, exist_ok=True)
    (server / "config" / "settingslocker.yml").write_text(CONFIG, encoding="utf-8")
    # Forge の開発用サーバーは LAN 告知で存在しないクラスを読むので切る
    (server / "defaultconfigs").mkdir(exist_ok=True)
    (server / "defaultconfigs" / "forge-server.toml").write_text("[server]\nadvertiseDedicatedServerToLan = false\n")
    (server / "eula.txt").write_text("eula=true\n")
    (server / "server.properties").write_text(
        "online-mode=false\nenforce-secure-profile=false\nserver-port=%d\nlevel-type=flat\ndifficulty=peaceful\nspawn-monsters=false\nspawn-protection=0\n" % PORT + RCON)
    (server / "ops.json").write_text(
        '[{"uuid": "%s", "name": "E2E-Tester", "level": 4, "bypassesPlayerLimit": false}]' % offline_uuid("E2E-Tester"))
    (client / "options.txt").write_text(
        "onboardAccessibility:false\nskipMultiplayerWarning:true\njoinedFirstServer:true\n"
        "tutorialStep:none\npauseOnLostFocus:false\nsoundCategory_master:0.0\n")
    return server, client


def run(loader):
    server, client = prepare(loader)
    out = ROOT / "build" / "e2e" / loader
    if out.exists():
        shutil.rmtree(str(out))
    out.mkdir(parents=True)
    result = out / "result.txt"

    env = dict(os.environ, JAVA_HOME=java_home())
    gradle = [str(ROOT / "gradlew.bat"), "-Pe2e", "--console=plain"]
    server_log = out / "server.log"
    with server_log.open("wb") as log:
        process = subprocess.Popen(gradle + [":%s:runServer" % loader], cwd=str(ROOT), env=env,
                                   stdout=log, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)
    try:
        wait(lambda: b"Done (" in server_log.read_bytes(), process, 600, "server start")
        bat = out / "client.bat"
        bat.write_text("\r\n".join([
            "@echo off",
            'set "JAVA_HOME=%s"' % java_home(),
            'set "SLK_E2E_OUT=%s"' % result,
            'set "SLK_E2E_SERVER=localhost:%d"' % PORT,
            'set "SLK_E2E_SERVER_CONFIG=%s"' % (server / "config" / "settingslocker.yml"),
            'cd /d "%s"' % ROOT,
            'call gradlew.bat -Pe2e --console=plain :%s:runClient > "%s" 2>&1' % (loader, out / "client.log"),
            'echo exit=%%errorlevel%% > "%s"' % (out / "client.exit"),
        ]), encoding="mbcs")
        subprocess.call(["explorer.exe", str(bat)])
        wait(lambda: (out / "client.exit").exists(), process, 900, "client run", allow_server_exit=True)
        stop_server()
        try:
            process.wait(timeout=120)
        except subprocess.TimeoutExpired:
            print(loader + ": the server did not stop by itself")
    finally:
        if process.poll() is None:
            subprocess.call(["taskkill", "/F", "/T", "/PID", str(process.pid)])
    screenshots = client / "screenshots"
    if screenshots.exists():
        shutil.copytree(str(screenshots), str(out / "screenshots"))
    if not result.exists():
        progress = out / "result.txt.progress"
        print(progress.read_text(encoding="utf-8") if progress.exists() else "no result")
        return False
    text = result.read_text(encoding="utf-8")
    print(text)
    return "DONE failed=0" in text


def stop_server():
    """クライアントは権限を外して終わるので、サーバーは RCON で止める"""
    def send(connection, kind, body):
        data = struct.pack("<ii", 1, kind) + body.encode() + b"\0\0"
        connection.sendall(struct.pack("<i", len(data)) + data)
        connection.recv(4096)

    try:
        with socket.create_connection(("localhost", RCON_PORT), timeout=10) as connection:
            send(connection, 3, "slk")
            send(connection, 2, "stop")
    except OSError as e:
        print("could not stop the server:", e)


def wait(condition, server, seconds, what, allow_server_exit=False):
    end = time.time() + seconds
    while time.time() < end:
        if condition():
            return
        if server.poll() is not None and not allow_server_exit:
            raise SystemExit("server exited during " + what)
        time.sleep(2)
    raise SystemExit("timeout: " + what)


if __name__ == "__main__":
    results = {loader: run(loader) for loader in sys.argv[1:]}
    print(results)
    sys.exit(0 if results and all(results.values()) else 1)
