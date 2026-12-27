#!/usr/bin/env python3
"""Parse JUnit XML test results and optional Kover XML coverage into report.md."""

from __future__ import annotations

import argparse
import datetime as dt
import json
import os
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from pathlib import Path
from typing import List, Optional, Tuple


@dataclass
class FailureItem:
    suite: str
    test_name: str
    kind: str  # "FAILURE" or "ERROR"
    message: str
    details: str


@dataclass
class SuiteSummary:
    source: str
    name: str
    tests: int = 0
    failures: int = 0
    errors: int = 0
    skipped: int = 0
    time_s: float = 0.0
    issues: List[FailureItem] = field(default_factory=list)

    @property
    def passed(self) -> int:
        return max(0, self.tests - self.failures - self.errors - self.skipped)

    @property
    def status(self) -> str:
        if self.failures > 0 or self.errors > 0:
            return "FAIL"
        if self.tests == 0:
            return "EMPTY"
        return "PASS"


@dataclass
class CoverageMetric:
    metric_type: str
    covered: int
    missed: int

    @property
    def total(self) -> int:
        return self.covered + self.missed

    @property
    def pct(self) -> float:
        return (100.0 * self.covered / self.total) if self.total > 0 else 0.0


def safe_int(val: Optional[str]) -> int:
    try:
        return int(float(val or "0"))
    except ValueError:
        return 0


def safe_float(val: Optional[str]) -> float:
    try:
        return float(val or "0")
    except ValueError:
        return 0.0


def parse_junit_file(path: Path, root_dir: Path) -> List[SuiteSummary]:
    try:
        tree = ET.parse(path)
    except ET.ParseError as exc:
        rel = str(path.relative_to(root_dir)) if path.is_relative_to(root_dir) else str(path)
        return [
            SuiteSummary(
                source=rel,
                name=path.stem,
                tests=1,
                errors=1,
                issues=[
                    FailureItem(
                        suite=path.stem,
                        test_name="<xml-parse>",
                        kind="ERROR",
                        message=f"Failed to parse JUnit XML: {exc}",
                        details="",
                    )
                ],
            )
        ]

    root = tree.getroot()
    rel = str(path.relative_to(root_dir)) if path.is_relative_to(root_dir) else str(path)

    suite_elements: List[ET.Element] = []
    if root.tag == "testsuite":
        suite_elements = [root]
    elif root.tag == "testsuites":
        suite_elements = list(root.findall("testsuite"))
    else:
        return []

    summaries: List[SuiteSummary] = []
    for elem in suite_elements:
        suite_name = elem.attrib.get("name") or path.stem
        cases = list(elem.findall("testcase"))
        tests = safe_int(elem.attrib.get("tests")) or len(cases)
        failures = safe_int(elem.attrib.get("failures"))
        errors = safe_int(elem.attrib.get("errors"))
        skipped = safe_int(elem.attrib.get("skipped"))
        time_s = safe_float(elem.attrib.get("time"))

        issues: List[FailureItem] = []
        counted_fail = 0
        counted_err = 0
        counted_skip = 0

        for tc in cases:
            tc_name = tc.attrib.get("name") or "<unnamed>"
            tc_class = tc.attrib.get("classname") or suite_name
            display_name = f"{tc_class}.{tc_name}" if tc_class and tc_class != suite_name else tc_name

            for fail in tc.findall("failure"):
                counted_fail += 1
                issues.append(
                    FailureItem(
                        suite=suite_name,
                        test_name=display_name,
                        kind="FAILURE",
                        message=(fail.attrib.get("message") or "").strip(),
                        details=(fail.text or "").strip()[:1500],
                    )
                )
            for err in tc.findall("error"):
                counted_err += 1
                issues.append(
                    FailureItem(
                        suite=suite_name,
                        test_name=display_name,
                        kind="ERROR",
                        message=(err.attrib.get("message") or "").strip(),
                        details=(err.text or "").strip()[:1500],
                    )
                )
            if tc.find("skipped") is not None:
                counted_skip += 1

        if failures == 0 and counted_fail > 0:
            failures = counted_fail
        if errors == 0 and counted_err > 0:
            errors = counted_err
        if skipped == 0 and counted_skip > 0:
            skipped = counted_skip

        summaries.append(
            SuiteSummary(
                source=rel,
                name=suite_name,
                tests=tests,
                failures=failures,
                errors=errors,
                skipped=skipped,
                time_s=time_s,
                issues=issues,
            )
        )
    return summaries


