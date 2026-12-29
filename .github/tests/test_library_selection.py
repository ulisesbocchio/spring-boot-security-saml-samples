"""Exercise the actual workflow shell with a fake git, without network access."""

import os
from pathlib import Path
import re
import subprocess
import tempfile
import textwrap
import unittest


WORKFLOW = Path(__file__).resolve().parents[1] / "workflows" / "test.yml"
SHA = "a" * 40
MASTER_SHA = "b" * 40


class LibrarySelectionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        section = re.search(
            r"      - name: Select spring-boot-security-saml commit\n(.*?)(?=\n      - name:)",
            WORKFLOW.read_text(),
            re.DOTALL,
        ).group(1)
        cls.script = textwrap.dedent(section.split("        run: |\n", 1)[1])

    def select(self, branch, status=0, sha=SHA, ref=None, pinned_version="2.0.0", master_status=0):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            pom = root / "pom.xml"
            pom.write_text(f"<spring.boot.security.saml.version>{pinned_version}</spring.boot.security.saml.version>\n")
            git = root / "git"
            git.write_text(
                "#!/bin/bash\n"
                '[ "$1" = "ls-remote" ] || exit 99\n'
                'if [ "$5" = "refs/heads/$BRANCH" ]; then\n'
                '  if [ "$FAKE_STATUS" = 0 ]; then\n'
                '    printf "%s\\t%s\\n" "$FAKE_SHA" "$FAKE_REF"\n'
                "  fi\n"
                '  exit "$FAKE_STATUS"\n'
                'elif [ "$5" = "refs/heads/master" ]; then\n'
                '  if [ "$FAKE_MASTER_STATUS" = 0 ]; then\n'
                '    printf "%s\\trefs/heads/master\\n" "$FAKE_MASTER_SHA"\n'
                "  fi\n"
                '  exit "$FAKE_MASTER_STATUS"\n'
                "fi\n"
                "exit 99\n"
            )
            git.chmod(0o700)
            output = root / "output"
            env = {
                **os.environ,
                "PATH": str(root) + os.pathsep + os.environ["PATH"],
                "BRANCH": branch,
                "PINNED_POM": str(pom),
                "GITHUB_OUTPUT": str(output),
                "FAKE_STATUS": str(status),
                "FAKE_SHA": sha,
                "FAKE_REF": ref if ref is not None else "refs/heads/" + branch,
                "FAKE_MASTER_STATUS": str(master_status),
                "FAKE_MASTER_SHA": MASTER_SHA,
            }
            result = subprocess.run(
                ["bash", "-e", "-o", "pipefail", "-c", self.script],
                env=env, capture_output=True, text=True, timeout=5,
            )
            return result, output.read_text() if output.exists() else ""

    def test_master_builds_library_master_by_commit(self):
        result, output = self.select("master")
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(output, "ref=" + SHA + "\n")
        self.assertIn("Selected library branch master", result.stdout)

    def test_matching_feature_branch_is_pinned_to_commit(self):
        result, output = self.select("feat/v2-foundation")
        self.assertEqual(result.returncode, 0)
        self.assertEqual(output, "ref=" + SHA + "\n")

    def test_missing_feature_branch_falls_back_to_release(self):
        result, output = self.select("feature-without-library-branch", status=2, pinned_version="2.0.0")
        self.assertEqual(result.returncode, 0)
        self.assertEqual(output, "")
        self.assertIn("using the release pinned in pom.xml", result.stdout)

    def test_missing_feature_branch_with_snapshot_pom_falls_back_to_library_master(self):
        result, output = self.select("feature-without-library-branch", status=2, pinned_version="2.0.0-SNAPSHOT")
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(output, "ref=" + MASTER_SHA + "\n")
        self.assertIn("falling back to library master", result.stdout)

    def test_missing_master_is_an_error(self):
        result, output = self.select("master", status=2)
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(output, "")

    def test_transport_failure_does_not_silently_fall_back(self):
        result, output = self.select("feature", status=128)
        self.assertEqual(result.returncode, 128)
        self.assertEqual(output, "")

    def test_invalid_commit_is_rejected(self):
        result, output = self.select("feature", sha="not-a-commit")
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(output, "")

    def test_unexpected_ref_is_rejected(self):
        result, output = self.select("feature", ref="refs/heads/different")
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(output, "")


if __name__ == "__main__":
    unittest.main()
