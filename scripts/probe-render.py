#!/usr/bin/env python3
"""Runs the real Fabric/Mixin card-render path with a recording draw service, without a display."""
import json
import os
import pathlib
import subprocess
import sys
import zipfile

root = pathlib.Path(__file__).resolve().parent.parent
os.chdir(root)
cache = pathlib.Path(os.environ.get('GRADLE_USER_HOME', pathlib.Path.home() / '.gradle'))
props = dict(line.split('=', 1) for line in pathlib.Path('gradle.properties').read_text().splitlines() if '=' in line)
mc = next((arg.split('=', 1)[1] for arg in sys.argv if arg.startswith('--mc=')), props['minecraft_version'])
loader_version = '0.20.1'
loader = next((cache / 'caches/modules-2/files-2.1/net.fabricmc/fabric-loader' / loader_version).rglob('fabric-loader-' + loader_version + '.jar'), None)
if loader is None:
    raise SystemExit('Run the matching Gradle build first.')
javac = str(pathlib.Path(os.environ['JAVA_HOME']) / 'bin/javac') if 'JAVA_HOME' in os.environ else 'javac'
output = root / 'build/probes/classes'
output.mkdir(parents=True, exist_ok=True)
subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(output), '-cp', str(loader), 'src/probe/java/ManhuntRenderProbe.java'], check=True)
probe = root / 'run/mods/manhunt-render-probe.jar'
probe.parent.mkdir(parents=True, exist_ok=True)
if probe.exists():
    raise SystemExit('A probe mod already exists: ' + str(probe))
server = '--server' in sys.argv
logfile = root / ('build/probes/server.log' if server else 'build/probes/client.log')
try:
    with zipfile.ZipFile(probe, 'w') as archive:
        for file in output.glob('*.class'):
            archive.write(file, file.name)
        archive.writestr('fabric.mod.json', json.dumps({'schemaVersion': 1, 'id': 'manhunt_render_probe', 'version': '1.0', 'environment': '*', 'depends': {'bingo_manhunt': '*'}, 'entrypoints': {'server' if server else 'client': ['ManhuntRenderProbe']}}))
    command = [str(root / ('gradlew.bat' if os.name == 'nt' else 'gradlew')), '-Pminecraft_version=' + mc] + (['runServer', '--args=--initSettings'] if server else ['runClient', '-x', 'downloadAssets'])
    with logfile.open('w') as stream:
        result = subprocess.run(command, stdout=stream, stderr=subprocess.STDOUT,
                                env=dict(os.environ, MANHUNT_PROBE_ONLY='1', JAVA_TOOL_OPTIONS='-Djava.awt.headless=true'))
finally:
    probe.unlink(missing_ok=True)
log = logfile.read_text(encoding='utf-8', errors='replace')
markers = ['MANHUNT_CARD_NAMES_OK', 'MANHUNT_REAL_PRIVACY_OK', 'MANHUNT_OPENING_TEXT_OK', 'MANHUNT_SETTINGS_OK', 'MANHUNT_RULE_MEMORY_OK', 'MANHUNT_ROSTER_OK', 'MANHUNT_LOBBY_LAYOUT_OK', 'MANHUNT_STARTER_GOALS_OK', 'MANHUNT_STARTER_ADVANCEMENTS_OK'] + (['MANHUNT_SERVER_PROBE_COMPLETE'] if server else ['MANHUNT_ICON_FONT_OK', 'MANHUNT_YACL_CONFIG_OK', 'MANHUNT_NATIVE_ACTIONS_OK', 'MANHUNT_CARD_SELECTION_OK', 'MANHUNT_PREY_VIEW_OK', 'MANHUNT_REAL_RENDER_OK gui=false', 'MANHUNT_REAL_RENDER_OK gui=true', 'MANHUNT_RENDER_PROBE_COMPLETE'])
markers.append('MANHUNT_COMMANDS_OK ' + ('DEDICATED' if server else 'INTEGRATED'))
if not all(marker in log for marker in markers):
    raise SystemExit('Probe failed; inspect ' + str(logfile))
if result.returncode and (server or 'No available video device' not in log):
    raise SystemExit('Unexpected runtime failure; inspect ' + str(logfile))
print('Fabric/Mixin probe passed:', ', '.join(markers))
if result.returncode:
    print('Full client startup remains blocked by SDL: no available video device.')
print('Log:', logfile)
