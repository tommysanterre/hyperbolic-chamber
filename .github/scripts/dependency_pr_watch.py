import json
import os
import re
import sys
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.parse import urlparse
from urllib.request import Request, urlopen

REPOSITORY = "tommysanterre/hyperbolic-chamber"
API = "https://api.github.com"
HISTORY = Path(".dependency-watch-state/seen.json")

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


def format_alert(prs, limit=None):
    lines = [f"{len(prs)} new dependency PR(s) in {REPOSITORY}"]
    included = 0
    for pr in prs:
        suffix = major_bumps(pr)
        item = f"#{pr['number']} {plain(pr['title'])}"
        if suffix:
            item += f" ({suffix})"
        if limit and len(item) > 340:
            item = item[:337] + "..."
        entry = ["", item, pr["html_url"]]
        overflow = f"\n{len(prs)} more in the workflow summary."
        if limit and len("\n".join(lines + entry + [overflow])) > limit:
            break
        lines.extend(entry)
        included += 1
    if included < len(prs):
        lines.append(f"\n{len(prs) - included} more in the workflow summary.")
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
    matches = []
    for pr in github_pages(f"{path}?state=open&per_page=100", token):
        if pr["html_url"] not in sent and dependency_update(
            pr, lambda: github_pages(f"{path}/{pr['number']}/files?per_page=100", token)
        ):
            matches.append(pr)

    print(f"Checked {REPOSITORY}.")
    matches.sort(key=lambda item: item["number"])
    if matches:
        summary(format_alert(matches))
    else:
        print("No new dependency PRs.")

    if os.environ.get("SCAN_ONLY", "").lower() == "true":
        pushover("users/validate")
        print("Pushover validated the configured credentials.")
        return
    if not matches:
        return

    pushover("messages", title="Hyperbolic Chamber dependency PRs", message=format_alert(matches, limit=1024))
    print("Pushover accepted the alert.")
    sent.update(pr["html_url"] for pr in matches)
    HISTORY.write_text(json.dumps(sorted(sent), indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    try:
        main()
    except (KeyError, OSError, ValueError, RuntimeError) as error:
        sys.exit(f"Dependency PR watch failed: {error}")
