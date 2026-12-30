"""Verify every Fabric build and emit the list of unique installable JARs."""
import hashlib
import json
import os
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
os.chdir(ROOT)
SHARED = ["26.4", "26.4.1"]
TARGETS = ["26.1.2", "26.2", "26.3", *SHARED]


def verify(project, prefix, mod_id):
    props = dict(s.split("=", 1) for s in (project / "gradle.properties").read_text().splitlines() if "=" in s)
    classes = None
    jars = []
    for mc in TARGETS:
        version = props["mod_version"] + "+mc" + mc
        path = project / "build/libs" / f"{prefix}-{version}.jar"
        with ZipFile(path) as jar:
            if jar.testzip() is not None:
                raise ValueError(f"Damaged archive {path}")
            meta = json.loads(jar.read("fabric.mod.json"))
            expected = SHARED if mc in SHARED else [mc]
            supported = meta["depends"]["minecraft"]
            if (meta["version"] != version or meta["id"] != mod_id
                    or (supported if isinstance(supported, list) else [supported]) != expected or "voicechat" in meta["entrypoints"]):
                raise ValueError(f"Incorrect metadata in {path}")
            if mod_id == "bingo_manhunt":
                if meta["depends"].get("yet-another-minecraft-bingo") != "3.0.1" or "bingo_spectator" in meta["depends"]:
                    raise ValueError("Incorrect Bingo dependency")
                if any("spectator" in name.lower() for name in jar.namelist()):
                    raise ValueError("Spectator implementation leaked into Manhunt")
            elif {"bingo_manhunt", "yet-another-minecraft-bingo"} & meta["depends"].keys():
                raise ValueError("Spectator must remain standalone")
            for side in ("main", "client"):
                jar.getinfo(meta["entrypoints"][side][0].replace(".", "/") + ".class")
            for suffix in (".mixins.json", ".client.mixins.json"):
                config = json.loads(jar.read(mod_id + suffix))
                for key in ("mixins", "client", "server"):
                    for mixin in config.get(key, []):
                        jar.getinfo((config["package"] + "." + mixin).replace(".", "/") + ".class")
            icon = jar.read(meta["icon"])
            if icon != (project / "src/main/resources" / meta["icon"]).read_bytes():
                raise ValueError(f"Incorrect icon in {path}")
            strings = [json.loads(jar.read(f"assets/{mod_id}/lang/{lang}.json")) for lang in ("en_us", "zh_cn")]
            if not strings[0] or strings[0].keys() != strings[1].keys():
                raise ValueError(f"Missing translations in {path}")
            if mc in SHARED:
                compiled = {n: jar.read(n) for n in jar.namelist() if n.endswith(".class")}
                if classes is not None and classes != compiled:
                    raise ValueError(f"Different bytecode across shared targets for {mod_id}")
                classes = compiled
        if mc == expected[-1]:
            print(f"{hashlib.sha256(path.read_bytes()).hexdigest()}  {path.name}")
            jars.append(str(path))
    return props["mod_version"], " ".join(jars), icon


version, main, icon = verify(Path("."), "yet-another-bingo-manhunt", "bingo_manhunt")
_, spectator, eye = verify(Path("spectator"), "bingo-spectator", "bingo_spectator")
if eye == icon:
    raise ValueError("Spectator needs its own icon")
ref = os.getenv("GITHUB_REF", "")
if ref.startswith("refs/tags/") and (ref != "refs/tags/v" + version or not Path(f"docs/releases/{version}.md").is_file()):
    raise ValueError("Tag, version and release notes must match")
for page in (Path("README.md"), Path(f"docs/releases/{version}.md")):
    if page.exists():
        text = page.read_text(encoding="utf-8")
        if "Yet-Another-Bingo-Manhunt.mrpack" not in text or "Vanilla Tweaks: https://vanillatweaks.net/" not in text:
            raise ValueError(f"Missing modpack link or resource credits in {page}")
if "GITHUB_OUTPUT" in os.environ:
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        print(f"main={main}\nspectator={spectator}\nversion={version}", file=output)
