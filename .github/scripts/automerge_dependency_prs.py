import json
import os
import re
import sys
import time
from urllib.error import HTTPError, URLError
from urllib.parse import quote, urlparse
from urllib.request import Request, urlopen

DEFAULT_REPOSITORY = "tommysanterre/hyperbolic-chamber"
DEFAULT_BASE_BRANCH = "main"
API = "https://api.github.com"
DEPENDABOT_LOGIN = "dependabot[bot]"
ALLOWED_UPDATE_TYPES = frozenset({
    "version-update:semver-minor",
    "version-update:semver-patch",
})
PASSING_CHECK_CONCLUSIONS = frozenset({"success", "skipped", "neutral"})
DECISIVE_REVIEW_STATES = frozenset({"APPROVED", "CHANGES_REQUESTED", "DISMISSED"})

ITEM_START = re.compile(r"^\s*-\s+([A-Za-z0-9_-]+):\s*(.*)$")
ITEM_FIELD = re.compile(r"^\s+([A-Za-z0-9_-]+):\s*(.*)$")


def _unquote(value):
    text = value.strip()
    if len(text) >= 2 and text[0] == text[-1] and text[0] in {"'", '"'}:
        return text[1:-1]
    return text


def parse_dependabot_updates(message):
    lines = (message or "").splitlines()
    start_index = None
    for index in range(len(lines) - 1):
        if lines[index].strip() == "---" and lines[index + 1].strip() == "updated-dependencies:":
            start_index = index + 2
    if start_index is None:
        return None

    end_index = None
    for index in range(start_index, len(lines)):
        if lines[index].strip() == "...":
            end_index = index
            break
    if end_index is None:
        return None

    updates = []
    current = None
    for raw_line in lines[start_index:end_index]:
        if not raw_line.strip():
            continue
        start_match = ITEM_START.fullmatch(raw_line)
        if start_match:
            current = {start_match.group(1): _unquote(start_match.group(2))}
            updates.append(current)
            continue
        field_match = ITEM_FIELD.fullmatch(raw_line)
        if field_match and current is not None:
            current[field_match.group(1)] = _unquote(field_match.group(2))
            continue
        return None

    return updates or None


def is_minor_or_patch_commits(commits):
    if not commits:
        return False, "PR has no commits"

    descriptions = []
    for commit in commits:
        author = (commit.get("author") or {}).get("login")
        if author != DEPENDABOT_LOGIN:
            return False, f"commit authored by {author or 'unknown'}, not {DEPENDABOT_LOGIN}"
        verified = ((commit.get("commit") or {}).get("verification") or {}).get("verified")
        if verified is not True:
            return False, "commit signature is not verified"

        updates = parse_dependabot_updates((commit.get("commit") or {}).get("message") or "")
        if not updates:
            return False, "commit is missing valid Dependabot updated-dependencies metadata"

        for dependency in updates:
            name = dependency.get("dependency-name", "")
            if not name:
                return False, "dependency entry is missing dependency-name"
            update_type = dependency.get("update-type", "")
            if not update_type:
                return False, f"missing update-type for {name}"
            if update_type not in ALLOWED_UPDATE_TYPES:
                return False, f"disallowed update-type {update_type} for {name}"
            short_type = update_type.removeprefix("version-update:semver-")
            version = dependency.get("dependency-version", "")
            label = f"{name} {version}".strip()
            descriptions.append(f"{label} ({short_type})")

    if not descriptions:
        return False, "no dependency updates found"
    return True, ", ".join(descriptions)


def required_check_names(changed_files):
    required = {"build"}
    for path in changed_files:
        if path.startswith("picotine/") or path == ".github/workflows/picotine-pages.yml":
            required.add("test")
        if (
            path.startswith("training-archive/")
            or path.startswith(".agents/skills/pull-workouts/")
            or path == ".github/workflows/training-archive.yml"
        ):
            required.add("receiver")
    return required


def has_blocking_review(reviews):
    latest_by_reviewer = {}
    for review in reviews:
        state = review.get("state")
        reviewer = (review.get("user") or {}).get("login")
        if reviewer and state in DECISIVE_REVIEW_STATES:
            latest_by_reviewer[reviewer] = state
    return any(state == "CHANGES_REQUESTED" for state in latest_by_reviewer.values())


def latest_check_runs(check_runs):
    latest = {}
    for run in check_runs:
        app_slug = (run.get("app") or {}).get("slug") or ""
        name = run.get("name") or ""
        key = (app_slug, name)
        if key not in latest or run.get("id", 0) > latest[key].get("id", 0):
            latest[key] = run
    return latest


