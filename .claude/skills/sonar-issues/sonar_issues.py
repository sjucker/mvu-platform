#!/usr/bin/env python3
"""Print the SonarQube Cloud findings of one pull request of sjucker/mvu-platform.

Usage: sonar_issues.py <pull-request-number>

Prints the analysed commit, the quality gate conditions, the open issues (sorted by file and line)
and the security hotspots to review. The project is public, so no token is needed; if SONAR_TOKEN
is set, it is sent as a bearer token.
"""
import json
import os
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


def main():
    if len(sys.argv) != 2 or not sys.argv[1].isdigit():
        sys.exit("usage: sonar_issues.py <pull-request-number>")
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

    hotspots = get("hotspots/search", projectKey=PROJECT, pullRequest=pr, status="TO_REVIEW", ps=500)["hotspots"]
    print(f"\nSecurity hotspots to review: {len(hotspots)}")
    for hotspot in hotspots:
        print(f"  {path_of(hotspot['component'])}:{hotspot.get('line', '-')}  "
              f"[{hotspot.get('vulnerabilityProbability')} {hotspot.get('ruleKey')}] {hotspot['message']}")


if __name__ == "__main__":
    main()
