"""Build the Manhunt pack from the pinned GitLab packwiz source. Python 3.11+."""
import argparse
import hashlib
import io
import json
from pathlib import Path
import sys
import tomllib
from urllib.request import Request, urlopen
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "build/pack-work"
BASE = json.loads((ROOT / "docs/pack-baseline.json").read_text(encoding="utf-8"))
MC = BASE["dependencies"]["minecraft"]
REV = BASE["upstreamSourceCommit"]
GITLAB = f"https://gitlab.com/horrific-tweaks/bingo-modpack/-/archive/{REV}/bingo-modpack-{REV}.zip?path=fabric"


def version(project):
    return dict(line.split("=", 1) for line in (project / "gradle.properties").read_text().splitlines()
                if "=" in line)["mod_version"]


VERSION = version(ROOT)
SPECTATOR_VERSION = version(ROOT / "spectator")
JAR = f"yet-another-bingo-manhunt-{VERSION}+mc{MC}.jar"
SPECTATOR = f"bingo-spectator-{SPECTATOR_VERSION}+mc{MC}.jar"
NAME = "Yet Another Bingo：Manhunt"
PACK_VERSION = f"{BASE['packVersion']}-manhunt.{VERSION}"
RELEASE_FILE = "Yet-Another-Bingo-Manhunt.mrpack"
INDEX = "modrinth.index.json"


def verify_jar(data, mod_id, expected_version):
    with ZipFile(io.BytesIO(data)) as jar:
        meta = json.loads(jar.read("fabric.mod.json"))
        deps = meta["depends"]
        versions = deps["minecraft"]
        if (meta["id"] != mod_id or meta["version"] != f"{expected_version}+mc{MC}"
                or MC not in (versions if isinstance(versions, list) else [versions])
                or (mod_id == "bingo_manhunt" and deps.get("yet-another-minecraft-bingo") != "3.0.1")
                or (mod_id == "bingo_spectator" and "bingo_manhunt" in deps)
                or deps["fabricloader"] != ">=0.20.1"
                or deps["fabric-api"] not in (">=0.169.4+26.4", ">=0.170.1+26.4.1")):
            raise ValueError(f"Expected {mod_id} {expected_version} for Minecraft {MC}")
        for side in ("main", "client"):
            jar.getinfo(meta["entrypoints"][side][0].replace(".", "/") + ".class")
        if jar.testzip() is not None:
            raise ValueError(f"Damaged {mod_id} JAR")
        return jar.read(meta["icon"])


def fetch(url):
    request = Request(url, headers={"User-Agent": f"BingoManhunt/{VERSION} (YKsir-QwQ)"})
    with urlopen(request, timeout=60) as response:
        return response.read()


def read_packwiz(read):
    # Verify the manifest and index before opening any paths supplied by the pack.
    manifest = read("pack.toml")
    index = read("index.toml")
    if (hashlib.sha256(manifest).hexdigest() != BASE["packwizManifestSha256"]
            or hashlib.sha256(index).hexdigest() != tomllib.loads(manifest.decode())["index"]["hash"]):
        raise ValueError(f"Expected fabric/ from GitLab commit {REV}")
    files = {}
    metafiles = set()
    for item in tomllib.loads(index.decode())["files"]:
        name = item["file"]
        data = read(name)
        if hashlib.sha256(data).hexdigest() != item["hash"]:
            raise ValueError(f"Packwiz file hash mismatch for {name}")
        files[name] = data
        if item.get("metafile"):
            metafiles.add(name)
    return manifest, files, metafiles


def gitlab_source(directory):
    if directory:
        return read_packwiz(lambda name: (directory / name).read_bytes())
    with ZipFile(io.BytesIO(fetch(GITLAB))) as archive:
        return read_packwiz(lambda name: archive.read(f"bingo-modpack-{REV}-fabric/fabric/{name}"))


def check_release(path, files, metafiles):
    # The official export provides SHA-512 and file sizes not present in packwiz.
    raw = path.read_bytes() if path else fetch(BASE["packUrl"])
    if hashlib.sha512(raw).hexdigest() != BASE["packSha512"]:
        raise ValueError("Ultimate SHA-512 mismatch. Check docs/pack-baseline.json")
    with ZipFile(io.BytesIO(raw)) as archive:
        index = json.loads(archive.read(INDEX))
        if (index["dependencies"] != BASE["dependencies"] or index["versionId"] != BASE["packVersion"]
                or not all(item in index["files"] for item in BASE["requiredMods"] + BASE["optionalIntegrations"])):
            raise ValueError("Ultimate manifest does not match the pinned dependencies")
        for name in files.keys() - metafiles:
            if archive.read("overrides/" + name) != files[name]:
                raise ValueError(f"Ultimate override differs from GitLab: {name}")
    downloads = {item["path"]: item for item in index["files"]}
    if len(downloads) != len(metafiles):
        raise ValueError("GitLab and Modrinth mod counts differ")
    for name in metafiles:
        check_download(files[name], downloads)
    return downloads