def checks_passed(check_runs, combined_status, required_names):
    latest = latest_check_runs(check_runs)

    for required_name in sorted(required_names):
        run = latest.get(("github-actions", required_name))
        if run is None:
            return False, f"required check {required_name!r} has not run"
        if run.get("status") != "completed":
            return False, f"required check {required_name!r} is {run.get('status')}"
        if run.get("conclusion") != "success":
            return False, f"required check {required_name!r} concluded {run.get('conclusion')}"

    for (_, name), run in sorted(latest.items()):
        status = run.get("status")
        conclusion = run.get("conclusion")
        if status != "completed":
            return False, f"check {name!r} is {status}"
        if conclusion not in PASSING_CHECK_CONCLUSIONS:
            return False, f"check {name!r} concluded {conclusion}"

    statuses = combined_status.get("statuses") or []
    total_count = combined_status.get("total_count", len(statuses))
    if total_count > 0 and combined_status.get("state") != "success":
        return False, f"commit status is {combined_status.get('state')}"

    return True, "all checks passed"


def evaluate_pull_request(
    pr,
    commits,
    changed_files,
    reviews,
    check_runs,
    combined_status,
    repository=DEFAULT_REPOSITORY,
    base_branch=DEFAULT_BASE_BRANCH,
):
    if pr.get("state") != "open":
        return False, f"PR state is {pr.get('state')}"
    if pr.get("draft"):
        return False, "PR is a draft"

    base = pr.get("base") or {}
    head = pr.get("head") or {}
    if base.get("ref") != base_branch:
        return False, f"base branch is {base.get('ref')}, not {base_branch}"
    if (base.get("repo") or {}).get("full_name") != repository:
        return False, "base repository mismatch"
    if (head.get("repo") or {}).get("full_name") != repository:
        return False, "fork PRs are not eligible"

    author = (pr.get("user") or {}).get("login")
    if author != DEPENDABOT_LOGIN:
        return False, f"PR author is {author or 'unknown'}, not {DEPENDABOT_LOGIN}"

    if pr.get("mergeable") is False or pr.get("mergeable_state") == "dirty":
        return False, "PR has merge conflicts"

    eligible_updates, update_detail = is_minor_or_patch_commits(commits)
    if not eligible_updates:
        return False, update_detail

    if has_blocking_review(reviews):
        return False, "changes requested by reviewer"

    required = required_check_names(changed_files)
    passed, check_detail = checks_passed(check_runs, combined_status, required)
    if not passed:
        return False, check_detail

    return True, update_detail


def github_request(path_or_url, token, method="GET", body=None):
    url = path_or_url if path_or_url.startswith("https://") else API + path_or_url
    origin = urlparse(url)
    if (origin.scheme, origin.netloc) != ("https", "api.github.com"):
        raise RuntimeError("GitHub supplied an invalid URL")

    headers = {
        "Authorization": f"Bearer {token}",
        "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28",
    }
    data = None
    if body is not None:
        headers["Content-Type"] = "application/json"
        data = json.dumps(body).encode("utf-8")

    request = Request(url, data=data, headers=headers, method=method)
    try:
        with urlopen(request, timeout=30) as response:
            raw = response.read()
            payload = json.loads(raw.decode("utf-8")) if raw else None
            return response.status, payload, response.headers
    except HTTPError as error:
        raw = error.read()
        try:
            payload = json.loads(raw.decode("utf-8")) if raw else {}
        except ValueError:
            payload = {"message": raw.decode("utf-8", errors="replace")}
        return error.code, payload, error.headers
    except (URLError, TimeoutError, ValueError) as error:
        raise RuntimeError(f"GitHub {origin.path}: request failed ({error})") from None


def github_get_json(path, token):
    status, payload, headers = github_request(path, token)
    if status >= 400:
        message = (payload or {}).get("message", "") if isinstance(payload, dict) else ""
        raise RuntimeError(f"GitHub {path}: HTTP {status} {message}".strip())
    return payload, headers


def github_pages(path, token, items_key=None):
    url = API + path
    while url:
        page, headers = github_get_json(url, token)
        if items_key is not None:
            if not isinstance(page, dict) or not isinstance(page.get(items_key), list):
                raise RuntimeError(f"GitHub {path}: unexpected response")
            yield from page[items_key]
        else:
            if not isinstance(page, list):
                raise RuntimeError(f"GitHub {path}: unexpected response")
            yield from page
        next_link = re.search(r'<([^>]+)>;\s*rel="next"', headers.get("Link", ""))
        url = next_link.group(1) if next_link else None


def fetch_pull_request(repository, number, token):
    path = f"/repos/{repository}/pulls/{number}"
    pr, _ = github_get_json(path, token)
    for _ in range(2):
        if pr.get("mergeable") is not None:
            return pr
        time.sleep(2)
        pr, _ = github_get_json(path, token)
    return pr


