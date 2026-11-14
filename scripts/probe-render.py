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
cache = pathlib.Path(os.environ.get('GRADLE_USER_HOME', '/workspace/gradle-cache'))
loader = next((cache / 'caches/modules-2/files-2.1/net.fabricmc/fabric-loader/0.19.5').rglob('fabric-loader-*.jar'), None)
java = pathlib.Path(os.environ['JAVA_HOME']) if os.environ.get('JAVA_HOME') else next(pathlib.Path('/workspace/toolchains').glob('jdk-25*'))
if loader is None:
    raise SystemExit('Build first: bash scripts/cloud-build.sh build')
output = root / 'build/probes/classes'
output.mkdir(parents=True, exist_ok=True)
subprocess.run([str(java / 'bin/javac'), '-d', str(output), '-cp', str(loader), 'src/probe/java/ManhuntRenderProbe.java'], check=True)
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
        archive.writestr('fabric.mod.json', json.dumps({'schemaVersion': 1, 'id': 'manhunt_render_probe', 'version': '1.0', 'environment': '*', 'depends': {'bingo_manhunt': '*'}, 'entrypoints': {'main': ['ManhuntRenderProbe']}}))
    command = ['bash', 'scripts/cloud-build.sh'] + (['runServer', '--args=--initSettings'] if server else ['runClient', '-x', 'downloadAssets'])
    with logfile.open('w') as stream:
        result = subprocess.run(command, stdout=stream, stderr=subprocess.STDOUT)
finally:
    probe.unlink(missing_ok=True)
log = logfile.read_text()
markers = ['MANHUNT_REAL_PRIVACY_OK', 'MANHUNT_OPENING_TEXT_OK', 'MANHUNT_SETTINGS_OK', 'MANHUNT_RULE_MEMORY_OK', 'MANHUNT_SPECTATOR_MODE_OK', 'MANHUNT_LOBBY_LAYOUT_OK', 'MANHUNT_STARTER_GOALS_OK', 'MANHUNT_STARTER_ADVANCEMENTS_OK', 'MANHUNT_CAMERA_CHANNEL_OK'] + (['MANHUNT_SERVER_PROBE_COMPLETE'] if server else ['MANHUNT_ICON_FONT_OK', 'MANHUNT_YACL_CONFIG_OK', 'MANHUNT_NATIVE_ACTIONS_OK', 'MANHUNT_CARD_SELECTION_OK', 'MANHUNT_SPECTATOR_ROTATION_OK', 'MANHUNT_SPECTATOR_HANDS_OK', 'MANHUNT_PREY_VIEW_OK', 'MANHUNT_REAL_RENDER_OK gui=false', 'MANHUNT_REAL_RENDER_OK gui=true', 'MANHUNT_RENDER_PROBE_COMPLETE'])
if not all(marker in log for marker in markers):
    raise SystemExit('Probe failed; inspect ' + str(logfile))
if result.returncode and (server or 'No available video device' not in log):
    raise SystemExit('Unexpected runtime failure; inspect ' + str(logfile))
print('Fabric/Mixin probe passed:', ', '.join(markers))
if result.returncode:
    print('Full client startup remains blocked by SDL: no available video device.')
print('Log:', logfile)
