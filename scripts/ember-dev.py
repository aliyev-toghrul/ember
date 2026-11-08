#!/usr/bin/env python3
"""Checkout-local setup and serialized emulator lifecycle; no physical targets."""
import fcntl
import hashlib
import json
import os
from pathlib import Path
import shutil
import shlex
import signal
import socket
import subprocess
import sys
import time
import uuid

ROOT = Path(__file__).resolve().parents[1]
LOCAL = ROOT / '.tooling'
CONFIG = LOCAL / 'developer.json'
SERIAL = 'emulator-5580'
IMAGE = 'system-images;android-35;default;x86_64'
OWNER_PROPERTY = 'ro.boot.ember.owner'


def fail(message):
    raise RuntimeError(message)


def run(args, **kwargs):
    return subprocess.run([str(a) for a in args], check=True, **kwargs)


def common():
    return Path(subprocess.check_output(['git', '-C', str(ROOT), 'rev-parse', '--path-format=absolute', '--git-common-dir'], text=True).strip())


def validate_sdk(path):
    path = Path(path).expanduser().resolve()
    for item in ['emulator/emulator', 'cmdline-tools/19.0/bin/avdmanager',
                 'platforms/android-35/android.jar', 'build-tools/35.0.0/aapt',
                 'system-images/android-35/default/x86_64/package.xml']:
        if not (path / item).is_file():
            fail(f'Missing SDK prerequisite {path / item}. Use the existing complete Ember SDK; setup does not download packages.')
    return path


def properties(path):
    return {key.strip(): value.strip() for line in path.read_text().splitlines()
            if '=' in line and not line.lstrip().startswith('#') for key, value in [line.split('=', 1)]}


def config():
    if not CONFIG.is_file():
        fail('Run ./scripts/ember-setup --sdk /path/to/existing/sdk in this checkout first.')
    c = json.loads(CONFIG.read_text())
    if c['root'] != str(ROOT) or c['avd_home'] != str(LOCAL / 'avd'):
        fail('Checkout moved or configuration belongs to another checkout. Run ember-setup again.')
    validate_sdk(c['sdk'])
    if not Path(c['adb']).is_file():
        fail('Configured adb is missing; install Android platform tools and rerun ember-setup.')
    avd = Path(c['avd_home']) / (c['name'] + '.avd')
    if not (avd / 'config.ini').is_file():
        fail('Selected checkout-local AVD is missing. Run ./scripts/ember-setup again.')
    ini = Path(c['avd_home']) / (c['name'] + '.ini')
    if not ini.is_file() or properties(ini).get('path') != str(avd):
        fail('AVD definition points outside this checkout. Inspect its ini file; no foreign AVD is adopted.')
    image = properties(avd / 'config.ini').get('image.sysdir.1', '')
    if not image or (Path(c['sdk']) / image).resolve() != Path(c['sdk']) / 'system-images/android-35/default/x86_64':
        fail('AVD system-image path does not match the configured SDK. Inspect its config.ini.')
    return c


def environment(c):
    return dict(os.environ, ANDROID_HOME=c['sdk'], ANDROID_SDK_ROOT=c['sdk'],
                ANDROID_AVD_HOME=c['avd_home'], ANDROID_EMULATOR_HOME=str(LOCAL / 'emulator-home'))


def setup(explicit=None):
    previous = json.loads(CONFIG.read_text()) if CONFIG.exists() else {}
    properties = ROOT / 'local.properties'
    sdk_property = next((s.partition('=')[2].strip() for s in properties.read_text().splitlines()
                         if s.startswith('sdk.dir=')), '') if properties.exists() else ''
    sdk = validate_sdk(explicit or previous.get('sdk') or sdk_property or common().parent / '.tooling/android-sdk')
    adb = shutil.which('adb')
    if not adb:
        fail('adb is missing from PATH. Install Android platform tools before setup.')
    if not Path('/usr/lib/jvm/java-17-openjdk/bin/java').is_file():
        fail('Java17 is missing at /usr/lib/jvm/java-17-openjdk; install it before setup.')
    c = dict(root=str(ROOT), sdk=str(sdk), adb=str(Path(adb).resolve()), avd_home=str(LOCAL / 'avd'),
             name='Ember_Pixel_5_API_35_' + hashlib.sha256(str(ROOT).encode()).hexdigest()[:10])
    Path(c['avd_home']).mkdir(parents=True, exist_ok=True)
    (LOCAL / 'emulator-home').mkdir(exist_ok=True)
    if not (Path(c['avd_home']) / (c['name'] + '.avd')).exists():
        run([sdk / 'cmdline-tools/19.0/bin/avdmanager', 'create', 'avd', '-n', c['name'], '-k', IMAGE, '-d', 'pixel_5'],
            input='no\n', text=True, env=environment(c))
    old = properties.read_text().splitlines() if properties.exists() else []
    properties.write_text('\n'.join(s for s in old if not s.startswith('sdk.dir=')) + f'\nsdk.dir={sdk}\n')
    temporary = CONFIG.with_suffix('.tmp')
    temporary.write_text(json.dumps(c, indent=2) + '\n')
    temporary.replace(CONFIG)
    print(json.dumps(config(), indent=2))