def check_download(data, downloads):
    mod = tomllib.loads(data.decode())
    download = mod["download"]
    item = downloads["mods/" + mod["filename"]]
    expected = {side: "required" if mod["side"] in (side, "both") else "unsupported" for side in ("client", "server")}
    if (item["env"] != expected or item["downloads"] != [download["url"]]
            or item["hashes"][download["hash-format"]] != download["hash"]):
        raise ValueError(f"Mismatched download: {mod['filename']}")
    return item


def add_mods(files, metafiles, downloads):
    # This local derivative has no Modrinth update feed. Keep the pack label on the title screen.
    config = "config/simpleupdatechecker_modpack.json"
    label = json.loads(files[config])
    label.update(project_id="yet-another-bingo-manhunt", display_name=NAME, version_id=PACK_VERSION)
    files[config] = json.dumps(label, ensure_ascii=False, indent=2).encode()
    files["config/simpleupdatechecker_user.json"] = b'{"disable_update_checking":true}\n'
    for key, extra in BASE["additionalMods"].items():
        entry = extra.copy()
        title = entry.pop("name")
        url = entry["downloads"][0]
        project, _, release, _ = url.split("/data/")[1].split("/")
        side = "both" if entry["env"]["server"] == "required" else "client"
        name = f"mods/{key}.pw.toml"
        if name in files or entry["path"] in downloads:
            raise ValueError(f"Duplicate mod: {title}")
        files[name] = (f'name = "{title}"\nfilename = "{Path(entry["path"]).name}"\nside = "{side}"\n\n'
                       f'[download]\nurl = "{url}"\nhash-format = "sha512"\nhash = "{entry["hashes"]["sha512"]}"\n\n'
                       f'[update.modrinth]\nmod-id = "{project}"\nversion = "{release}"\n').encode()
        metafiles.add(name)
        downloads[entry["path"]] = entry


def release_overrides(files):
    """Export only Manhunt files and credited Vanilla Tweaks resources, with fresh client presets."""
    packs = ["Lower Shield", "Unobtrusive Rain", "Unobtrusive Snow", "Visual Honey Stages"]
    result = {f"resourcepacks/{p}.zip": files[f"resourcepacks/{p}.zip"] for p in packs}
    result["credits.txt"] = (ROOT / "credits.txt").read_bytes().replace(b"\r\n", b"\n")
    result["resourcepacks/credits.txt"] = result["credits.txt"]
    result["config/simpleupdatechecker_modpack.json"] = json.dumps({
        "display_name": NAME, "version_id": PACK_VERSION, "project_id": "yet-another-bingo-manhunt",
        "release_type": ["release"]
    }, ensure_ascii=False, indent=2).encode()
    result["config/simpleupdatechecker_user.json"] = b'{"disable_update_checking":true}\n'
    enabled = ["vanilla", "fabric", *(f"file/{p}.zip" for p in packs), "scoreboard-overhaul:round"]
    options = {"version": 5141, "onboardAccessibility": "true", "guiScale": 3,
               "resourcePacks": json.dumps(enabled, separators=(",", ":")),
               "soundCategory_music": 0.0, "key_key.saveToolbarActivator": "key.keyboard.unknown"}
    result["config/yosbr/options.txt"] = "".join(f"{k}:{v}\n" for k, v in options.items()).encode()
    voice = {"microphone_activation_type": "PTT", "muted": "true", "show_group_hud": "true",
             "group_player_icon_pos_x": 124, "group_player_icon_pos_y": 4, "group_hud_icon_scale": 2.0,
             "hud_icon_pos_x": 16, "hud_icon_pos_y": -16, "freecam_mode": "CAMERA"}
    result["config/yosbr/config/voicechat/voicechat-client.properties"] = "".join(
        f"{k}={v}\n" for k, v in voice.items()).encode()
    fog = {kind: {"enable": True, "environment_end_multiplier": 200 if kind == "DIMENSION_OR_BOSS" else 100,
                  "environment_start_multiplier": 100, "render_distance_start_multiplier": 100,
                  "render_distance_end_multiplier": 100, "sky_end_multiplier": 100, "cloud_end_multiplier": 100}
           for kind in ("DIMENSION_OR_BOSS", "ATMOSPHERIC", "WATER", "LAVA", "POWDER_SNOW")}
    result["config/yosbr/config/sodium-extra-options.json"] = json.dumps({
        "extra_settings": {"tutorial_toast": False}, "render_settings": {"fog_type_config": fog}
    }, indent=2).encode()
    for path in ("icon.png", f"mods/{JAR}", f"mods/{SPECTATOR}"):
        result[path] = files[path]
    return result


