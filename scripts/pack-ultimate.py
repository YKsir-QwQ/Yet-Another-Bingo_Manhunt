"""Build one Manhunt .mrpack from the corresponding official Fabric edition of Ultimate.

Python 3.11+. Pass --check-only to audit all upstream editions without local mod builds.
Use --git to read a local clone of https://gitlab.com/horrific-tweaks/bingo-modpack.
"""
import argparse
import hashlib
import io
import json
from pathlib import Path
import re
import subprocess
import tomllib
from typing import NamedTuple
from urllib.parse import quote
from urllib.request import Request, urlopen
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / "build/compat-packs"
INDEX = "modrinth.index.json"
NAME = "Yet Another Bingo：Manhunt"
BINGO = "yet-another-minecraft-bingo"
GITLAB = "https://gitlab.com/horrific-tweaks/bingo-modpack"


class Target(NamedTuple):
    release: str
    version: str
    commit: str
    folder: str  # Before 26.3 the Fabric manifest still lived under quilt/.
    manifest_sha256: str
    pack_sha256: str
    imblocker: str
    mcwifipnp: str
    bingo: str | None  # Only replace the Bingo mod where Manhunt requires the 3.0 API.


PACKS = {
    "26.4.1": Target("ExJX9ZVm", "3.0.1", "9f7d2fda1a4d0a94945c305550a3d2b673ac9a3d", "fabric",
        "bfa78968ca005025e27d3e36a561f14c09e4882fee797d7c2868bddf2d2a74f0",
        "73585a2fd5dd8a6acb9b7b4607e5c8bdac4170e53b64eb43ef69ff02fea118df",
        "ItyT6CSP", "hAJhOsYv", None),
    "26.3": Target("wQg1dvKz", "2.16.0", "3fc1ac752925e980d64072f957106c84defe5101", "fabric",
        "641715e9c3c32c5f0e1ef19da5c084ffc66158e81ff1024508bf72b8b4355354",
        "259495944f16cfbd0ed74cf9efb489c258bd6533828fabb265816808c0667466",
        "ItyT6CSP", "Bj7WrQZY", "w11NomiH"),
    "26.2": Target("l8VmobDJ", "2.13.0", "44b1bda155677fe2abeed20950f56e77aeda00bc", "quilt",
        "9cfabbcb0662b55ab2a2f7c3776a263f82fe2176d0bc4296e17aa1eaf453719a",
        "19112cb29b34cdc3aa22ddbb8a5e77027c841f044187ce09a9bf87079df12d37",
        "ItyT6CSP", "6kaBzAJ1", "gPrY3BJs"),
    "26.1.2": Target("ck37V5oi", "2.10.0", "e1c5b3d7960d3e1b1a778b9eafbfe95b8dd27492", "quilt",
        "3b401d094e4a6c73fb7bfc5cc84354d1c755e414d0fec45540cf4a36b2c45d63",
        "6180fd3101719b7ec6116f4a5b841d4902ef3c325eba4e21b2353b3ea1e55aaa",
        "ItyT6CSP", "Ozm58dTo", "3ejMHRvq"),
    "1.21.11": Target("5Th4NGrW", "2.9.6", "ed4884e22f0e8a8d0cdd562cd701756bc8d5e654", "quilt",
        "8ad616a12af423e7d055bf766ddbf25f908444b5179b92cc06ea6d5ddf9a18f8",
        "dab6763c3c989822c1c4c2a832ad9bed3b97eeafa70f1ecf4065dfad48873f70",
        "KMhrDgTi", "TfZScYSR", None),
    "1.21.10": Target("f4rPCXgh", "2.9.2", "2785167d29e4109f55710804ad8a954783e7b753", "quilt",
        "92088f221d22cfa51193873d06143f5e55886e4a9fdf863c154921f732fec3da",
        "0859464f72ba3e1f52ab1294a00667315697f652df9481d7b6beb4bb9a5bb332",
        "KMhrDgTi", "LAsE1YI5", None),
    "1.21.8": Target("qgEli7kx", "2.7.8", "216be3c538c8622e2bad3971ef92dcf1c0d06531", "quilt",
        "079ff47cb19482cbeecf063f85984e3b0e692e13dfed3bc21c7cdd90ce5156b3",
        "cd070a27f2e20d9dfe486959da5a5f229d9682e62dd8eac02cfc27d021ca4ba8",
        "SeLiqCcI", "b5hxXrKG", None),
    "1.21.7": Target("upPInS1F", "2.7.5", "e17c189677eb85eebf19f9d6c02b7db0657fb6ff", "quilt",
        "01603d314a62d52e1a1cae4e111d4a11eb9e15fe2b4aa88fc34301f58620836c",
        "d8555febc1838a057157fef37c1f3d1bf4e766c1ce08df1fbc23853c14d0f621",
        "SeLiqCcI", "b5hxXrKG", None),
    "1.21.5": Target("605F3S3w", "2.6.3", "865a910ae4a108358f3764178b8d7e6b5dabd9b5", "quilt",
        "83802ba1c3cf47c447da759d1257368ba3d66e28d8eb813be0ccbdbc3800e70b",
        "92743c6921724fbc034d32f382381a102098df95dbc7a33576d147631d14d5dc",
        "SeLiqCcI", "oIbAxjEl", None),
    "1.21.4": Target("2bH2Ea2b", "1.7.5", "b481ed830b832e6df1ed28657cf49d4364e796f5", "quilt",
        "11543bb521e0bdc85fc4a588dcab51c97a798fadc186559636be4e2b706d2154",
        "04566cde9c35a44d5934bfa8a9747b8750e6ce7d432bf2282b5c00542308eead",
        "SeLiqCcI", "jtHig8xJ", None),
    "1.21.3": Target("1BUmWy3h", "1.6.1", "cd3eb3cd1d7a7a8479b42c3ea04a57294de09ec4", "quilt",
        "0aaac47664adea0a65373cbf29de763498f28c3eb0cef40d292f9789436938cf",
        "f881e34f3bc190c2e1c79900dd660cc8116fdd3243b0a07632961571cbcd1286",
        "SeLiqCcI", "jtHig8xJ", None),
}

