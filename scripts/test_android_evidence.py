import hashlib
import importlib.util
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch


class AndroidEvidenceTest(unittest.TestCase):
    def setUp(self):
        spec = importlib.util.spec_from_file_location(
            "android_evidence_tested", Path(__file__).with_name("verify-android.py")
        )
        self.driver = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(self.driver)
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.driver.ROOT = self.root
        self.folder = self.root / "app/build/verification/cloud-api26"
        self.folder.mkdir(parents=True)
        for relative in (
            "app/build/outputs/apk/debug/app-debug.apk",
            "app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk",
        ):
            path = self.root / relative
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(b"offline test artifact")
        self.current_hash = hashlib.sha256(b"offline test artifact").hexdigest()

    def previous(self, old_hash):
        metadata = json.dumps({"apk_sha256": old_hash, "tests": 24})
        (self.folder / "artifact.json").write_text(metadata, encoding="utf-8")
        (self.folder / "instrumentation.txt").write_text("OK (24 tests)", encoding="utf-8")
        return metadata

    def fail_run(self):
        return patch.object(
            self.driver.subprocess, "run",
            side_effect=subprocess.CalledProcessError(1, ["offline fake instrumentation"]),
        )

    def test_failed_new_apk_run_archives_success_and_removes_stale_pointer(self):
        old_hash = "a" * 64
        previous = self.previous(old_hash)
        with patch.object(self.driver.subprocess, "check_output", return_value="26\n"), self.fail_run():
            with self.assertRaises(subprocess.CalledProcessError):
                self.driver.main("emulator-5556")
        archive = self.root / f"app/build/verification/cloud-{old_hash[:12]}-api26"
        self.assertEqual(previous, (archive / "artifact.json").read_text(encoding="utf-8"))
        self.assertEqual("OK (24 tests)", (archive / "instrumentation.txt").read_text())
        self.assertFalse((self.folder / "artifact.json").exists())

    def test_same_apk_rerun_preserves_previous_success_before_failure(self):
        previous = self.previous(self.current_hash)
        with patch.object(self.driver.subprocess, "check_output", return_value="26\n"), self.fail_run():
            with self.assertRaises(subprocess.CalledProcessError):
                self.driver.main("emulator-5556")
        base = self.root / f"app/build/verification/cloud-{self.current_hash[:12]}-api26/runs"
        archives = list(base.iterdir())
        self.assertEqual(1, len(archives))
        self.assertEqual(previous, (archives[0] / "artifact.json").read_text(encoding="utf-8"))
        self.assertFalse((self.folder / "artifact.json").exists())

    def test_conflicting_history_is_never_overwritten_or_run(self):
        old_hash = "a" * 64
        previous = self.previous(old_hash)
        archive = self.root / f"app/build/verification/cloud-{old_hash[:12]}-api26"
        archive.mkdir()
        (archive / "artifact.json").write_text("different historical evidence")
        with patch.object(self.driver.subprocess, "check_output", return_value="26\n"), \
                patch.object(self.driver.subprocess, "run") as run:
            with self.assertRaisesRegex(RuntimeError, "Conflicting historical evidence"):
                self.driver.main("emulator-5556")
        run.assert_not_called()
        self.assertEqual("different historical evidence", (archive / "artifact.json").read_text())
        self.assertEqual(previous, (self.folder / "artifact.json").read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
