#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Install user-owned tools and preserve HTTPS verification. Never put proxy credentials in the repository.
python3 - "$@" <<'PY'
import hashlib, os, pathlib, subprocess, sys, tarfile, urllib.parse, zipfile
root = pathlib.Path('/workspace/toolchains')
root.mkdir(parents=True, exist_ok=True)
def download(url, dest):
    subprocess.run(['curl', '--fail', '--location', '--silent', '--show-error', '--retry', '2', url, '-o', str(dest)], check=True)
def verified(url, dest, expected=None):
    download(url, dest)
    if expected is None:
        checksum = dest.with_suffix(dest.suffix + '.sha256')
        download(url + '.sha256', checksum)
        expected = checksum.read_text().split()[0]
    actual = hashlib.file_digest(dest.open('rb'), 'sha256').hexdigest()
    if actual != expected:
        dest.unlink()
        raise RuntimeError('SHA-256 mismatch: ' + url)
java = next((p for p in sorted(root.glob('jdk-25*')) if (p / 'bin/javac').exists()), None)
if java is None:
    archive = root / 'jdk25.tar.gz'
    verified('https://download.oracle.com/java/25/latest/jdk-25_linux-x64_bin.tar.gz', archive)
    with tarfile.open(archive) as tar: tar.extractall(root, filter='data')
    java = next(p for p in sorted(root.glob('jdk-25*')) if (p / 'bin/javac').exists())
properties = dict(line.split('=', 1) for line in pathlib.Path('gradle/wrapper/gradle-wrapper.properties').read_text().splitlines() if '=' in line)
url = properties['distributionUrl'].replace('\\:', ':')
directory = pathlib.Path(urllib.parse.urlparse(url).path).name.removesuffix('-bin.zip')
gradle = root / directory / 'bin/gradle'
if not gradle.exists():
    archive = root / 'gradle.zip'
    verified(url, archive, properties['distributionSha256Sum'])
    with zipfile.ZipFile(archive) as z: z.extractall(root)
    gradle.chmod(0o755)
env = os.environ.copy()
env['JAVA_HOME'] = str(java)
env['GRADLE_USER_HOME'] = str(pathlib.Path('/workspace/gradle-cache'))
arguments = []
for protocol in ('http', 'https'):
    proxy = env.get(protocol.upper() + '_PROXY') or env.get(protocol + '_proxy')
    if proxy:
        parsed = urllib.parse.urlparse(proxy)
        if parsed.username or parsed.password:
            raise RuntimeError('This helper supports the managed credential-free proxy route only')
        arguments += ['-D' + protocol + '.proxyHost=' + parsed.hostname, '-D' + protocol + '.proxyPort=' + str(parsed.port or 80)]
trust = pathlib.Path('/etc/ssl/certs/java/cacerts')
if trust.exists(): arguments += ['-Djavax.net.ssl.trustStore=' + str(trust)]
result = subprocess.run([str(gradle), '--no-daemon', *arguments, *(sys.argv[1:] or ['build'])], env=env)
sys.exit(result.returncode)
PY