# Official Fabric download IDs and the expected content of each additional JAR.
MODS = {
    "jtHig8xJ": ("RTWpcTBp", "mcwifipnp-1.9.0-1.21.4-fabric.jar",
                 "0e45131145239229e075090a4e912435c1c560a5dd0f16c74984d30de6510a67"),
    "oIbAxjEl": ("RTWpcTBp", "mcwifipnp-1.9.0-1.21.5-fabric.jar",
                 "cbfff6d316614349635c6bd5e336cc0a74083144364454caf49af3901745ce61"),
    "b5hxXrKG": ("RTWpcTBp", "mcwifipnp-1.9.6-1.21.6-fabric.jar",
                 "37c0ffd5a15cf7b0ff90ccb53cea4d7417dd0fc9c2d072c0a96abf3297ee2a1b"),
    "TfZScYSR": ("RTWpcTBp", "mcwifipnp-2.0.8-1.21.11-fabric.jar",
                 "3f05c7ccf1d03962cf6f589633be712ad9f5cf40cce7325bca602ce94857be36"),
    "LAsE1YI5": ("RTWpcTBp", "mcwifipnp-2.0.8-1.21.9-fabric.jar",
                 "02b7bb689f8a9ab9de534add74a00142b76a505b8162a25715159e3bb5cd7405"),
    "Ozm58dTo": ("RTWpcTBp", "mcwifipnp-2.0.8-26.1.2-fabric.jar",
                 "42053f8bfd16294f5ec5a8e1629e13c48289d9436889de113eb136cbb8656c8c"),
    "6kaBzAJ1": ("RTWpcTBp", "mcwifipnp-2.1.3-26.2-fabric.jar",
                 "ef34db7d9676f0849ec13d1108ebbda0b8ac78322aa87464fa6fdfd201c65564"),
    "Bj7WrQZY": ("RTWpcTBp", "mcwifipnp-2.1.4-26.3-fabric.jar",
                 "106b6c7a8705172d3115139a71bdc1d662b7a8770a325b2430ad0c956b382550"),
    "hAJhOsYv": ("RTWpcTBp", "mcwifipnp-2.1.4-26.4-fabric.jar",
                 "2209c4bd71c5bb7570aef9dca972f108e9d072162d678a2494464173c3e2424d"),
    "SeLiqCcI": ("WMDesFsZ", "IMBlocker-5.6.3-fabric+1.17-1.21.8.jar",
                 "6a9049c62c55c8a29d6c35ed151175f6c5e3c3bf3867a2a9de7b51c2eb6a00b8"),
    "KMhrDgTi": ("WMDesFsZ", "IMBlocker-6.2.4-fabric+1.21.9-1.21.11.jar",
                 "b67682201ea2dd95e10d34f633f01f62efdbd9dcfe6b286758d35f399871c7e4"),
    "ItyT6CSP": ("WMDesFsZ", "IMBlocker-7.3.4-fabric-26.1+.jar",
                 "b0467b36c08c4318a45592f61c8899c0b2ab5aa4eea9370fd7d929a577420c26"),
    "3ejMHRvq": ("mHeNceaH", "bingo-3.0.1+mc26.1.jar",
                 "75db16965aa76b22130dec63b863f72a2b4ff0e361956cb70b365fa9ac6aaf40"),
    "gPrY3BJs": ("mHeNceaH", "bingo-3.0.1+mc26.2.jar",
                 "7df791615e8d805c81e3d341f2e462858456f88d828358eaedb304275021d06d"),
    "w11NomiH": ("mHeNceaH", "bingo-3.0.1+mc26.3.jar",
                 "f661819d5bf070a5e8675fe260a9d2fbdf8e92bf728c16d08ce769266600d4af"),
}


