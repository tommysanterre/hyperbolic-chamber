import json
import os
import re
import sys
from datetime import datetime, timedelta, timezone
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import urlparse
from urllib.request import Request, urlopen

from automerge_dependency_prs import (
    DEFAULT_BASE_BRANCH,
    DEPENDABOT_LOGIN,
    PASSING_CHECK_CONCLUSIONS,
    checks_passed,
    fetch_pull_request,
    github_get_json,
    github_pages as api_github_pages,
    has_blocking_review,
    is_minor_or_patch_commits,
    latest_check_runs,
    parse_dependabot_updates,
    required_check_names,
)

REPOSITORY = "tommysanterre/hyperbolic-chamber"
API = "https://api.github.com"
HISTORY = Path(".dependency-watch-state/seen.json")
STALE_PASSING_MINUTES = 30

BOT = re.compile(r"dependabot|renovate|depfu|greenkeeper|scala-steward|pyup|pre-commit-ci|snyk-bot", re.I)
LABEL = re.compile(r"^(?:deps|dependencies|dependency[- _]updates?|dependabot|renovate)$", re.I)
SCOPED_TITLE = re.compile(r"^(?:build|chore|ci|fix)(?:\((?:deps|dependencies|deps-dev)[^)]*\))!?:", re.I)
UPDATE = re.compile(r"\b(?:bump|updat(?:e|es|ed)|upgrad(?:e|es|ed)|refresh|pin|unpin)\b", re.I)
DEPENDENCY = re.compile(r"\b(?:dependenc\w*|lockfiles?|toolchain|nixpkgs|flakes?|gradle|jdk|"
                        r"github actions?|docker (?:base )?imag\w*|base imag\w*)\b", re.I)
VERSION = re.compile(r'''(\d+(?:\.\d+)+|[@:]\s*['"]?v?\d+\b|^[+-]v?\d+$|sha256:[0-9a-f]{12,}|\b[0-9a-f]{32,40}\b)''', re.I)
VERSION_FIELD = re.compile(r"\b(?:image|uses|from|(?:node|java|python|go|rust)[-_]version)\b", re.I)
VERSION_RANGE = re.compile(r"\bfrom\s+v?(\d{1,4})(?:[.\w-]*)\s+to\s+v?(\d{1,4})\b", re.I)
SUPPORT_FILE = re.compile(r"^(?:readme|changelog|changes|news)(?:\.[a-z0-9]+)?$", re.I)
MANIFEST = re.compile(
    r"^(?:package(?:-lock)?\.json|npm-shrinkwrap\.json|pnpm-lock\.yaml|yarn\.lock|"
    r"bun\.lockb?|pyproject\.toml|(?:requirements|constraints)[\w.-]*\.(?:txt|in)|"
    r"uv\.lock|poetry\.lock|Pipfile(?:\.lock)?|go\.(?:mod|sum)|Cargo\.(?:toml|lock)|"
    r"Gemfile(?:\.lock)?|composer\.(?:json|lock)|mix\.(?:exs|lock)|"
    r"flake\.(?:nix|lock)|gradle-wrapper\.properties|libs\.versions\.toml|"
    r"[\w.-]+\.gradle(?:\.kts)?|pom\.xml|packages\.lock\.json|[\w.-]+\.csproj|"
    r"\.terraform\.lock\.hcl|\.tool-versions|\.nvmrc|\.node-version)$", re.I
)


def read_json(request, label):
    try:
        with urlopen(request, timeout=30) as response:
            return json.load(response), response.headers
    except HTTPError as error:
        raise RuntimeError(f"{label}: HTTP {error.code}") from None
    except (URLError, TimeoutError, ValueError):
        raise RuntimeError(f"{label}: request or response failed") from None


def github_pages(path, token):
    url = API + path
    while url:
        origin = urlparse(url)
        if (origin.scheme, origin.netloc) != ("https", "api.github.com"):
            raise RuntimeError("GitHub supplied an invalid pagination URL")
        request = Request(url, headers={
            "Authorization": f"Bearer {token}",
            "Accept": "application/vnd.github+json",
            "X-GitHub-Api-Version": "2022-11-28",
        })
        page, headers = read_json(request, f"GitHub {origin.path}")
        if not isinstance(page, list):
            raise RuntimeError(f"GitHub {origin.path}: unexpected response")
        yield from page
        next_link = re.search(r'<([^>]+)>;\s*rel="next"', headers.get("Link", ""))
        url = next_link.group(1) if next_link else None


def version_change(file):
    path = file["filename"].lower()
    name = path.rsplit("/", 1)[-1]
    manifest = MANIFEST.fullmatch(name)
    image_or_ci = ("dockerfile" in name or "containerfile" in name
                   or name in {"compose.yml", "compose.yaml", "docker-compose.yml", "docker-compose.yaml"}
                   or path.startswith(".github/workflows/") or path.endswith(".tf"))

    def relevant(line):
        return bool((manifest and VERSION.search(line))
                    or (image_or_ci and VERSION_FIELD.search(line) and VERSION.search(line)))

    lines = (file.get("patch") or "").splitlines()
    return (any(line.startswith("+") and not line.startswith("+++") and relevant(line) for line in lines)
            and any(line.startswith("-") and not line.startswith("---") and relevant(line) for line in lines))