def merge_pull_request(repository, pr, token):
    number = pr["number"]
    head = pr["head"]
    status, payload, _ = github_request(
        f"/repos/{repository}/pulls/{number}/merge",
        token,
        method="PUT",
        body={
            "sha": head["sha"],
            "merge_method": "squash",
        },
    )
    message = (payload or {}).get("message", "") if isinstance(payload, dict) else ""
    if status in (405, 409):
        return False, f"skipped merge (HTTP {status}: {message})"
    if status >= 400:
        raise RuntimeError(f"Failed to merge PR #{number}: HTTP {status} {message}".strip())

    head_ref = head.get("ref") or ""
    if head_ref.startswith("dependabot/"):
        encoded_ref = quote(head_ref, safe="/")
        del_status, _, _ = github_request(
            f"/repos/{repository}/git/refs/heads/{encoded_ref}",
            token,
            method="DELETE",
        )
        if del_status not in (204, 404, 422):
            print(f"Note: could not delete branch {head_ref} (HTTP {del_status})")

    return True, "merged (squash)"


def write_summary(lines):
    text = "\n".join(lines)
    print(text)
    if "GITHUB_STEP_SUMMARY" in os.environ:
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as output:
            output.write("\n```text\n" + text.replace("```", "'''") + "\n```\n")


def main():
    token = os.environ["GITHUB_TOKEN"]
    repository = os.environ.get("GITHUB_REPOSITORY") or DEFAULT_REPOSITORY
    base_branch = os.environ.get("BASE_BRANCH") or DEFAULT_BASE_BRANCH
    target_head_sha = (os.environ.get("TARGET_HEAD_SHA") or "").strip()
    dry_run = os.environ.get("DRY_RUN", "").lower() == "true"

    open_prs = list(
        github_pages(
            f"/repos/{repository}/pulls?state=open&base={quote(base_branch, safe='')}&per_page=100",
            token,
        )
    )
    if target_head_sha:
        open_prs = [pr for pr in open_prs if (pr.get("head") or {}).get("sha") == target_head_sha]

    open_prs.sort(key=lambda item: item["number"])
    results = []
    for summary_pr in open_prs:
        number = summary_pr["number"]
        title = " ".join((summary_pr.get("title") or "").split())
        author = (summary_pr.get("user") or {}).get("login")
        if author != DEPENDABOT_LOGIN:
            results.append(f"#{number} skipped: PR author is {author or 'unknown'}, not {DEPENDABOT_LOGIN}")
            continue

        summary_head_sha = (summary_pr.get("head") or {}).get("sha") or ""
        commits = list(github_pages(f"/repos/{repository}/pulls/{number}/commits?per_page=100", token))
        eligible_commits, commit_detail = is_minor_or_patch_commits(commits)
        if not eligible_commits:
            results.append(f"#{number} {title} -> skipped: {commit_detail}")
            continue

        pr = fetch_pull_request(repository, number, token)
        head_sha = (pr.get("head") or {}).get("sha") or ""
        if target_head_sha and head_sha != target_head_sha:
            results.append(f"#{number} {title} -> skipped: head moved to {head_sha[:12]}")
            continue
        if head_sha != summary_head_sha:
            commits = list(github_pages(f"/repos/{repository}/pulls/{number}/commits?per_page=100", token))

        files = [
            item["filename"]
            for item in github_pages(f"/repos/{repository}/pulls/{number}/files?per_page=100", token)
        ]
        reviews = list(github_pages(f"/repos/{repository}/pulls/{number}/reviews?per_page=100", token))
        check_runs = list(
            github_pages(
                f"/repos/{repository}/commits/{head_sha}/check-runs?per_page=100",
                token,
                items_key="check_runs",
            )
        )
        combined_status, _ = github_get_json(f"/repos/{repository}/commits/{head_sha}/status", token)

        eligible, detail = evaluate_pull_request(
            pr,
            commits,
            files,
            reviews,
            check_runs,
            combined_status,
            repository=repository,
            base_branch=base_branch,
        )
        if not eligible:
            results.append(f"#{number} {title} -> skipped: {detail}")
            continue

        if dry_run:
            results.append(f"#{number} {title} -> eligible (dry run): {detail}")
            continue

        _, outcome = merge_pull_request(repository, pr, token)
        results.append(f"#{number} {title} -> {outcome}: {detail}")

    if not results:
        scope = f"head {target_head_sha[:12]}" if target_head_sha else f"base {base_branch}"
        results.append(f"No matching open pull requests in {repository} ({scope}).")

    write_summary(results)


if __name__ == "__main__":
    try:
        main()
    except (KeyError, OSError, ValueError, RuntimeError) as error:
        sys.exit(f"Automerge dependency PRs failed: {error}")