def ticks(pid):
    try:
        return Path(f'/proc/{pid}/stat').read_text().rsplit(')', 1)[1].split()[19]
    except (FileNotFoundError, ProcessLookupError):
        return None


def lock(path, blocking=True):
    f = path.open('a+')
    try:
        fcntl.flock(f, fcntl.LOCK_EX | (0 if blocking else fcntl.LOCK_NB))
    except BlockingIOError:
        f.close()
        fail('Another Ember checkout owns the emulator. Ask its owner to stop it; no takeover is performed.')
    return f


def adb(c, *args, transport=None):
    target = ['-t', str(transport)] if transport else ['-s', SERIAL]
    try:
        return subprocess.check_output([c['adb'], *target, *args], text=True, stderr=subprocess.PIPE, timeout=20).strip()
    except subprocess.CalledProcessError as error:
        print(f'ADB {target} {args} failed ({error.returncode}): {error.stderr.strip()}', file=sys.stderr)
        raise


def require_owner(c, lease, transport=None):
    if lease.get('root') != str(ROOT) or lease.get('avd_home') != c['avd_home'] or lease.get('name') != c['name']:
        fail('Emulator belongs to a different checkout. Use that checkout to stop it.')
    local_token = LOCAL / 'emulator-token'
    if not local_token.is_file() or local_token.read_text() != lease['token']:
        fail('This checkout does not hold the emulator session token.')
    if ticks(lease['pid']) != lease['ticks'] or ticks(lease['child']) != lease['child_ticks']:
        fail('Emulator ownership is stale; no adb mutation performed. Stop/restart through its owning checkout.')
    name = adb(c, 'emu', 'avd', 'name', transport=transport).splitlines()[0]
    if name != c['name'] or not lease.get('ready') or adb(c, 'shell', 'getprop', OWNER_PROPERTY, transport=transport) != lease['token']:
        fail('Unexpected emulator target/session. No install, launch or stop performed.')


def transport_id(c):
    rows = [line.split() for line in adb(c, 'devices', '-l').splitlines()]
    selected = [row for row in rows if row and row[0] == SERIAL]
    if len(selected) != 1 or len(selected[0]) < 2 or selected[0][1] != 'device':
        fail(f'{SERIAL} is missing, offline or ambiguous; no adb mutation performed.')
    ids = [field.partition(':')[2] for field in selected[0][2:] if field.startswith('transport_id:')]
    if len(ids) != 1 or not ids[0].isdecimal() or int(ids[0]) <= 0:
        fail(f'{SERIAL} has no unique valid ADB transport ID; no adb mutation performed.')
    return int(ids[0])


def guarded_shell(c, transport, token, command, stdin=None):
    guard = f'[ "$(getprop {OWNER_PROPERTY})" = {shlex.quote(token)} ] || {{ echo "Unexpected emulator session" >&2; exit 126; }}; '
    run([c['adb'], '-t', str(transport), 'shell', '-T', guard + command], stdin=stdin)


def other_emulator():
    for entry in Path('/proc').iterdir():
        if not entry.name.isdigit():
            continue
        try:
            if entry.stat().st_uid != os.getuid():
                continue
            args = (entry / 'cmdline').read_bytes().split(b'\0')
            if args and b'/emulator/qemu/' in args[0] and b'-avd' in args:
                return entry.name
        except (OSError, ProcessLookupError):
            continue
    return None


