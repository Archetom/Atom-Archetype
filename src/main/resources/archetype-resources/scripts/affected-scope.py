#!/usr/bin/env python3
"""Conservative working-tree selection for Atom 3.0 single-module vertical slices.

Only isolated, non-sensitive unit-test edits inside one feature's domain or app
test package select `fast` (non-Docker unit + ArchUnit tests). Production code,
adapters, platform tests, migrations, POMs, cross-feature edits, and sensitive
keywords always select `full` (including Docker Testcontainers).
"""

import pathlib
import re
import subprocess
import sys


SENSITIVE = re.compile(
    r"security|auth|permission|privilege|tenant|caller|principal|password|token|"
    r"transaction|after.?commit|cache|redis|event|repository|jdbc|sql|migration|"
    r"persist|datasource|database|testcontainers|container|integration|"
    r"architecture|boundary|spring|mockmvc|webtestclient|commandtemplate|querytemplate",
    re.IGNORECASE,
)
DOCUMENT_NAMES = {"AGENTS.md", "CLAUDE.md", "README.md", "README.en.md", "CHANGELOG.md", "llms.txt"}
TEMPLATE = "src/main/resources/archetype-resources/"
FEATURE_UNIT_TEST = re.compile(
    r"src/test/java/(.+)/features/([a-z0-9_]+)/(domain|app)/([A-Za-z0-9_/]+)\.java"
)


def git(*args):
    return subprocess.check_output(["git", *args], stderr=subprocess.DEVNULL)


def docs(path):
    return path in DOCUMENT_NAMES or path.startswith("docs/") and path.endswith(".md")


def generated_docs(path):
    return docs(path) or path.startswith(".agents/skills/") and path.endswith(".md")


def changes():
    root = pathlib.Path(git("rev-parse", "--show-toplevel").decode().strip()).resolve()
    if root != pathlib.Path.cwd().resolve():
        return None, "not-independent-git-root"
    git("rev-parse", "--verify", "HEAD")
    if git("ls-files", "--unmerged", "-z"):
        return None, "unmerged-files"
    commands = [
        ("diff", "--name-only", "--no-renames", "-z", "--"),
        ("diff", "--cached", "--name-only", "--no-renames", "-z", "HEAD", "--"),
        ("ls-files", "--others", "--exclude-standard", "-z"),
    ]
    paths = set()
    for args in commands:
        paths.update(part.decode("utf-8", "strict") for part in git(*args).split(b"\0") if part)
    return paths, "working-tree"


def contents(path):
    """Inspect working tree, index, and HEAD; deletion/rename must not hide sensitive content."""
    versions = []
    file = pathlib.Path(path)
    if file.is_symlink():
        raise ValueError("symlink")
    if file.exists():
        if not file.is_file() or file.stat().st_size > 1024 * 1024:
            raise ValueError("unsupported-file")
        versions.append(file.read_text(encoding="utf-8"))
    for revision in ("HEAD:" + path, ":" + path):
        try:
            value = git("show", revision)
        except subprocess.CalledProcessError:
            continue
        if len(value) > 1024 * 1024:
            raise ValueError("unsupported-file")
        versions.append(value.decode("utf-8", "strict"))
    return "\n".join(versions)


def select(context):
    try:
        paths, reason = changes()
        if paths is None:
            return "full", "-", reason
        if not paths:
            return "full", "-", "no-working-tree-changes"
        if any(any(ord(char) < 32 for char in path) or pathlib.Path(path).is_symlink() for path in paths):
            return "full", "-", "unsupported-path"
        if context == "archetype":
            if all(docs(path) for path in paths):
                return "docs", "-", "repository-prose-only"
            if all(docs(path) or path.startswith(TEMPLATE) and generated_docs(path[len(TEMPLATE):]) for path in paths):
                return "generate", "-", "generated-prose-only"
            return "full", "-", "archetype-code-or-unknown-change"
        if all(generated_docs(path) for path in paths):
            return "docs", "-", "application-prose-only"
        tests = [path for path in paths if not generated_docs(path)]
        slices = set()
        for path in tests:
            match = FEATURE_UNIT_TEST.fullmatch(path)
            if not match:
                return "full", "-", "production-contract-or-unknown-change"
            feature_name = match.group(2)
            layer_name = match.group(3)
            slices.add(f"features.{feature_name}.{layer_name}")
            if SENSITIVE.search(path) or SENSITIVE.search(contents(path)):
                return "full", "-", "sensitive-test-change"
        if len(slices) != 1:
            return "full", "-", "cross-slice-change"
        return "fast", slices.pop(), "single-slice-unit-tests-only"
    except (OSError, subprocess.SubprocessError, UnicodeError, ValueError):
        return "full", "-", "git-or-file-state-unavailable"


if __name__ == "__main__":
    if len(sys.argv) != 2 or sys.argv[1] not in {"archetype", "application"}:
        print("full - unknown-project-context")
    else:
        print(*select(sys.argv[1]))