def build_mrpack(files, metafiles, downloads, release=False):
    mods = [check_download(files[name], downloads) for name in metafiles]
    if len({item["path"] for item in mods}) != len(mods):
        raise ValueError("Duplicate mod paths")
    index = dict(formatVersion=1, game="minecraft", name=NAME, versionId=PACK_VERSION,
                 files=sorted(mods, key=lambda item: item["path"]), dependencies=BASE["dependencies"])
    overrides = release_overrides(files) if release else {k: v for k, v in files.items() if k not in metafiles}
    entries = {"overrides/" + path: data for path, data in overrides.items()}
    entries[INDEX] = json.dumps(index, indent=2, ensure_ascii=False).encode()
    output = OUT / (RELEASE_FILE if release else f"{NAME}.mrpack")
    with ZipFile(output, "w") as archive:
        for name, data in sorted(entries.items()):
            archive.writestr(ZipInfo(name), data, compress_type=ZIP_DEFLATED)
    with ZipFile(output) as archive:
        if any(archive.read(name) != data for name, data in entries.items()):
            raise ValueError("Generated pack failed verification")
    (OUT / "icon.png").write_bytes(files["icon.png"])
    print(output)


def build_packwiz(manifest, files, metafiles):
    files = files.copy()
    lines = ['hash-format = "sha256"']
    for name, data in sorted(files.items()):
        lines.extend(["", "[[files]]", f'file = "{name}"', f'hash = "{hashlib.sha256(data).hexdigest()}"'])
        if name in metafiles:
            lines.append("metafile = true")
    files["index.toml"] = ("\n".join(lines) + "\n").encode()
    digest = hashlib.sha256(files["index.toml"]).hexdigest()
    files["pack.toml"] = (manifest.decode().replace(f'name = "{BASE["pack"]}"', f'name = "{NAME}"')
                          .replace('author = "fennifith"', 'author = "YKsir-QwQ (based on Ultimate by fennifith)"')
                          .replace(f'version = "{BASE["packVersion"]}"', f'version = "{PACK_VERSION}"')
                          .replace(tomllib.loads(manifest.decode())["index"]["hash"], digest).encode())
    target = OUT / f"packwiz-{PACK_VERSION}" / "fabric"
    for name, data in files.items():
        destination = target / name
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_bytes(data)
    print(target)


if __name__ == "__main__":
    sys.stdout.reconfigure(errors="backslashreplace")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jar", type=Path, default=ROOT / "build/libs" / JAR)
    parser.add_argument("--spectator", type=Path, default=ROOT / "spectator/build/libs" / SPECTATOR)
    parser.add_argument("--base", type=Path, help="Local copy of the official Ultimate .mrpack")
    parser.add_argument("--release", action="store_true", help="Generate the GitHub release with Manhunt presets")
    parser.add_argument("--packwiz", type=Path, help="Use a local GitLab fabric/ checkout and export a packwiz copy")
    args = parser.parse_args()
    jar_bytes = args.jar.read_bytes()
    spectator_bytes = args.spectator.read_bytes()
    icon = verify_jar(jar_bytes, "bingo_manhunt", VERSION)
    spectator_icon = verify_jar(spectator_bytes, "bingo_spectator", SPECTATOR_VERSION)
    if icon != (ROOT / "src/main/resources/assets/bingo_manhunt/icon.png").read_bytes() or icon == spectator_icon:
        raise ValueError("Expected the current Manhunt icon and a distinct Spectator icon")
    manifest, files, metafiles = gitlab_source(args.packwiz)
    downloads = check_release(args.base, files, metafiles)
    add_mods(files, metafiles, downloads)
    files.update({f"mods/{JAR}": jar_bytes, f"mods/{SPECTATOR}": spectator_bytes, "icon.png": icon})
    OUT.mkdir(parents=True, exist_ok=True)
    build_mrpack(files, metafiles, downloads, args.release)
    if args.packwiz and not args.release:
        build_packwiz(manifest, files, metafiles)
