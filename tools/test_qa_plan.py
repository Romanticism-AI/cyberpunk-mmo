import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from qa_plan import classify, plan


class ScopeTests(unittest.TestCase):
    def test_docs_only(self):
        self.assertEqual(classify(['README.md', 'docs/a.md', 'evidence/a.txt'], set()), 'none')

    def test_core_test(self):
        p = 'src/test/java/dev/example/RulesTest.java'
        self.assertEqual(classify([p], {p}), 'core')
        self.assertEqual(classify([p], set()), 'headless')

    def test_runtime_even_pure_source(self):
        p = 'src/main/java/dev/example/Rules.java'
        self.assertEqual(classify([p], {p}), 'baseline')

    def test_integration_paths(self):
        for p in ('build.gradle', 'modpack/a.json', 'world/map.txt', 'src/main/resources/a.png', 'src/main/java/dev/example/client/Screen.java', 'src/main/java/dev/example/TaczBridge.java', 'src/main/java/dev/example/EquipmentService.java', '.github/workflows/a.yml', 'unknown'):
            with self.subTest(path=p):
                self.assertEqual(classify(['docs/a.md', p], set()), 'headless')

    def test_mixed_picks_strongest(self):
        self.assertEqual(classify(['src/main/java/A.java', 'build.gradle'], set()), 'headless')

    def test_git_diff_detects_deletion(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            def run(*args):
                return subprocess.check_output(['git', *args], cwd=root, stderr=subprocess.DEVNULL).decode().strip()
            run('init', '-q')
            run('config', 'user.email', 'test@example.invalid')
            run('config', 'user.name', 'Test')
            (root / 'tools').mkdir()
            (root / 'tools/core-test-manifest.json').write_text(json.dumps({'sources': []}))
            (root / 'build.gradle').write_text('fixture')
            run('add', '.')
            run('commit', '-qm', 'first')
            base = run('rev-parse', 'HEAD')
            self.assertEqual(plan(root, None)['scope'], 'baseline')
            run('rm', 'build.gradle')
            run('commit', '-qm', 'delete')
            self.assertEqual(plan(root, base)['scope'], 'headless')
            self.assertEqual(plan(root, run('rev-parse', 'HEAD'))['scope'], 'none')


if __name__ == '__main__':
    unittest.main()