def start(c):
    g = common()
    with lock(g / 'ember-emulator.lock', False):
        if other_emulator():
            fail('Another Android emulator is running. Its owner must finish it first; it will not be adopted or stopped.')
        if int(next(s.split()[1] for s in Path('/proc/meminfo').read_text().splitlines() if s.startswith('MemAvailable:'))) < 3145728:
            fail('At least3GiB available RAM required. Finish Studio indexing/Gradle work first; no emulator was booted.')
        with lock(g / 'ember-emulator-control.lock'):
            with socket.socket() as probe:
                if probe.connect_ex(('127.0.0.1', 5580)) == 0:
                    fail('Port5580 is already occupied. No emulator is adopted or stopped.')
            with socket.socket() as probe:
                if probe.connect_ex(('127.0.0.1', 5581)) == 0:
                    fail('Port5581 is already occupied. No emulator is adopted or stopped.')
            token = uuid.uuid4().hex
            # init imports androidboot.* as read-only ro.boot.*; qemu-props cannot
            # set arbitrary vendor.qemu.* names under this API35 image's SELinux policy.
            proc = subprocess.Popen([c['sdk'] + '/emulator/emulator', '-avd', c['name'], '-port', '5580', '-memory', '2560',
                                     '-append-userspace-opt', 'androidboot.ember.owner=' + token, '-cores', '2', '-gpu', 'software', '-no-snapshot', '-no-boot-anim'], env=environment(c))
            lease = dict(root=str(ROOT), avd_home=c['avd_home'], name=c['name'], token=token,
                         pid=os.getpid(), ticks=ticks(os.getpid()), child=proc.pid, child_ticks=ticks(proc.pid), ready=False)
            (g / 'ember-emulator.json').write_text(json.dumps(lease))
            (LOCAL / 'emulator-token').write_text(token)
        try:
            deadline = time.monotonic() + 300
            while proc.poll() is None and time.monotonic() < deadline:
                try:
                    if adb(c, 'shell', 'getprop', 'sys.boot_completed') == '1':
                        with lock(g / 'ember-emulator-control.lock'):
                            if adb(c, 'emu', 'avd', 'name').splitlines()[0] != c['name']:
                                fail('Unexpected emulator appeared during boot.')
                            owner = adb(c, 'shell', 'getprop', OWNER_PROPERTY)
                            if owner != token:
                                fail(f'Unable to establish emulator session ownership: {SERIAL}/{c["name"]} '
                                     f'{OWNER_PROPERTY}: expected launch nonce ({len(token)} characters), observed {owner!r}.')
                            lease['ready'] = True
                            (g / 'ember-emulator.json').write_text(json.dumps(lease))
                        print('Boot verified; checkout-owned emulator ready.', flush=True)
                        break
                except subprocess.CalledProcessError:
                    pass  # ADB may be unavailable while this newly started process boots.
                time.sleep(2)
            if not lease['ready']:
                fail('Emulator did not boot within300s. Inspect its startup log; no successful boot claimed.')
            if proc.wait() not in (0, -signal.SIGTERM):
                fail('Emulator exited unsuccessfully. Inspect its startup log.')
        finally:
            if proc.poll() is None:
                proc.terminate()
                proc.wait(timeout=30)
            with lock(g / 'ember-emulator-control.lock'):
                (g / 'ember-emulator.json').unlink(missing_ok=True)
                (LOCAL / 'emulator-token').unlink(missing_ok=True)


def main():
    args = sys.argv[1:]
    command = args.pop(0) if args else 'check'
    if command == 'setup':
        if args and (len(args) != 2 or args[0] != '--sdk'):
            fail('Usage: ember-setup [--sdk /existing/sdk]')
        with lock(common() / 'ember-emulator.lock', False), lock(common() / 'ember-emulator-control.lock'):
            setup(args[1] if args else None)
        return
    c = config()
    if command == 'sdk':
        print(c['sdk'])
    elif command == 'check':
        print(json.dumps(c, indent=2), flush=True)
        run([c['sdk'] + '/emulator/emulator', '-accel-check'], env=environment(c))
    elif command == 'start':
        def interrupted(signum, frame):
            raise KeyboardInterrupt
        signal.signal(signal.SIGTERM, interrupted)
        start(c)
    elif command in ('install', 'launch', 'stop'):
        with lock(common() / 'ember-emulator-control.lock'):
            path = common() / 'ember-emulator.json'
            if not path.exists():
                fail('No managed emulator session. Run ember-emulator start from this checkout; existing devices are never adopted.')
            lease = json.loads(path.read_text())
            # Pin one ADB transport; the guest-side guard also rejects ID reuse after a server restart.
            transport = transport_id(c)
            require_owner(c, lease, transport)
            if command == 'stop':
                # pidfd cannot be redirected to a replacement process if the original PID exits/recycles.
                with os.fdopen(os.pidfd_open(lease['child']), 'rb') as handle:
                    if ticks(lease['child']) != lease['child_ticks']:
                        fail('Emulator process changed before stop; no signal sent.')
                    signal.pidfd_send_signal(handle.fileno(), signal.SIGTERM)
                print('Owned emulator process signalled.')
            else:
                # Check and mutate within one guest shell connection, never two serial resolutions.
                if command == 'install':
                    apk = ROOT / 'app/build/outputs/apk/debug/app-debug.apk'
                    if not apk.exists():
                        fail('Build this worktree first: ./gradlew assembleDebug --offline --no-daemon --max-workers=1')
                    with apk.open('rb') as stream:
                        guarded_shell(c, transport, lease['token'], f'cmd package install -r -S {apk.stat().st_size}', stdin=stream)
                else:
                    guarded_shell(c, transport, lease['token'], 'am start -n dev.toghrul.ember/.MainActivity')

    else:
        fail('Usage: ember-emulator {check|start|install|launch|stop}')


def cli():
    try:
        main()
    except KeyboardInterrupt:
        print('Ember: managed emulator stopped.', file=sys.stderr)
        sys.exit(130)
    except subprocess.CalledProcessError as e:
        print(f'Ember: {e}', file=sys.stderr)
        sys.exit(e.returncode)
    except (RuntimeError, subprocess.TimeoutExpired, OSError, ValueError) as e:
        print(f'Ember: {e}', file=sys.stderr)
        sys.exit(1)


if __name__ == '__main__':
    cli()
