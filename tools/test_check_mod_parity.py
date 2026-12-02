import shutil
import tempfile
import unittest
import zipfile
from pathlib import Path
from check_mod_parity import compare, META


class ParityTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.c, self.s = (Path(self.tmp.name) / p for p in ('client', 'server'))
        self.c.mkdir(); self.s.mkdir()
        self.jar(self.c, 'base.jar', ['cyberspace'])
        shutil.copyfile(self.c / 'base.jar', self.s / 'base.jar')

    def jar(self, side, name, ids, payload='one'):
        with zipfile.ZipFile(side / name, 'w') as z:
            z.writestr(META, ''.join(f'[[mods]]\nmodId="{i}"\n' for i in ids))
            z.writestr('payload.txt', payload)

    def result(self, **kw):
        return compare(self.c, self.s, **kw)

    def test_identical_renamed(self):
        (self.s / 'base.jar').rename(self.s / 'renamed.jar')
        self.assertTrue(self.result()['ok'])

    def test_binary_mismatch(self):
        self.jar(self.s, 'base.jar', ['cyberspace'], 'two')
        self.assertFalse(self.result()['ok'])

    def test_missing(self):
        self.jar(self.c, 'external.jar', ['external'])
        self.assertIn('external: missing on server', self.result()['errors'])

    def test_duplicate(self):
        shutil.copyfile(self.c / 'base.jar', self.c / 'copy.jar')
        self.assertFalse(self.result()['ok'])

    def test_corrupt(self):
        (self.s / 'bad.jar').write_text('bad')
        self.assertFalse(self.result()['ok'])

    def test_client_exception(self):
        self.jar(self.c, 'ui.jar', ['client_ui'])
        self.assertTrue(self.result(client_only=['client_ui'])['ok'])

    def test_server_exception(self):
        self.jar(self.s, 'admin.jar', ['admin_tools'])
        self.assertTrue(self.result(server_only=['admin_tools'])['ok'])

    def test_exception_cannot_hide_shared_mismatch(self):
        self.jar(self.s, 'base.jar', ['cyberspace'], 'two')
        self.assertFalse(self.result(client_only=['cyberspace'])['ok'])

    def test_unused_exception(self):
        self.assertFalse(self.result(client_only=['not_installed'])['ok'])

    def test_mixed_jar(self):
        self.jar(self.c, 'mix.jar', ['client_ui', 'external'])
        self.assertFalse(self.result(client_only=['client_ui'])['ok'])

    def test_multi_id_shared(self):
        self.jar(self.c, 'multi.jar', ['external', 'extra_api'])
        shutil.copyfile(self.c / 'multi.jar', self.s / 'multi.jar')
        self.assertEqual(len(self.result()['shared']), 3)

    def test_missing_metadata(self):
        with zipfile.ZipFile(self.c / 'unknown.jar', 'w') as z:
            z.writestr('fabric.mod.json', '{}')
        self.assertFalse(self.result()['ok'])

    def test_required_mod_missing_from_both(self):
        self.assertFalse(self.result(required=["tacz"])["ok"])

    def test_required_verified(self):
        self.assertTrue(self.result(required=["cyberspace"])["ok"])

    def test_empty_directories(self):
        (self.c / 'base.jar').unlink(); (self.s / 'base.jar').unlink()
        self.assertFalse(self.result()['ok'])

    def test_invalid_directory(self):
        self.assertFalse(compare(self.c / 'missing', self.s)['ok'])


if __name__ == '__main__':
    unittest.main()
