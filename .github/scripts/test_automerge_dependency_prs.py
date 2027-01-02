import unittest

from automerge_dependency_prs import (
    checks_passed,
    evaluate_pull_request,
    has_blocking_review,
    is_minor_or_patch_commits,
    parse_dependabot_updates,
    required_check_names,
)


def make_commit(message, author="dependabot[bot]", verified=True):
    return {
        "author": {"login": author} if author is not None else None,
        "commit": {
            "message": message,
            "verification": {"verified": verified},
        },
    }


def make_pr(
    number=41,
    state="open",
    draft=False,
    author="dependabot[bot]",
    base_ref="main",
    base_repo="tommysanterre/hyperbolic-chamber",
    head_repo="tommysanterre/hyperbolic-chamber",
    mergeable=True,
    mergeable_state="clean",
):
    return {
        "number": number,
        "state": state,
        "draft": draft,
        "user": {"login": author},
        "base": {"ref": base_ref, "repo": {"full_name": base_repo}},
        "head": {
            "ref": "dependabot/gradle/gradle-minor-and-patch-abc",
            "sha": "15e95ee39d57186684550ead511977d3ef0b462a",
            "repo": {"full_name": head_repo},
        },
        "mergeable": mergeable,
        "mergeable_state": mergeable_state,
    }


def make_check_run(name, status="completed", conclusion="success", app="github-actions", run_id=1):
    return {
        "id": run_id,
        "name": name,
        "status": status,
        "conclusion": conclusion,
        "app": {"slug": app},
    }


GROUPED_MINOR_PATCH_MESSAGE = """Bump the gradle-minor-and-patch group with 2 updates

Release notes separator:
---
Some changelog text

---
updated-dependencies:
- dependency-name: androidx.core:core-ktx
  dependency-version: 1.20.0
  dependency-type: direct:production
  update-type: version-update:semver-minor
  dependency-group: gradle-minor-and-patch
- dependency-name: com.google.devtools.ksp
  dependency-version: 2.3.16
  dependency-type: direct:production
  update-type: version-update:semver-patch
  dependency-group: gradle-minor-and-patch
...

Signed-off-by: dependabot[bot] <support@github.com>
"""

MAJOR_ACTION_MESSAGE = """Bump actions/configure-pages from 5 to 6

---
updated-dependencies:
- dependency-name: actions/configure-pages
  dependency-version: '6'
  dependency-type: direct:production
  update-type: version-update:semver-major
...

Signed-off-by: dependabot[bot] <support@github.com>
"""

MISSING_UPDATE_TYPE_MESSAGE = """Bump androidx.compose:compose-bom from 2025.09.01 to 2026.12.00

---
updated-dependencies:
- dependency-name: androidx.compose:compose-bom
  dependency-version: 2026.12.00
  dependency-type: direct:production
...

Signed-off-by: dependabot[bot] <support@github.com>
"""