def sha(data):
    return hashlib.sha256(data).hexdigest()


def cdn(project, release, filename):
    return f"https://cdn.modrinth.com/data/{project}/versions/{release}/{quote(filename)}"


def download(path, url, hashes, size=None):
    if path.is_file():
        raw = path.read_bytes()
    else:
        request = Request(url, headers={"User-Agent": "BingoManhunt/1.4 (YKsir-QwQ)"})
        with urlopen(request, timeout=90) as response:
            raw = response.read()
    if size is not None and len(raw) != size or any(hashlib.new(k, raw).hexdigest() != v for k, v in hashes.items()):
        raise ValueError(f"Download mismatch for {url}")
    if not path.is_file():
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(raw)
    return raw


def source(mc, target, repo):
    rev, folder = target.commit, target.folder
    if repo:
        raw = subprocess.check_output(["git", "-C", repo, "archive", "--format=zip", rev, folder])
    else:
        path = CACHE / f"{mc}.zip"
        url = f"{GITLAB}/-/archive/{rev}/bingo-modpack-{rev}.zip?path={folder}"
        raw = download(path, url, {})
    with ZipFile(io.BytesIO(raw)) as z:
        manifest, = [n for n in z.namelist() if n.endswith(f"{folder}/pack.toml")]
        prefix = manifest.removesuffix("pack.toml")
        pack = z.read(manifest)
        index = z.read(prefix + "index.toml")
        if sha(pack) != target.manifest_sha256:
            raise ValueError(f"Unexpected GitLab manifest at {rev}")
        settings = tomllib.loads(pack.decode())
        if (sha(index) != settings["index"]["hash"] or settings["version"] != target.version
                or settings["versions"].get("minecraft") != mc or "fabric" not in settings["versions"]):
            raise ValueError(f"Expected a verified Fabric index for {mc}")
        files = {}
        for entry in tomllib.loads(index.decode())["files"]:
            name = entry["file"]
            data = z.read(prefix + name)
            if name in files or sha(data) != entry["hash"]:
                raise ValueError(f"Bad packwiz entry {name}")
            files[name] = (data, entry.get("metafile", False))
    return settings, files


def environment(side):
    return {s: "required" if side in (s, "both") else "unsupported" for s in ("client", "server")}


