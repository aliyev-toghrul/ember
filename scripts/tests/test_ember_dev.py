import importlib.util
import io
import json
from pathlib import Path
import tempfile
import os
import subprocess
import unittest
from unittest.mock import Mock, patch

spec = importlib.util.spec_from_file_location('ember_dev', Path(__file__).parents[1] / 'ember-dev.py')
dev = importlib.util.module_from_spec(spec)
spec.loader.exec_module(dev)


class OwnershipTests(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.c = dict(root=str(self.root), avd_home=str(self.root/'avd'), name='same-avd')
        self.lease = dict(self.c, token='session-one', pid=1, ticks='10', child=2, child_ticks='20', ready=True)
        (self.root/'emulator-token').write_text('session-one')
        self.addCleanup(patch.stopall)
        patch.object(dev, 'ROOT', self.root).start()
        patch.object(dev, 'LOCAL', self.root).start()

    def test_another_checkout_with_same_name_and_port_cannot_mutate(self):
        with patch.object(dev, 'adb') as adb:
            foreign = dict(self.lease, root=str(self.root/'other'))
            with self.assertRaisesRegex(RuntimeError, 'different checkout'):
                dev.require_owner(self.c, foreign)
            adb.assert_not_called()

    def test_pid_reuse_or_stale_supervisor_rejects_before_adb(self):
        with patch.object(dev, 'ticks', return_value='new-process'), patch.object(dev, 'adb') as adb:
            with self.assertRaisesRegex(RuntimeError, 'stale'):
                dev.require_owner(self.c, self.lease)
            adb.assert_not_called()

    def test_new_guest_on_same_port_with_wrong_nonce_is_rejected(self):
        with patch.object(dev, 'ticks', side_effect=['10','20']), patch.object(dev, 'adb', side_effect=['same-avd','unexpected-session']):
            with self.assertRaisesRegex(RuntimeError, 'Unexpected emulator'):
                dev.require_owner(self.c, self.lease)

    def test_exact_owner_and_boot_nonce_are_required(self):
        with patch.object(dev, 'ticks', side_effect=['10','20']), patch.object(dev, 'adb', side_effect=['same-avd','session-one']) as adb:
            dev.require_owner(self.c, self.lease)
            self.assertEqual(('shell', 'getprop', 'ro.boot.ember.owner'), adb.call_args.args[1:])
        (self.root/'emulator-token').write_text('different')
        with patch.object(dev, 'adb') as adb:
            with self.assertRaisesRegex(RuntimeError, 'session token'):
                dev.require_owner(self.c, self.lease)
            adb.assert_not_called()

    def test_transport_replacement_is_rejected_inside_mutation_connection(self):
        adb = self.root/'adb'
        adb.write_text('#!/bin/sh\n[ "$1" = -t ] && [ "$2" = 77 ] && [ "$3" = shell ] && [ "$4" = -T ] || exit 99\nexec /bin/sh -c "$5"\n')
        adb.chmod(0o755)
        getter = self.root/'getprop'
        getter.write_text('#!/bin/sh\n[ "$1" = ro.boot.ember.owner ] || exit 2\nprintf %s "$GUEST_TOKEN"\n')
        getter.chmod(0o755)
        marker = self.root/'mutated'
        command = f'touch {marker}'
        env = dict(os.environ, PATH=str(self.root)+':'+os.environ['PATH'], GUEST_TOKEN='replacement-guest')
        with patch.dict(os.environ, env):
            with self.assertRaises(subprocess.CalledProcessError) as result:
                dev.guarded_shell({'adb': str(adb)}, 77, 'original-guest', command)
            self.assertEqual(126, result.exception.returncode)
            self.assertFalse(marker.exists())
            os.environ['GUEST_TOKEN'] = 'original-guest'
            dev.guarded_shell({'adb': str(adb)}, 77, 'original-guest', command)
            self.assertTrue(marker.exists())

    def test_serialization_lock_rejects_second_starter(self):
        path = self.root/'session.lock'
        with dev.lock(path):
            with self.assertRaisesRegex(RuntimeError, 'Another Ember checkout'):
                dev.lock(path, False)
        with dev.lock(path, False):
            pass

    def test_emulator_rewritten_ini_whitespace_remains_valid(self):
        ini = self.root/'config.ini'
        ini.write_text('image.sysdir.1 = system-images/android-35/default/x86_64/\n  # ignored=x\n')
        self.assertEqual({'image.sysdir.1': 'system-images/android-35/default/x86_64/'}, dev.properties(ini))

    def test_launch_nonce_reaches_the_same_read_only_boot_property_we_verify(self):
        c = dict(self.c, sdk='/sdk')
        process = Mock(pid=123)
        process.poll.side_effect = [None, 0]
        process.wait.return_value = 0
        with patch.object(dev, 'common', return_value=self.root), \
             patch.object(Path, 'read_text', return_value='MemAvailable: 4194304 kB\n'), \
             patch.object(dev, 'other_emulator', return_value=None), \
             patch.object(dev.socket, 'socket') as sock, \
             patch.object(dev.subprocess, 'Popen', return_value=process) as launch, \
             patch.object(dev, 'ticks', return_value='10'), \
             patch.object(dev.uuid, 'uuid4', return_value=Mock(hex='launch-nonce')), \
             patch.object(dev, 'adb', side_effect=['1', c['name'], 'launch-nonce']) as adb:
            sock.return_value.__enter__.return_value.connect_ex.return_value = 1
            dev.start(c)
        args = launch.call_args.args[0]
        self.assertIn('-append-userspace-opt', args)
        self.assertIn('androidboot.ember.owner=launch-nonce', args)
        self.assertNotIn('-prop', args)
        self.assertEqual(('shell', 'getprop', 'ro.boot.ember.owner'), adb.call_args.args[1:])

    def test_adb_error_preserves_stderr_for_diagnosis(self):
        fake_adb = self.root/'failed-adb'
        fake_adb.write_text('#!/bin/sh\necho "transport unavailable" >&2\nexit 1\n')
        fake_adb.chmod(0o755)
        output = io.StringIO()
        with patch('sys.stderr', output), self.assertRaises(subprocess.CalledProcessError):
            dev.adb({'adb': str(fake_adb)}, 'shell', 'getprop', 'sys.boot_completed')
        self.assertIn('transport unavailable', output.getvalue())

    def test_streamed_install_uses_supported_stdin_syntax_and_owned_transport(self):
        apk = self.root/'app/build/outputs/apk/debug/app-debug.apk'
        apk.parent.mkdir(parents=True)
        apk.write_bytes(b'APK')
        (self.root/'ember-emulator.json').write_text(json.dumps(self.lease))
        with patch.object(dev, 'common', return_value=self.root), \
             patch.object(dev, 'config', return_value=self.c), \
             patch.object(dev, 'transport_id', return_value=77), \
             patch.object(dev, 'require_owner') as owner, \
             patch.object(dev, 'guarded_shell') as mutate, \
             patch.object(dev.sys, 'argv', ['ember-emulator', 'install']):
            dev.main()
        owner.assert_called_once_with(self.c, self.lease, 77)
        self.assertEqual((self.c, 77, 'session-one', 'cmd package install -r -S 3'), mutate.call_args.args)
        self.assertEqual(str(apk), mutate.call_args.kwargs['stdin'].name)

    def test_cli_preserves_failed_install_exit_code(self):
        error = subprocess.CalledProcessError(37, ['adb', '-t', '77', 'shell', '-T', 'guarded install'])
        with patch.object(dev, 'main', side_effect=error), patch('sys.stderr', io.StringIO()) as stderr:
            with self.assertRaises(SystemExit) as result:
                dev.cli()
        self.assertEqual(37, result.exception.code)
        self.assertIn('exit status 37', stderr.getvalue())

    def test_transport_listing_selects_only_the_configured_serial(self):
        listing = ('List of devices attached\nphone device transport_id:1\n'
                   'emulator-5580 device product:example transport_id:77\n'
                   'emulator-5554 device transport_id:2\n')
        with patch.object(dev, 'adb', return_value=listing) as adb:
            self.assertEqual(77, dev.transport_id(self.c))
        adb.assert_called_once_with(self.c, 'devices', '-l')

    def test_missing_offline_or_ambiguous_transport_is_rejected(self):
        for listing in ['phone device transport_id:1', 'emulator-5580 offline transport_id:77',
                        'emulator-5580 device', 'emulator-5580 device transport_id:x',
                        'emulator-5580 device transport_id:0',
                        'emulator-5580 device transport_id:7 transport_id:8',
                        'emulator-5580 device transport_id:7\nemulator-5580 device transport_id:8']:
            with self.subTest(listing=listing), patch.object(dev, 'adb', return_value=listing):
                with self.assertRaisesRegex(RuntimeError, 'no adb mutation'):
                    dev.transport_id(self.c)

    def test_missing_setup_and_sdk_are_actionable(self):
        with patch.object(dev, 'CONFIG', self.root/'absent.json'):
            with self.assertRaisesRegex(RuntimeError, 'ember-setup'):
                dev.config()
        with self.assertRaisesRegex(RuntimeError, 'Missing SDK prerequisite'):
            dev.validate_sdk(self.root/'empty-sdk')


if __name__ == '__main__':
    unittest.main()