class AutomergeDependencyPrsTest(unittest.TestCase):
    def test_parses_last_dependabot_yaml_block_ignoring_earlier_rules(self):
        updates = parse_dependabot_updates(GROUPED_MINOR_PATCH_MESSAGE)
        self.assertEqual(
            updates,
            [
                {
                    "dependency-name": "androidx.core:core-ktx",
                    "dependency-version": "1.20.0",
                    "dependency-type": "direct:production",
                    "update-type": "version-update:semver-minor",
                    "dependency-group": "gradle-minor-and-patch",
                },
                {
                    "dependency-name": "com.google.devtools.ksp",
                    "dependency-version": "2.3.16",
                    "dependency-type": "direct:production",
                    "update-type": "version-update:semver-patch",
                    "dependency-group": "gradle-minor-and-patch",
                },
            ],
        )

    def test_rejects_unclosed_or_malformed_metadata_block(self):
        unclosed = "---\nupdated-dependencies:\n- dependency-name: foo\n  update-type: version-update:semver-patch\n"
        self.assertIsNone(parse_dependabot_updates(unclosed))
        malformed = "---\nupdated-dependencies:\nnot yaml\n...\n"
        self.assertIsNone(parse_dependabot_updates(malformed))

    def test_accepts_minor_and_patch_dependabot_commits(self):
        ok, detail = is_minor_or_patch_commits([make_commit(GROUPED_MINOR_PATCH_MESSAGE)])
        self.assertTrue(ok)
        self.assertIn("androidx.core:core-ktx 1.20.0 (minor)", detail)
        self.assertIn("com.google.devtools.ksp 2.3.16 (patch)", detail)

    def test_rejects_major_updates(self):
        ok, reason = is_minor_or_patch_commits([make_commit(MAJOR_ACTION_MESSAGE)])
        self.assertFalse(ok)
        self.assertIn("semver-major", reason)

    def test_rejects_missing_update_type(self):
        ok, reason = is_minor_or_patch_commits([make_commit(MISSING_UPDATE_TYPE_MESSAGE)])
        self.assertFalse(ok)
        self.assertIn("missing update-type", reason)

    def test_rejects_mixed_minor_and_major_group(self):
        mixed = """Bump group

---
updated-dependencies:
- dependency-name: foo
  dependency-version: 1.2.0
  update-type: version-update:semver-minor
- dependency-name: bar
  dependency-version: 2.0.0
  update-type: version-update:semver-major
...
"""
        ok, reason = is_minor_or_patch_commits([make_commit(mixed)])
        self.assertFalse(ok)
        self.assertIn("semver-major", reason)

    def test_rejects_human_or_unverified_commits(self):
        ok, _ = is_minor_or_patch_commits([make_commit(GROUPED_MINOR_PATCH_MESSAGE, author="tommysanterre")])
        self.assertFalse(ok)
        ok, _ = is_minor_or_patch_commits([make_commit(GROUPED_MINOR_PATCH_MESSAGE, verified=False)])
        self.assertFalse(ok)

    def test_required_checks_follow_workflow_path_filters(self):
        self.assertEqual(required_check_names(["gradle/libs.versions.toml"]), {"build"})
        self.assertEqual(required_check_names([".github/workflows/picotine-pages.yml"]), {"build", "test"})
        self.assertEqual(required_check_names(["picotine/app.js"]), {"build", "test"})
        self.assertEqual(required_check_names(["training-archive/Dockerfile"]), {"build", "receiver"})
        self.assertEqual(required_check_names([".github/workflows/training-archive.yml"]), {"build", "receiver"})

    def test_checks_passed_requires_latest_success_and_allows_skipped_deploy(self):
        runs = [
            make_check_run("build", conclusion="failure", run_id=1),
            make_check_run("build", conclusion="success", run_id=2),
            make_check_run("release", conclusion="skipped", run_id=3),
        ]
        empty_status = {"state": "pending", "total_count": 0, "statuses": []}
        ok, _ = checks_passed(runs, empty_status, {"build"})
        self.assertTrue(ok)

    def test_checks_passed_blocks_missing_in_progress_or_failed_checks(self):
        empty_status = {"state": "pending", "total_count": 0, "statuses": []}

        ok, reason = checks_passed([make_check_run("build")], empty_status, {"build", "test"})
        self.assertFalse(ok)
        self.assertIn("test", reason)

        ok, reason = checks_passed(
            [make_check_run("build"), make_check_run("test", status="in_progress", conclusion=None)],
            empty_status,
            {"build", "test"},
        )
        self.assertFalse(ok)
        self.assertIn("in_progress", reason)

        ok, reason = checks_passed(
            [make_check_run("build"), make_check_run("extra", conclusion="failure")],
            empty_status,
            {"build"},
        )
        self.assertFalse(ok)
        self.assertIn("failure", reason)

        ok, reason = checks_passed(
            [make_check_run("build")],
            {"state": "failure", "total_count": 1, "statuses": [{"state": "failure"}]},
            {"build"},
        )
        self.assertFalse(ok)
        self.assertIn("commit status", reason)

    def test_blocking_review_respects_latest_decisive_state(self):
        self.assertTrue(
            has_blocking_review([
                {"user": {"login": "tommysanterre"}, "state": "CHANGES_REQUESTED"},
                {"user": {"login": "tommysanterre"}, "state": "COMMENTED"},
            ])
        )
        self.assertFalse(
            has_blocking_review([
                {"user": {"login": "tommysanterre"}, "state": "CHANGES_REQUESTED"},
                {"user": {"login": "tommysanterre"}, "state": "APPROVED"},
            ])
        )
        self.assertFalse(
            has_blocking_review([
                {"user": {"login": "tommysanterre"}, "state": "CHANGES_REQUESTED"},
                {"user": {"login": "tommysanterre"}, "state": "DISMISSED"},
            ])
        )

    def test_evaluate_pull_request_end_to_end(self):
        ok, _ = evaluate_pull_request(
            make_pr(),
            [make_commit(GROUPED_MINOR_PATCH_MESSAGE)],
            ["gradle/libs.versions.toml"],
            [],
            [make_check_run("build"), make_check_run("release", conclusion="skipped")],
            {"state": "pending", "total_count": 0, "statuses": []},
        )
        self.assertTrue(ok)

        ok, reason = evaluate_pull_request(
            make_pr(head_repo="attacker/hyperbolic-chamber"),
            [make_commit(GROUPED_MINOR_PATCH_MESSAGE)],
            ["gradle/libs.versions.toml"],
            [],
            [make_check_run("build")],
            {"state": "pending", "total_count": 0, "statuses": []},
        )
        self.assertFalse(ok)
        self.assertIn("fork", reason)

        ok, reason = evaluate_pull_request(
            make_pr(mergeable=False, mergeable_state="dirty"),
            [make_commit(GROUPED_MINOR_PATCH_MESSAGE)],
            ["gradle/libs.versions.toml"],
            [],
            [make_check_run("build")],
            {"state": "pending", "total_count": 0, "statuses": []},
        )
        self.assertFalse(ok)
        self.assertIn("conflicts", reason)


if __name__ == "__main__":
    unittest.main()
