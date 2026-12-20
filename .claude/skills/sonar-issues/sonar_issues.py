#!/usr/bin/env python3
"""Print the SonarQube Cloud findings of one pull request of sjucker/mvu-platform.

Usage: sonar_issues.py <pull-request-number>
       sonar_issues.py --local-coverage [base-ref]

Prints the analysed commit, the quality gate conditions, the open issues (sorted by file and line)
and the security hotspots to review. When the new-code coverage condition fails, it also lists the
uncovered new lines and conditions per file and how many more must be covered to pass. The project
is public, so no token is needed; if SONAR_TOKEN is set, it is sent as a bearer token.

--local-coverage estimates the same metric before a push: it takes the lines added since the merge
base with base-ref (default origin/main) and looks them up in target/site/jacoco/jacoco.xml, which
`./mvnw verify` writes. Sonar computes it the same way (lines plus conditions), so the numbers are close.
"""
import json
import math
import os
import re
import subprocess
import sys
import urllib.parse
import urllib.request

API = "https://sonarcloud.io/api"
PROJECT = "sjucker_mvu-platform"


def get(path, **params):
    url = f"{API}/{path}?{urllib.parse.urlencode(params)}"
    request = urllib.request.Request(url)
    token = os.environ.get("SONAR_TOKEN")
    if token:
        request.add_header("Authorization", f"Bearer {token}")
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def local_head():
    try:
        return subprocess.run(["git", "rev-parse", "HEAD"], capture_output=True, text=True, check=True).stdout.strip()
    except (OSError, subprocess.CalledProcessError):
        return None


def path_of(component):
    return component.split(":", 1)[-1]


def period_value(measure):
    periods = measure.get("periods")
    value = periods[0].get("value") if periods else measure.get("value")
    return float(value) if value is not None else 0.0


def ranges(numbers):
    """Formats [3, 4, 5, 9] as '3-5, 9'."""
    parts = []
    for n in sorted(numbers):
        if parts and n == parts[-1][1] + 1:
            parts[-1][1] = n
        else:
            parts.append([n, n])
    return ", ".join(str(a) if a == b else f"{a}-{b}" for a, b in parts)


def needed(threshold, to_cover, uncovered):
    """How many more lines or conditions must be covered to reach the threshold (in percent)."""
    return int(max(0, math.ceil(threshold / 100 * to_cover) - (to_cover - uncovered)))


def print_coverage(pr, threshold):
    metrics = "new_lines_to_cover,new_uncovered_lines,new_conditions_to_cover,new_uncovered_conditions"
    total = {m["metric"]: period_value(m)
             for m in get("measures/component", component=PROJECT, pullRequest=pr, metricKeys=metrics)
             ["component"]["measures"]}
    to_cover = total.get("new_lines_to_cover", 0) + total.get("new_conditions_to_cover", 0)
    uncovered = total.get("new_uncovered_lines", 0) + total.get("new_uncovered_conditions", 0)
    print(f"\nNew code to cover: {int(total.get('new_lines_to_cover', 0))} lines "
          f"({int(total.get('new_uncovered_lines', 0))} uncovered), "
          f"{int(total.get('new_conditions_to_cover', 0))} conditions "
          f"({int(total.get('new_uncovered_conditions', 0))} uncovered); "
          f"{needed(threshold, to_cover, uncovered)} more lines/conditions must be covered for {threshold:g}%")

    files = []
    page = 1
    while True:
        result = get("measures/component_tree", component=PROJECT, pullRequest=pr, qualifiers="FIL",
                     metricKeys="new_uncovered_lines,new_uncovered_conditions", ps=500, p=page)
        for component in result["components"]:
            values = {m["metric"]: period_value(m) for m in component["measures"]}
            if values.get("new_uncovered_lines") or values.get("new_uncovered_conditions"):
                files.append((values.get("new_uncovered_lines", 0) + values.get("new_uncovered_conditions", 0),
                              component["path"]))
        if page * 500 >= result["paging"]["total"]:
            break
        page += 1
    files.sort(key=lambda f: (-f[0], f[1]))
    print(f"Files with uncovered new code: {len(files)}")
    for _, path in files:
        lines = get("sources/lines", key=f"{PROJECT}:{path}", pullRequest=pr)["sources"]
        missed = [line["line"] for line in lines if line.get("isNew") and line.get("lineHits") == 0]
        partial = [f"{line['line']} ({line.get('coveredConditions', 0)}/{line['conditions']})" for line in lines
                   if line.get("isNew") and line.get("conditions", 0) > line.get("coveredConditions", 0)
                   and line.get("lineHits", 0) > 0]
        print(f"  {path}")
        if missed:
            print(f"    uncovered lines: {ranges(missed)}")
        if partial:
            print(f"    partly covered conditions: {', '.join(partial)}")


