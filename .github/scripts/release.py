"""Prepare the pinned CI build and verify its release files."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tomllib
import urllib.request
import zipfile


ROOT = Path(__file__).resolve().parents[2]
BUILD_DIR = ROOT / "build"
DIST_DIR = BUILD_DIR / "release"
SLUG = "kaleidoscope-tavern-food-safety"
MOD_ID = "tavern_juice_provenance"


def digest(path, algorithm):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, algorithm).hexdigest()


def build():
    dependencies = json.loads((ROOT / ".github/build-dependencies.json").read_text(encoding="utf-8"))
    deps_dir = BUILD_DIR / "ci-dependencies"
    deps_dir.mkdir(parents=True, exist_ok=True)
    env = os.environ.copy()
    for name, entry in dependencies.items():
        path = deps_dir / f"{name}.jar"
        expected = entry["sha512"]
        if not path.is_file() or digest(path, "sha512") != expected:
            print(f"Downloading {name}", flush=True)
            request = urllib.request.Request(entry["url"], headers={"User-Agent": f"{SLUG}-ci"})
            with urllib.request.urlopen(request, timeout=45) as source, path.open("wb") as target:
                shutil.copyfileobj(source, target)
            if digest(path, "sha512") != expected:
                raise SystemExit(f"SHA-512 mismatch for {name}")
        env[f"ORG_GRADLE_PROJECT_{name}"] = str(path)

    wrapper = ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")
    subprocess.run([str(wrapper), "--console=plain", "build"], cwd=ROOT, env=env, check=True)


def package(jar, tag):
    with zipfile.ZipFile(jar) as archive:
        metadata = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode("utf-8"))
        mod, = metadata["mods"]
        version = mod["version"]
        if mod["modId"] != MOD_ID or not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", version):
            raise SystemExit("Unexpected mod ID or version in the built JAR")
        if jar.name != f"{SLUG}-{version}.jar":
            raise SystemExit(f"JAR filename does not match version {version}")
        if tag and tag != f"v{version}":
            raise SystemExit(f"Tag {tag} does not match the JAR version. Use v{version}.")
        missing = {mod["logoFile"], f"{MOD_ID}.mixins.json"} - set(archive.namelist())
        if missing:
            raise SystemExit(f"Missing resources in the JAR: {', '.join(sorted(missing))}")

    changes = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
    section = re.search(rf"^## {re.escape(version)}[ \t]*\n(.*?)(?=^## |\Z)", changes, re.M | re.S)
    if not section or not section[1].strip():
        raise SystemExit(f"Add a changelog entry for {version}")

    DIST_DIR.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(jar, DIST_DIR / jar.name)
    (DIST_DIR / "SHA256SUMS.txt").write_text(f"{digest(jar, 'sha256')}  {jar.name}\n", encoding="utf-8")
    (DIST_DIR / "release-notes.md").write_text(
        f"Minecraft 1.21.1 · NeoForge 21.1.248 or newer in the 21.1 series · Java 21\n\n"
        f"Requires Kaleidoscope Tavern 1.2.x. Install the JAR on the client and server.\n\n"
        f"{section[1].strip()}\n",
        encoding="utf-8",
    )
    print(f"Prepared {jar.name} and release notes in {DIST_DIR}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("build", help="Build with the pinned public dependency JARs")
    package_args = commands.add_parser("package", help="Prepare release files from a built JAR")
    package_args.add_argument("jar", type=Path)
    package_args.add_argument("--tag")
    args = parser.parse_args()
    if args.command == "build":
        build()
    else:
        package(args.jar, args.tag)