def parse_kover_xml(path: Path) -> List[CoverageMetric]:
    try:
        tree = ET.parse(path)
    except ET.ParseError:
        return []
    root = tree.getroot()
    if root.tag != "report":
        return []

    metrics: List[CoverageMetric] = []
    for counter in root.findall("counter"):
        ctype = counter.attrib.get("type", "").upper()
        if ctype in {"LINE", "BRANCH", "INSTRUCTION", "METHOD", "CLASS"}:
            metrics.append(
                CoverageMetric(
                    metric_type=ctype,
                    covered=safe_int(counter.attrib.get("covered")),
                    missed=safe_int(counter.attrib.get("missed")),
                )
            )
    return metrics


def discover_xml_files(inputs: List[Path]) -> Tuple[List[Path], List[Path]]:
    junit_files: List[Path] = []
    kover_files: List[Path] = []
    seen: set[Path] = set()

    for base in inputs:
        if not base.exists():
            continue
        candidates = [base] if base.is_file() else sorted(base.rglob("*.xml"))
        for xml in candidates:
            resolved = xml.resolve()
            if resolved in seen:
                continue
            seen.add(resolved)
            try:
                head = xml.read_text(encoding="utf-8", errors="ignore")[:512]
            except OSError:
                continue
            if "<report" in head and "counter" in xml.read_text(encoding="utf-8", errors="ignore")[:4096]:
                if "kover" in str(xml).lower() or "<package" in head or "LINE" in head:
                    kover_files.append(xml)
                    continue
            if "<testsuite" in head:
                junit_files.append(xml)

    return junit_files, kover_files


def md_escape(text: str) -> str:
    return text.replace("|", "\\|").replace("\n", " ").strip()