def dependency_update(pr, files):
    title = pr["title"]
    author = (pr.get("user") or {}).get("login", "")
    if BOT.search(author) or SCOPED_TITLE.search(title):
        return True
    if any(LABEL.fullmatch(label["name"]) for label in pr.get("labels", [])):
        return True
    if UPDATE.search(title) and DEPENDENCY.search(title):
        return True
    changed = list(files())
    relevant = [item for item in changed if version_change(item)]
    supporting = sum(
        item["filename"].startswith("docs/") or SUPPORT_FILE.fullmatch(item["filename"].rsplit("/", 1)[-1]) is not None
        for item in changed
    )
    return bool(relevant and len(relevant) + supporting == len(changed))


def plain(value):
    return " ".join(value.split())


def major_bumps(pr):
    body = pr.get("body") or ""
    bumps = []
    for line in body.splitlines():
        if not line.startswith("|"):
            continue
        cells = [plain(cell) for cell in line.strip("|").split("|")]
        if len(cells) >= 3 and cells[-2].lower() == "major":
            package = re.sub(r"\[([^\]]+)\]\([^)]+\)", r"\1", cells[0]).split(" (", 1)[0]
            bumps.append(f"{package} {cells[-1].replace(chr(96), '')}")
    if bumps:
        return "; ".join(bumps)
    version = VERSION_RANGE.search(pr["title"])
    if version and int(version[1]) != int(version[2]) and max(map(int, version.groups())) < 1000:
        return f"major version {version[1]} -> {version[2]}"
    return ""


def parse_timestamp(value):
    if not value or not isinstance(value, str):
        return None
    try:
        parsed = datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError:
        return None
    if parsed.tzinfo is None:
        return parsed.replace(tzinfo=timezone.utc)
    return parsed


def minor_pr_failure_reason(
    pr,
    changed_files,
    reviews,
    check_runs,
    combined_status,
    now=None,
    stale_minutes=STALE_PASSING_MINUTES,
):
    if pr.get("mergeable") is False or pr.get("mergeable_state") == "dirty":
        return "minor/patch failed: merge conflicts"
    if has_blocking_review(reviews):
        return "minor/patch failed: changes requested"

    latest = latest_check_runs(check_runs)
    for (_, name), run in sorted(latest.items()):
        if run.get("status") == "completed" and run.get("conclusion") not in PASSING_CHECK_CONCLUSIONS:
            return f"minor/patch failed: check {name!r} concluded {run.get('conclusion')}"

    statuses = combined_status.get("statuses") or []
    total_count = combined_status.get("total_count", len(statuses))
    if total_count > 0 and combined_status.get("state") in {"failure", "error"}:
        return f"minor/patch failed: commit status is {combined_status.get('state')}"

    required = required_check_names(changed_files)
    passed, _ = checks_passed(check_runs, combined_status, required)
    if not passed:
        return None

    completed_times = [
        ts for run in latest.values()
        if (ts := parse_timestamp(run.get("completed_at"))) is not None
    ]
    if completed_times:
        current = now if now is not None else datetime.now(timezone.utc)
        if current - max(completed_times) >= timedelta(minutes=stale_minutes):
            return "minor/patch failed: checks passed but PR did not automerge"
    return None


def dependabot_major_note(commits):
    majors = []
    for commit in commits:
        updates = parse_dependabot_updates((commit.get("commit") or {}).get("message") or "") or []
        for dep in updates:
            if dep.get("update-type") == "version-update:semver-major":
                name = dep.get("dependency-name", "")
                version = dep.get("dependency-version", "")
                label = f"{name} {version}".strip()
                if label and label not in majors:
                    majors.append(label)
    if majors:
        return "major: " + "; ".join(majors)
    return "manual review"


def is_automerge_target(pr, repository=REPOSITORY, base_branch=DEFAULT_BASE_BRANCH):
    base = pr.get("base") or {}
    head = pr.get("head") or {}
    return (
        pr.get("state") == "open"
        and not pr.get("draft")
        and base.get("ref") == base_branch
        and (base.get("repo") or {}).get("full_name") == repository
        and (head.get("repo") or {}).get("full_name") == repository
        and (pr.get("user") or {}).get("login") == DEPENDABOT_LOGIN
    )


