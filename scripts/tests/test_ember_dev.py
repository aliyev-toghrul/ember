import importlib.util
import json
from pathlib import Path
import tempfile
import os
import subprocess
import unittest
from unittest.mock import patch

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
        with patch.object(dev, 'ticks', side_effect=['10','20']), patch.object(dev, 'adb', side_effect=['same-avd','session-one']):
            dev.require_owner(self.c, self.lease)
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
        getter.write_text('#!/bin/sh\nprintf %s "$GUEST_TOKEN"\n')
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

    def test_missing_setup_and_sdk_are_actionable(self):
        with patch.object(dev, 'CONFIG', self.root/'absent.json'):
            with self.assertRaisesRegex(RuntimeError, 'ember-setup'):
                dev.config()
        with self.assertRaisesRegex(RuntimeError, 'Missing SDK prerequisite'):
            dev.validate_sdk(self.root/'empty-sdk')


if __name__ == '__main__':
    unittest.main()
