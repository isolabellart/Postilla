"""Offline regression tests. No credentials, Android tools, network or publishing."""
import importlib.util
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

spec = importlib.util.spec_from_file_location("candidate", Path(__file__).with_name("verify-candidate.py"))
ci = importlib.util.module_from_spec(spec)
spec.loader.exec_module(ci)


class CandidateTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root = Path(self.tmp.name)
        self.repo = "owner/repo"
        self.branch = "release/postilla-v2.5.1"
        self.sha = "a" * 40
        self.run = dict(path=".github/workflows/postilla-release.yml", event="workflow_dispatch",
                        conclusion="success", status="completed", run_attempt=1, head_sha=self.sha,
                        head_branch=self.branch, head_repository=dict(full_name=self.repo))
        self.last = dict(tag_name="v2.5.0", body="Version: 2.5.0 (265)", published_at="2026-12-29",
                         draft=False, prerelease=False)

    def test_source(self):
        ci.eligible(self.run, self.sha, self.branch, self.repo)
        for k, v in dict(path="other", event="pull_request", conclusion="failure",
                         run_attempt=2, head_sha="different", head_branch="main",
                         head_repository=dict(full_name="elsewhere")).items():
            with self.subTest(field=k), self.assertRaises(ValueError):
                ci.eligible({**self.run, k: v}, self.sha, self.branch, self.repo)

    def test_update(self):
        ci.check_versions("v2.5.1", 267, [self.last])
        for tag, code in [("v2.5.0", 267), ("v2.0.62", 266), ("v2.5.1", 265)]:
            with self.assertRaises(ValueError):
                ci.check_versions(tag, code, [self.last])

    def test_promote_identical_bytes(self):
        self.simulate()

    def test_mismatch(self):
        for problem in ("digest", "apk", "codeql", "mapping", "source", "expired", "extra", "ref"):
            with self.subTest(problem=problem), self.assertRaises(ValueError):
                self.simulate(problem)

    def simulate(self, problem=None):
        folder = self.root / str(problem)
        folder.mkdir()
        apk = folder / "app-release.apk"
        mapping = folder / "mapping.cms"
        apk.write_bytes(b"test application")
        mapping.write_bytes(b"test binary")
        expected = ci.digest(apk)
        fields = dict(variant="release", commit=self.sha, run=42, attempt=1, apk_sha256=expected,
                      mapping_retained="encrypted", mapping_sha256="f" * 64,
                      r8_map_id="e" * 64, encrypted_mapping_sha256=ci.digest(mapping))
        provenance = folder / "provenance.txt"
        provenance.write_text("".join(f"{k}={v}\n" for k, v in fields.items()))
        if problem == "mapping":
            mapping.write_bytes(b"wrong mapping")
        if problem == "apk":
            apk.write_bytes(b"different build")
        archives = {}
        records = []
        for idx, (name, files) in enumerate([("postilla-candidate-v2.5.1", [apk]),
                                              ("postilla-release-r8-1", [mapping, provenance])]):
            dest = folder / (name + ".zip")
            with zipfile.ZipFile(dest, "w") as z:
                for file in files:
                    z.write(file, file.name)
                if problem == "extra":
                    z.writestr("unexpected", b"")
            archives[str(idx)] = dest.read_bytes()
            records.append(dict(id=idx, name=name, expired=problem == "expired",
                                digest="bad" if problem == "digest" else "sha256:" + ci.digest(dest)))

        def get(args):
            path = args[2]
            if "git/ref" in path:
                result = dict(object=dict(sha="stale" if problem == "ref" else self.sha))
            elif "releases?" in path:
                result = [[self.last]]
            elif "codeql.yml" in path:
                result = dict(workflow_runs=[] if problem == "codeql" else [self.run])
            elif path.endswith("/artifacts"):
                result = dict(artifacts=records)
            else:
                result = dict(self.run, head_sha="wrong") if problem == "source" else self.run
            return ci.json.dumps(result)

        def download(args, stdout, check):
            stdout.write(archives[args[2].split("/")[-2]])

        with patch.dict(os.environ, GITHUB_SHA=self.sha, GITHUB_REF_NAME=self.branch,
                        GITHUB_REPOSITORY=self.repo, TAG="v2.5.1", CODE="267", OPERATION="promote",
                        CANDIDATE_RUN="42", APPROVED_SHA=expected, RUNNER_TEMP=str(folder)), \
                patch.object(ci.subprocess, "check_output", get), patch.object(ci.subprocess, "run", download):
            ci.main()
        self.assertEqual((folder / "candidate" / apk.name).read_bytes(), apk.read_bytes())


if __name__ == "__main__":
    unittest.main()