def upstream(mc, target, repo):
    settings, files = source(mc, target, repo)
    filename = f"{settings['name']}-{target.version}.mrpack"
    raw = download(CACHE / f"{mc}.mrpack", cdn("oMMOxJjh", target.release, filename),
                   {"sha256": target.pack_sha256})
    overrides = {}
    with ZipFile(io.BytesIO(raw)) as z:
        index = json.loads(z.read(INDEX))
        expected = {"minecraft": mc, "fabric-loader": settings["versions"]["fabric"]}
        if (index["dependencies"] != expected or index["versionId"] != target.version
                or index["game"] != "minecraft" or index["formatVersion"] != 1):
            raise ValueError("Ultimate release and GitLab manifest disagree")
        mods = {r["path"]: r for r in index["files"]}
        remaining = mods.copy()
        for name, (data, meta) in files.items():
            if not meta:
                if z.read("overrides/" + name) != data:
                    raise ValueError(f"Ultimate override mismatch: {name}")
                overrides[name] = data
                continue
            pw = tomllib.loads(data.decode())
            item = remaining.pop("mods/" + pw["filename"])
            spec = pw["download"]
            if (item["downloads"] != [spec["url"]] or item["hashes"][spec["hash-format"]] != spec["hash"]
                    or item["env"] != environment(pw["side"])):
                raise ValueError(f"Ultimate download mismatch: {name}")
        contents = {f for f in z.namelist() if not f.endswith("/")}
        if (remaining or len(mods) != len(index["files"])
                or contents != {INDEX} | {"overrides/" + name for name in overrides}):
            raise ValueError("Unexpected upstream files")
    return index, mods, overrides


def release_version(text):
    # These packs use stable Minecraft, Fabric API and loader versions for comparison.
    return tuple(map(int, text.split("+")[0].split("-")[0].split(".")))


def check_dependencies(meta, mc, loader, api):
    installed = {"minecraft": mc, "fabricloader": loader, "fabric-api": api, "fabric": api,
                 "java": "25" if mc.startswith("26.") else "21"}
    for key, current in installed.items():
        rule = meta["depends"].get(key, "*")
        if rule == "*" or isinstance(rule, list) and current in rule:
            continue
        if not isinstance(rule, str):
            raise ValueError(f"{meta['id']} requires {key} {rule}, found {current}")
        for token in rule.split():
            op, value = re.fullmatch(r"(>=|<=|>|<|=)?(.+)", token).groups()
            actual, expected = release_version(current), release_version(value)
            meets = {">=": actual >= expected, "<=": actual <= expected,
                     "<": actual < expected, ">": actual > expected}
            if not meets.get(op, current == value):
                raise ValueError(f"{meta['id']} requires {key} {rule}, found {current}")


def jar_info(data, mod_id, mc, loader, api, local=False):
    with ZipFile(io.BytesIO(data)) as z:
        meta = json.loads(z.read("fabric.mod.json"))
        if meta["id"] != mod_id or z.testzip() is not None:
            raise ValueError(f"Invalid {mod_id} JAR")
        check_dependencies(meta, mc, loader, api)
        if local:
            for side in ("main", "client"):
                z.getinfo(meta["entrypoints"][side][0].replace(".", "/") + ".class")
            return meta, z.read(meta["icon"])
    return meta


def extra(release, mod_id, mc, loader, api):
    project, name, digest = MODS[release]
    url = cdn(project, release, name)
    raw = download(CACHE / name, url, {"sha256": digest})
    meta = jar_info(raw, mod_id, mc, loader, api)
    entry = {"path": "mods/" + name, "fileSize": len(raw), "downloads": [url],
             "hashes": {k: hashlib.new(k, raw).hexdigest() for k in ("sha1", "sha512")},
             "env": environment("client" if mod_id == "imblocker" else "both")}
    return entry, meta


def verify_file(entry):
    path = CACHE / Path(entry["path"]).name
    if not path.is_file():
        path = CACHE / "remote" / entry["hashes"]["sha1"]
    return download(path, entry["downloads"][0], entry["hashes"], entry["fileSize"])


def mod_version(project):
    lines = (project / "gradle.properties").read_text(encoding="utf-8").splitlines()
    return dict(line.split("=", 1) for line in lines if "=" in line)["mod_version"]


