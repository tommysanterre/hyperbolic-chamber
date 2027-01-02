import unittest
from datetime import datetime, timezone

from dependency_pr_watch import classify_dependency_pr, format_alert, minor_pr_failure_reason
from test_automerge_dependency_prs import (
    GROUPED_MINOR_PATCH_MESSAGE,
    MAJOR_ACTION_MESSAGE,
    MISSING_UPDATE_TYPE_MESSAGE,
    make_check_run,
    make_commit,
    make_pr,
)


def make_watch_pr(number=41, title="Bump the gradle-minor-and-patch group with 2 updates", **kwargs):
    pr = make_pr(number=number, **kwargs)
    pr["title"] = title
    pr["body"] = ""
    pr["html_url"] = f"https://github.com/tommysanterre/hyperbolic-chamber/pull/{number}"
    return pr


def make_timed_check(name, status="completed", conclusion="success", completed_at="2027-01-01T22:53:21Z", run_id=1):
    run = make_check_run(name, status=status, conclusion=conclusion, run_id=run_id)
    run["completed_at"] = completed_at
    return run


class DependencyPrWatchTest(unittest.TestCase):
    def test_notifies_on_major_dependabot_pr(self):
        pr = make_watch_pr(number=40, title="Bump actions/configure-pages from 5 to 6")
        notify, note = classify_dependency_pr(pr, commits=[make_commit(MAJOR_ACTION_MESSAGE)])
        self.assertTrue(notify)
        self.assertEqual(note, "major version 5 -> 6")

    def test_notifies_on_untyped_dependabot_pr_like_compose_bom(self):
        pr = make_watch_pr(number=33, title="Bump androidx.compose:compose-bom from 2025.09.01 to 2026.12.00")
        notify, note = classify_dependency_pr(pr, commits=[make_commit(MISSING_UPDATE_TYPE_MESSAGE)])
        self.assertTrue(notify)
        self.assertEqual(note, "manual review")

    def test_skips_in_progress_minor_pr(self):
        pr = make_watch_pr()
        notify, _ = classify_dependency_pr(
            pr,
            commits=[make_commit(GROUPED_MINOR_PATCH_MESSAGE)],
            changed_files=["gradle/libs.versions.toml"],
            reviews=[],
            check_runs=[make_timed_check("build", status="in_progress", conclusion=None, completed_at=None)],
            combined_status={"state": "pending", "total_count": 0, "statuses": []},
        )
        self.assertFalse(notify)

    def test_skips_recently_passed_minor_pr_waiting_for_automerge(self):
        pr = make_watch_pr()
        now = datetime(2027, 1, 1, 23, 0, 0, tzinfo=timezone.utc)
        notify, _ = classify_dependency_pr(
            pr,
            commits=[make_commit(GROUPED_MINOR_PATCH_MESSAGE)],
            changed_files=["gradle/libs.versions.toml"],
            reviews=[],
            check_runs=[
                make_timed_check("build", completed_at="2027-01-01T22:53:21Z", run_id=1),
                make_timed_check("release", conclusion="skipped", completed_at="2027-01-01T22:53:21Z", run_id=2),
            ],
            combined_status={"state": "pending", "total_count": 0, "statuses": []},
            now=now,
        )
        self.assertFalse(notify)

    def test_notifies_on_stale_unmerged_minor_pr(self):
        pr = make_watch_pr()
        now = datetime(2027, 1, 2, 0, 0, 0, tzinfo=timezone.utc)
        notify, note = classify_dependency_pr(
            pr,
            commits=[make_commit(GROUPED_MINOR_PATCH_MESSAGE)],
            changed_files=["gradle/libs.versions.toml"],
            reviews=[],
            check_runs=[
                make_timed_check("build", completed_at="2027-01-01T22:53:21Z", run_id=1),
                make_timed_check("release", conclusion="skipped", completed_at="2027-01-01T22:53:21Z", run_id=2),
            ],
            combined_status={"state": "pending", "total_count": 0, "statuses": []},
            now=now,
        )
        self.assertTrue(notify)
        self.assertIn("did not automerge", note)

    def test_notifies_on_failed_minor_pr_check_even_if_another_is_running(self):
        pr = make_watch_pr()
        notify, note = classify_dependency_pr(
            pr,
            commits=[make_commit(GROUPED_MINOR_PATCH_MESSAGE)],
            changed_files=[".github/workflows/picotine-pages.yml"],
            reviews=[],
            check_runs=[
                make_timed_check("test", conclusion="failure", run_id=1),
                make_timed_check("build", status="in_progress", conclusion=None, completed_at=None, run_id=2),
            ],
            combined_status={"state": "pending", "total_count": 0, "statuses": []},
        )
        self.assertTrue(notify)
        self.assertIn("check 'test' concluded failure", note)

    def test_notifies_on_minor_pr_conflicts_and_blocking_review(self):
        conflict_pr = make_watch_pr(mergeable=False, mergeable_state="dirty")
        reason = minor_pr_failure_reason(conflict_pr, ["gradle/libs.versions.toml"], [], [], {})
        self.assertIn("merge conflicts", reason)

        reviewed_pr = make_watch_pr()
        reason = minor_pr_failure_reason(
            reviewed_pr,
            ["gradle/libs.versions.toml"],
            [{"user": {"login": "tommysanterre"}, "state": "CHANGES_REQUESTED"}],
            [],
            {},
        )
        self.assertIn("changes requested", reason)

    def test_formats_pushover_alert_with_major_and_failed_minor_notes(self):
        major_pr = make_watch_pr(number=40, title="Bump actions/configure-pages from 5 to 6")
        failed_pr = make_watch_pr(number=41, title="Bump the gradle-minor-and-patch group with 2 updates")
        message = format_alert([
            (major_pr, "major version 5 -> 6"),
            (failed_pr, "minor/patch failed: check 'build' concluded failure"),
        ])
        self.assertIn("2 dependency PR(s) needing attention", message)
        self.assertIn("#40 Bump actions/configure-pages from 5 to 6 (major version 5 -> 6)", message)
        self.assertIn(
            "#41 Bump the gradle-minor-and-patch group with 2 updates (minor/patch failed: check 'build' concluded failure)",
            message,
        )


if __name__ == "__main__":
    unittest.main()