def build_markdown(
    suites: List[SuiteSummary],
    coverage: List[CoverageMetric],
    job_statuses: dict[str, str],
    meta: dict[str, str],
) -> str:
    total_tests = sum(s.tests for s in suites)
    total_passed = sum(s.passed for s in suites)
    total_failures = sum(s.failures for s in suites)
    total_errors = sum(s.errors for s in suites)
    total_skipped = sum(s.skipped for s in suites)
    total_time = sum(s.time_s for s in suites)
    all_issues = [item for s in suites for item in s.issues]

    job_failed = any(v.lower() in {"failure", "cancelled", "timed_out"} for v in job_statuses.values())
    if total_failures > 0 or total_errors > 0 or job_failed:
        overall = "FAILED"
    elif total_tests == 0:
        overall = "NO TESTS FOUND"
    else:
        overall = "PASSED"

    lines: List[str] = []
    lines.append(f"# Piggy Ledger CI Test Report — {overall}")
    lines.append("")
    lines.append("## Run Metadata")
    lines.append("")
    lines.append("| Field | Value |")
    lines.append("| --- | --- |")
    lines.append(f"| Status | **{overall}** |")
    lines.append(f"| Timestamp (UTC) | `{dt.datetime.now(dt.timezone.utc).strftime('%Y-%m-%d %H:%M:%S UTC')}` |")
    lines.append(f"| Branch / Ref | `{md_escape(meta.get('ref', 'local'))}` |")
    lines.append(f"| Commit | `{md_escape(meta.get('sha', 'unknown')[:12])}` |")
    lines.append(f"| Trigger | `{md_escape(meta.get('event', 'local'))}` |")
    lines.append(f"| Fuzz Iterations / Property | `{md_escape(meta.get('fuzz_iterations', '100000'))}` |")
    if meta.get("run_url"):
        lines.append(f"| Workflow Run | {meta['run_url']} |")
    lines.append("")

    if job_statuses:
        lines.append("## Job Statuses")
        lines.append("")
        lines.append("| Job | Result |")
        lines.append("| --- | --- |")
        for job_name, result in job_statuses.items():
            lines.append(f"| `{md_escape(job_name)}` | `{md_escape(result)}` |")
        lines.append("")

    lines.append("## Totals")
    lines.append("")
    lines.append("| Tests | Passed | Failures | Errors | Skipped | Duration (s) |")
    lines.append("| ---: | ---: | ---: | ---: | ---: | ---: |")
    lines.append(
        f"| {total_tests} | {total_passed} | {total_failures} | {total_errors} | {total_skipped} | {total_time:.2f} |"
    )
    lines.append("")

    if coverage:
        lines.append("## Code Coverage (Kover)")
        lines.append("")
        lines.append("| Metric | Covered | Missed | Coverage |")
        lines.append("| --- | ---: | ---: | ---: |")
        for m in coverage:
            lines.append(f"| {m.metric_type} | {m.covered} | {m.missed} | {m.pct:.2f}% |")
        lines.append("")
    else:
        lines.append("## Code Coverage (Kover)")
        lines.append("")
        lines.append("_No Kover XML report found (configure the Kover Gradle plugin to enable coverage reporting)._")
        lines.append("")

    lines.append("## Per-Suite Results")
    lines.append("")
    if suites:
        lines.append("| Suite | Status | Tests | Passed | Failures | Errors | Skipped | Time (s) |")
        lines.append("| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |")
        for s in sorted(suites, key=lambda x: (x.status != "FAIL", x.name.lower())):
            lines.append(
                f"| `{md_escape(s.name)}` | **{s.status}** | {s.tests} | {s.passed} | {s.failures} | {s.errors} | {s.skipped} | {s.time_s:.2f} |"
            )
    else:
        lines.append("_No JUnit XML files were discovered._")
    lines.append("")

    lines.append("## Failures & Errors")
    lines.append("")
    if all_issues:
        for idx, issue in enumerate(all_issues, start=1):
            lines.append(f"### {idx}. [{issue.kind}] `{issue.test_name}`")
            lines.append(f"- **Suite:** `{issue.suite}`")
            if issue.message:
                lines.append(f"- **Message:** {issue.message}")
            if issue.details:
                lines.append("")
                lines.append("```text")
                lines.append(issue.details)
                lines.append("```")
            lines.append("")
    else:
        lines.append("No failures or errors recorded.")
        lines.append("")

    lines.append("## Artifacts & Notifications")
    lines.append("")
    lines.append("- **Markdown report artifact:** `piggy-ledger-report-md` (`report.md`)")
    lines.append("- **JVM unit & fuzz reports:** `jvm-reports` (JUnit XML + optional Kover XML)")
    lines.append("- **Anti-tamper & hardening audit:** `anti-tamper-reports` (`reports/anti-tamper.xml`)")
    lines.append("- **Maestro E2E reports:** `maestro-reports` (`reports/maestro.xml`)")
    lines.append("- **Firebase Test Lab Robo:** `firebase-robo-reports` (runs on `workflow_dispatch` when `GCP_SA_KEY` is configured)")
    lines.append("- **Notifications:** Relies on GitHub's native workflow notifications and `$GITHUB_STEP_SUMMARY` (no SMTP/SendGrid).")
    lines.append("")
    return "\n".join(lines)


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate report.md from JUnit and Kover XML files.")
    parser.add_argument("--input", action="append", default=[], help="Directory or XML file to scan (repeatable).")
    parser.add_argument("--output", default="report.md", help="Output markdown path.")
    parser.add_argument("--job-statuses", default="{}", help="JSON object mapping job name to status.")
    args = parser.parse_args()

    input_paths = [Path(p) for p in args.input] if args.input else [Path(".")]
    root_dir = Path.cwd()
    junit_files, kover_files = discover_xml_files(input_paths)

    suites: List[SuiteSummary] = []
    for jf in junit_files:
        suites.extend(parse_junit_file(jf, root_dir))

    coverage: List[CoverageMetric] = []
    for kf in kover_files:
        coverage.extend(parse_kover_xml(kf))

    try:
        job_statuses = json.loads(args.job_statuses)
        if not isinstance(job_statuses, dict):
            job_statuses = {}
    except json.JSONDecodeError:
        job_statuses = {}

    repo = os.getenv("GITHUB_REPOSITORY", "")
    run_id = os.getenv("GITHUB_RUN_ID", "")
    server = os.getenv("GITHUB_SERVER_URL", "https://github.com")
    run_url = f"{server}/{repo}/actions/runs/{run_id}" if repo and run_id else ""

    meta = {
        "ref": os.getenv("GITHUB_REF_NAME") or os.getenv("GITHUB_REF") or "local",
        "sha": os.getenv("GITHUB_SHA") or "local",
        "event": os.getenv("GITHUB_EVENT_NAME") or "dry-run",
        "fuzz_iterations": os.getenv("FUZZ_ITERATIONS") or "100000",
        "run_url": run_url,
    }

    report = build_markdown(suites, coverage, job_statuses, meta)
    out_path = Path(args.output)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    out_path.write_text(report, encoding="utf-8")
    print(f"Wrote {out_path} ({len(suites)} suite(s), {len(coverage)} coverage metric(s)).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