def pack(mc, args):
    target = PACKS[mc]
    index, mods, files = upstream(mc, target, args.git)
    # Bingo 3.0.1 bundles Fabric Language Kotlin 1.14.2 (Loader >= 0.19.5).
    if target.bingo:
        index["dependencies"]["fabric-loader"] = "0.20.1"
    loader = index["dependencies"]["fabric-loader"]
    api, = [name.removeprefix("mods/fabric-api-").removesuffix(".jar")
            for name in mods if name.startswith("mods/fabric-api-")]
    original, = [name for name in mods if name.startswith("mods/bingo-")]
    if args.verify_downloads:
        for item in mods.values():
            verify_file(item)
    if target.bingo:
        mods.pop(original)
        bingo, meta = extra(target.bingo, BINGO, mc, loader, api)
        mods[bingo["path"]] = bingo
    else:
        meta = jar_info(verify_file(mods[original]), BINGO, mc, loader, api)
    for mod in ("imblocker", "mcwifipnp"):
        entry, _ = extra(getattr(target, mod), mod, mc, loader, api)
        if entry["path"] in mods:
            raise ValueError(f"Duplicate download: {entry['path']}")
        mods[entry["path"]] = entry
    print(f"Fabric {mc} / Ultimate {target.version} / Bingo {meta['version']} / {len(mods)} downloads")
    if args.check_only:
        return

    version = mod_version(ROOT)
    spectator = mod_version(ROOT / "spectator")
    icons = {}
    for path, base, expected, mod_id in [
            (args.jar, "yet-another-bingo-manhunt", version, "bingo_manhunt"),
            (args.spectator, "bingo-spectator", spectator, "bingo_spectator")]:
        project = ROOT if mod_id == "bingo_manhunt" else ROOT / "spectator"
        filename = f"{base}-{expected}+mc{mc}.jar"
        data = (path or project / "build/libs" / filename).read_bytes()
        info, icon = jar_info(data, mod_id, mc, loader, api, local=True)
        if info["version"] != f"{expected}+mc{mc}":
            raise ValueError(f"Wrong local version, expected {filename}")
        if mod_id == "bingo_manhunt":
            if info["depends"].get(BINGO) != meta["version"] or "bingo_spectator" in info["depends"]:
                raise ValueError(f"Manhunt must match {meta['version']} and allow play without Spectator")
        elif {BINGO, "bingo_manhunt"} & info["depends"].keys():
            raise ValueError("Spectator must remain standalone")
        icons[mod_id] = icon
        files["mods/" + filename] = data
    files["icon.png"] = icons["bingo_manhunt"]
    if (files["icon.png"] != (ROOT / "src/main/resources/assets/bingo_manhunt/icon.png").read_bytes()
            or files["icon.png"] == icons["bingo_spectator"]):
        raise ValueError("Expected the Manhunt pack icon and a distinct spectator icon")
    index.update(name=NAME, versionId=target.version + "-manhunt." + version,
                 files=sorted(mods.values(), key=lambda item: item["path"]))
    # Keep each edition's original overrides; don't offer Ultimate updates for a fork.
    checker = "config/simpleupdatechecker_modpack.json"
    if checker in files:
        label = json.loads(files[checker])
        label.update(project_id="yet-another-bingo-manhunt", display_name=NAME, version_id=index["versionId"])
        files[checker] = json.dumps(label, ensure_ascii=False, indent=2).encode()
        files["config/simpleupdatechecker_user.json"] = b'{"disable_update_checking":true}\n'
    files["credits.txt"] = (ROOT / "credits.txt").read_bytes().replace(b"\r\n", b"\n")
    entries = {"overrides/" + name: data for name, data in files.items()}
    entries[INDEX] = json.dumps(index, ensure_ascii=False, indent=2).encode()
    output = CACHE / f"Yet-Another-Bingo-Manhunt-mc{mc}.mrpack"
    with ZipFile(output, "w") as archive:
        for name, data in sorted(entries.items()):
            archive.writestr(ZipInfo(name), data, compress_type=ZIP_DEFLATED)
    with ZipFile(output) as archive:
        if any(archive.read(name) != data for name, data in entries.items()):
            raise ValueError("Pack verification failed")
    print(sha(output.read_bytes()), output)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mc", choices=PACKS)
    parser.add_argument("--git", type=Path, help="Local clone of the GitLab repository")
    parser.add_argument("--jar", type=Path, help="Override the Manhunt JAR from build/libs")
    parser.add_argument("--spectator", type=Path, help="Override the spectator JAR from spectator/build/libs")
    parser.add_argument("--check-only", action="store_true", help="Validate upstream sources without packaging")
    parser.add_argument("--verify-downloads", action="store_true", help="Download and check every upstream mod")
    options = parser.parse_args()
    if not options.mc and not options.check_only:
        parser.error("specify --mc when building an installable pack")
    for game in [options.mc] if options.mc else PACKS:
        pack(game, options)
