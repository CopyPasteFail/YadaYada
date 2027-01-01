"""Update only the Windows x64 CPU wheel from an upstream GitHub releases response."""

import json
import re
import subprocess
import sys
import tomllib
from pathlib import Path

PROJECT = Path("desktop-worker/pyproject.toml")
BASE = "https://github.com/abetlen/llama-cpp-python/releases/download"


def wheel_url(version):
    return f"{BASE}/v{version}/llama_cpp_python-{version}-py3-none-win_amd64.whl"


def version_key(version):
    return tuple(map(int, version.split(".")))


def latest_cpu_wheel(releases):
    candidates = {}
    for release in releases:
        tag = release["tag_name"]
        if release["draft"] or release["prerelease"] or not re.fullmatch(r"v\d+\.\d+\.\d+", tag):
            continue
        version = tag[1:]
        for asset in release["assets"]:
            if asset["browser_download_url"] == wheel_url(version):
                candidates[version] = asset["digest"]
    if not candidates:
        sys.exit("No stable Windows x64 CPU wheel found in the release list")
    version = max(candidates, key=version_key)
    return version, candidates[version]


def main():
    source = PROJECT.read_text()
    current_url = tomllib.loads(source)["tool"]["uv"]["sources"]["llama-cpp-python"]["url"]
    current = current_url.split("/")[-2].removeprefix("v")
    if current_url != wheel_url(current):
        sys.exit("Unexpected Windows wheel source")
    version, digest = latest_cpu_wheel(json.load(sys.stdin))
    # 0.3.38 crashes at llama_backend_init on windows-2025 (0xc000001d).
    if version_key(version) <= version_key(current) or version == "0.3.38":
        print(f"No eligible upgrade. Pinned {current}, latest CPU wheel {version}.", file=sys.stderr)
        return
    if not re.fullmatch(r"sha256:[0-9a-f]{64}", digest or ""):
        sys.exit("Missing upstream SHA-256")
    url = wheel_url(version)
    PROJECT.write_text(source.replace(current_url, url))
    subprocess.run(["uv", "lock"], cwd=PROJECT.parent, check=True, stdout=sys.stderr)
    packages = tomllib.loads(PROJECT.with_name("uv.lock").read_text())["package"]
    if not any(
        p["name"] == "llama-cpp-python"
        and p["version"] == version
        and any(w["url"] == url and w["hash"] == digest for w in p.get("wheels", []))
        for p in packages
    ):
        sys.exit("The locked Windows wheel does not match the upstream release digest")
    print(version)


if __name__ == "__main__":
    main()