def added_lines(base):
    """Lines added since the merge base with base, by source path."""
    merge_base = subprocess.run(["git", "merge-base", base, "HEAD"], capture_output=True, text=True,
                                check=True).stdout.strip()
    diff = subprocess.run(["git", "diff", "--unified=0", "--no-color", merge_base, "--", "src/main/java"],
                          capture_output=True, text=True, check=True).stdout
    added, path = {}, None
    for line in diff.splitlines():
        if line.startswith("+++ "):
            path = line[6:] if line.startswith("+++ b/") else None
        elif line.startswith("@@") and path:
            match = re.search(r"\+(\d+)(?:,(\d+))?", line)
            start, count = int(match.group(1)), int(match.group(2) or 1)
            added.setdefault(path, set()).update(range(start, start + count))
    return added


def local_coverage(base, threshold):
    import xml.etree.ElementTree as ElementTree
    report = "target/site/jacoco/jacoco.xml"
    if not os.path.exists(report):
        sys.exit(f"{report} not found: run ./mvnw verify first")
    coverage = {}
    for package in ElementTree.parse(report).getroot().iter("package"):
        for source in package.iter("sourcefile"):
            coverage[f"src/main/java/{package.get('name')}/{source.get('name')}"] = {
                int(line.get("nr")): tuple(int(line.get(k)) for k in ("mi", "ci", "mb", "cb"))
                for line in source.iter("line")}
    to_cover = uncovered = 0
    report_lines = []
    for path, lines in sorted(added_lines(base).items()):
        file_coverage = coverage.get(path, {})
        missed, partial = [], []
        for nr in sorted(lines):
            if nr not in file_coverage:
                continue
            mi, ci, mb, cb = file_coverage[nr]
            to_cover += 1 + mb + cb
            uncovered += (1 if ci == 0 else 0) + mb
            if ci == 0:
                missed.append(nr)
            elif mb:
                partial.append(f"{nr} ({cb}/{mb + cb})")
        if missed or partial:
            report_lines.append((path, missed, partial))
    percent = 100.0 * (to_cover - uncovered) / to_cover if to_cover else 100.0
    print(f"Local new-code coverage since {base}: {percent:.1f}% of {to_cover} lines/conditions; "
          f"{needed(threshold, to_cover, uncovered)} more must be covered for {threshold:g}%")
    for path, missed, partial in report_lines:
        print(f"  {path}")
        if missed:
            print(f"    uncovered lines: {ranges(missed)}")
        if partial:
            print(f"    partly covered conditions: {', '.join(partial)}")


def main():
    if len(sys.argv) in (2, 3) and sys.argv[1] == "--local-coverage":
        local_coverage(sys.argv[2] if len(sys.argv) == 3 else "origin/main", 80.0)
        return
    if len(sys.argv) != 2 or not sys.argv[1].isdigit():
        sys.exit("usage: sonar_issues.py <pull-request-number> | --local-coverage [base-ref]")
    pr = sys.argv[1]

    pull_requests = get("project_pull_requests/list", project=PROJECT)["pullRequests"]
    analysis = next((p for p in pull_requests if p["key"] == pr), None)
    if analysis is None:
        sys.exit(f"no SonarQube Cloud analysis found for pull request {pr}")
    commit = analysis.get("commit", {}).get("sha", "?")
    head = local_head()
    print(f"PR {pr} '{analysis.get('title')}' on branch {analysis.get('branch')}")
    print(f"analysed commit {commit[:7]} at {analysis.get('analysisDate')}")
    if head and not head.startswith(commit):
        print(f"NOTE: local HEAD is {head[:7]}, so the analysis may be stale (line numbers can be off, "
              f"issues may already be fixed)")

    gate = get("qualitygates/project_status", projectKey=PROJECT, pullRequest=pr)["projectStatus"]
    print(f"\nQuality gate: {gate['status']}")
    for condition in gate.get("conditions", []):
        print(f"  {condition['status']:5} {condition['metricKey']}: {condition.get('actualValue')} "
              f"({condition['comparator']} {condition.get('errorThreshold')})")

    issues = []
    page = 1
    while True:
        result = get("issues/search", componentKeys=PROJECT, pullRequest=pr, resolved="false", ps=500, p=page)
        issues += result["issues"]
        if page * 500 >= result["paging"]["total"]:
            break
        page += 1
    issues.sort(key=lambda i: (path_of(i["component"]), i.get("line", 0)))
    print(f"\nOpen issues: {len(issues)}")
    for issue in issues:
        print(f"  {path_of(issue['component'])}:{issue.get('line', '-')}  "
              f"[{issue['severity']} {issue.get('type')} {issue['rule']}] {issue['message']}")

    coverage = next((c for c in gate.get("conditions", []) if c["metricKey"] == "new_coverage"), None)
    if coverage and coverage["status"] != "OK":
        print_coverage(pr, float(coverage["errorThreshold"]))

    hotspots = get("hotspots/search", projectKey=PROJECT, pullRequest=pr, status="TO_REVIEW", ps=500)["hotspots"]
    print(f"\nSecurity hotspots to review: {len(hotspots)}")
    for hotspot in hotspots:
        print(f"  {path_of(hotspot['component'])}:{hotspot.get('line', '-')}  "
              f"[{hotspot.get('vulnerabilityProbability')} {hotspot.get('ruleKey')}] {hotspot['message']}")


if __name__ == "__main__":
    main()