def classify_dependency_pr(
    pr,
    commits=None,
    changed_files=None,
    reviews=None,
    check_runs=None,
    combined_status=None,
    repository=REPOSITORY,
    base_branch=DEFAULT_BASE_BRANCH,
    now=None,
    stale_minutes=STALE_PASSING_MINUTES,
):
    if is_automerge_target(pr, repository=repository, base_branch=base_branch):
        commit_list = commits or []
        is_minor, _ = is_minor_or_patch_commits(commit_list)
        if is_minor:
            failure = minor_pr_failure_reason(
                pr,
                changed_files or [],
                reviews or [],
                check_runs or [],
                combined_status or {},
                now=now,
                stale_minutes=stale_minutes,
            )
            if failure:
                return True, failure
            return False, "minor/patch awaiting automerge"

        note = major_bumps(pr) or dependabot_major_note(commit_list)
        return True, note

    return True, major_bumps(pr)


def format_alert(alerts, limit=None):
    lines = [f"{len(alerts)} dependency PR(s) needing attention in {REPOSITORY}"]
    included = 0
    for pr, note in alerts:
        item = f"#{pr['number']} {plain(pr['title'])}"
        if note:
            item += f" ({note})"
        if limit and len(item) > 340:
            item = item[:337] + "..."
        entry = ["", item, pr["html_url"]]
        overflow = f"\n{len(alerts)} more in the workflow summary."
        if limit and len("\n".join(lines + entry + [overflow])) > limit:
            break
        lines.extend(entry)
        included += 1
    if included < len(alerts):
        lines.append(f"\n{len(alerts) - included} more in the workflow summary.")
    return "\n".join(lines)


def pushover(endpoint, **fields):
    body = json.dumps({
        "token": os.environ["PUSHOVER_APP_TOKEN"],
        "user": os.environ["PUSHOVER_USER_KEY"],
        **fields,
    }).encode("utf-8")
    request = Request(f"https://api.pushover.net/1/{endpoint}.json", data=body,
                      headers={"Content-Type": "application/json"})
    payload, _ = read_json(request, "Pushover")
    if payload.get("status") != 1:
        raise RuntimeError("Pushover rejected the request")


def summary(message):
    print(message)
    if "GITHUB_STEP_SUMMARY" in os.environ:
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as output:
            output.write("\n```text\n" + message.replace("```", "'''") + "\n```\n")


def main():
    seen = json.loads(HISTORY.read_text(encoding="utf-8"))
    if not isinstance(seen, list) or not all(isinstance(url, str) for url in seen):
        raise RuntimeError("Alert history is invalid")
    sent = set(seen)
    token = os.environ["GITHUB_TOKEN"]
    path = f"/repos/{REPOSITORY}/pulls"
    alerts = []
    skipped = []

    for pr in github_pages(f"{path}?state=open&per_page=100", token):
        if pr["html_url"] in sent:
            continue

        cached_files = None

        def load_files():
            nonlocal cached_files
            if cached_files is None:
                cached_files = list(github_pages(f"{path}/{pr['number']}/files?per_page=100", token))
            return cached_files

        if not dependency_update(pr, load_files):
            continue

        if is_automerge_target(pr):
            commits = list(github_pages(f"{path}/{pr['number']}/commits?per_page=100", token))
            is_minor, _ = is_minor_or_patch_commits(commits)
            if is_minor:
                full_pr = fetch_pull_request(REPOSITORY, pr["number"], token)
                head_sha = (full_pr.get("head") or {}).get("sha") or ""
                changed_files = [item["filename"] for item in load_files()]
                reviews = list(github_pages(f"{path}/{pr['number']}/reviews?per_page=100", token))
                check_runs = list(
                    api_github_pages(
                        f"/repos/{REPOSITORY}/commits/{head_sha}/check-runs?per_page=100",
                        token,
                        items_key="check_runs",
                    )
                )
                combined_status, _ = github_get_json(f"/repos/{REPOSITORY}/commits/{head_sha}/status", token)
                should_notify, note = classify_dependency_pr(
                    full_pr,
                    commits=commits,
                    changed_files=changed_files,
                    reviews=reviews,
                    check_runs=check_runs,
                    combined_status=combined_status,
                )
            else:
                should_notify, note = classify_dependency_pr(pr, commits=commits)
        else:
            should_notify, note = classify_dependency_pr(pr)

        if should_notify:
            alerts.append((pr, note))
        else:
            skipped.append(f"#{pr['number']} {plain(pr['title'])} ({note})")

    print(f"Checked {REPOSITORY}.")
    for line in skipped:
        print(f"Skipped: {line}")

    alerts.sort(key=lambda item: item[0]["number"])
    if alerts:
        summary(format_alert(alerts))
    else:
        print("No new major or failed minor dependency PRs.")

    if os.environ.get("SCAN_ONLY", "").lower() == "true":
        pushover("users/validate")
        print("Pushover validated the configured credentials.")
        return
    if not alerts:
        return

    pushover("messages", title="Hyperbolic Chamber dependency PRs", message=format_alert(alerts, limit=1024))
    print("Pushover accepted the alert.")
    sent.update(pr["html_url"] for pr, _ in alerts)
    HISTORY.write_text(json.dumps(sorted(sent), indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    try:
        main()
    except (KeyError, OSError, ValueError, RuntimeError) as error:
        sys.exit(f"Dependency PR watch failed: {error}")
