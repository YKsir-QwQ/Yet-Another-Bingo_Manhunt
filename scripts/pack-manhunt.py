"""Build a private Manhunt edition of the pinned Ultimate pack. Python 3.11+."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import tomllib
from urllib.request import Request, urlopen
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "build/pack-work"
BASE = json.loads((ROOT / "docs/pack-baseline.json").read_text(encoding="utf-8"))
MC = BASE["dependencies"]["minecraft"]
VERSION = dict(line.split("=", 1) for line in (ROOT / "gradle.properties").read_text().splitlines()
               if "=" in line)["mod_version"]
JAR = f"yet-another-bingo-manhunt-{VERSION}+mc{MC}.jar"
NAME = f"{BASE['pack']} + Manhunt"
PACK_VERSION = f"{BASE['packVersion']}-manhunt.{VERSION}"
INDEX = "modrinth.index.json"


def verify_jar(data):
    with ZipFile(io.BytesIO(data)) as jar:
        meta = json.loads(jar.read("fabric.mod.json"))
        deps = meta["depends"]
        versions = deps["minecraft"]
        if (meta["id"] != "bingo_manhunt" or meta["version"] != f"{VERSION}+mc{MC}"
                or MC not in (versions if isinstance(versions, list) else [versions])
                or deps["yet-another-minecraft-bingo"] != "3.0.1"
                or deps["fabricloader"] != ">=0.20.1"
                or deps["fabric-api"] not in (">=0.169.4+26.4", ">=0.170.1+26.4.1")):
            raise ValueError(f"Expected the Ultimate-compatible {JAR}")
        for entry in ("ManhuntMod", "client/ManhuntClient"):
            jar.getinfo(f"dev/yksir/bingomanhunt/{entry}.class")
        if jar.testzip() is not None:
            raise ValueError("Damaged Manhunt JAR")


def build_mrpack(path, addon):
    if path:
        raw = path.read_bytes()
    else:
        request = Request(BASE["packUrl"], headers={"User-Agent": f"BingoManhunt/{VERSION} (YKsir-QwQ)"})
        with urlopen(request, timeout=60) as response:
            raw = response.read()
    if hashlib.sha512(raw).hexdigest() != BASE["packSha512"]:
        raise ValueError("Ultimate SHA-512 mismatch. Check docs/pack-baseline.json")
    with ZipFile(io.BytesIO(raw)) as source:
        index = json.loads(source.read(INDEX))
        if (index["dependencies"] != BASE["dependencies"] or index["versionId"] != BASE["packVersion"]
                or not all(item in index["files"] for item in BASE["requiredMods"])):
            raise ValueError("Ultimate manifest does not match the pinned dependencies")
        index.update(name=NAME, versionId=PACK_VERSION)
        index["files"] = [f for f in index["files"] if not f["path"].startswith("mods/spectators-generate-loot-")]
        entries = {f: source.read(f) for f in source.namelist() if not f.endswith("/")}
    entries[INDEX] = json.dumps(index, indent=2).encode()
    entries[f"overrides/mods/{JAR}"] = addon
    output = OUT / f"ultimate-{PACK_VERSION}+mc{MC}.mrpack"
    with ZipFile(output, "w") as archive:
        for name, data in sorted(entries.items()):
            archive.writestr(ZipInfo(name), data, compress_type=ZIP_DEFLATED)
    with ZipFile(output) as archive:
        if any(archive.read(name) != data for name, data in entries.items()):
            raise ValueError("Generated pack failed verification")
    print(output)


def build_packwiz(source, addon):
    # Use only files from the verified index, never modify the GitLab checkout.
    manifest = (source / "pack.toml").read_bytes()
    index = (source / "index.toml").read_bytes()
    if (hashlib.sha256(manifest).hexdigest() != BASE["packwizManifestSha256"]
            or hashlib.sha256(index).hexdigest() != tomllib.loads(manifest.decode())["index"]["hash"]):
        raise ValueError(f"Expected fabric/ from GitLab commit {BASE['upstreamSourceCommit']}")
    files = {f"mods/{JAR}": addon}
    metafiles = set()
    for item in tomllib.loads(index.decode())["files"]:
        name = item["file"]
        if name == "mods/spectators-generate-loot.pw.toml":
            continue
        data = (source / name).read_bytes()
        if hashlib.sha256(data).hexdigest() != item["hash"]:
            raise ValueError(f"Packwiz file hash mismatch for {name}")
        files[name] = data
        if item.get("metafile"):
            metafiles.add(name)
    lines = ['hash-format = "sha256"']
    for name, data in sorted(files.items()):
        lines.extend(["", "[[files]]", f'file = "{name}"', f'hash = "{hashlib.sha256(data).hexdigest()}"'])
        if name in metafiles:
            lines.append("metafile = true")
    files["index.toml"] = ("\n".join(lines) + "\n").encode()
    digest = hashlib.sha256(files["index.toml"]).hexdigest()
    files["pack.toml"] = (manifest.decode().replace(f'name = "{BASE["pack"]}"', f'name = "{NAME}"')
                          .replace(f'version = "{BASE["packVersion"]}"', f'version = "{PACK_VERSION}"')
                          .replace(hashlib.sha256(index).hexdigest(), digest).encode())
    target = OUT / f"packwiz-{PACK_VERSION}" / "fabric"
    for name, data in files.items():
        destination = target / name
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_bytes(data)
    print(target)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, default=ROOT / "build/libs" / JAR)
    parser.add_argument("--base", type=Path, help="Local official Ultimate .mrpack, skips download")
    parser.add_argument("--packwiz", type=Path, help="Also build a copy of this upstream fabric/ directory")
    args = parser.parse_args()
    jar_bytes = args.jar.read_bytes()
    verify_jar(jar_bytes)
    OUT.mkdir(parents=True, exist_ok=True)
    build_mrpack(args.base, jar_bytes)
    if args.packwiz:
        build_packwiz(args.packwiz, jar_bytes)
