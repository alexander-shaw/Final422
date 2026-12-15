#!/usr/bin/env python3
"""Turns a Claude Code transcript into one readable Markdown log without personal details.

Usage: build-ai-log.py TRANSCRIPT.jsonl OUTPUT.md
"""
import json
import re
import subprocess
import sys
from datetime import datetime
from pathlib import Path
from zoneinfo import ZoneInfo

ZONE = ZoneInfo("America/Los_Angeles")
ROOT = Path(__file__).resolve().parent
EMAIL = re.compile(r"[\w.+-]+@(?!example\.com\b)[\w-]+(?:\.[\w-]+)+")


def git(*args):
    return subprocess.run(["git", "-C", str(ROOT), *args], capture_output=True, text=True).stdout.strip()


def private_names():
    """Account names are looked up at run time so this script contains none."""
    owner = re.search(r"github\.com[:/]([^/]+)/", git("remote", "get-url", "origin"))
    names = {Path.home().name, git("config", "user.name"), owner.group(1) if owner else ""}
    return sorted((n for n in names if n), key=len, reverse=True)


NAMES = private_names()


def redact(text):
    text = EMAIL.sub("[email removed]", text.replace(str(Path.home()), "~"))
    for name in NAMES:
        text = re.sub(r"(?<!\w)" + re.escape(name) + r"(?!\w)", "[name removed]", text, flags=re.I)
    return text


def text_of(content):
    if isinstance(content, str):
        return content
    return "\n\n".join(b["text"] for b in content if b.get("type") == "text")


def entries(path):
    for line in path.read_text(encoding="utf-8").splitlines():
        row = json.loads(line)
        kind, when = row.get("type"), row.get("timestamp")
        if kind == "user" and row.get("origin", {}).get("kind") == "human":
            yield when, "prompt", text_of(row["message"]["content"])
        elif kind == "attachment" and row["attachment"].get("type") == "queued_command":
            if row["attachment"].get("origin", {}).get("kind") == "human":
                yield when, "prompt", text_of(row["attachment"]["prompt"])
        elif kind == "assistant" and not row.get("isSidechain"):
            text = text_of(row["message"]["content"])
            if text.strip():
                yield when, "response", text


def format_prompt(text):
    text = re.sub(r"</?pasted_content[^>]*>", "", text)
    text = re.sub(r"(?m)^Commit draft: (.+)$", r"\n**Commit draft:** `\1`\n", text)
    text = re.sub(r"(?m)^(git .+)$", r"    \1", text)
    text = re.sub(r":\n    git", ":\n\n    git", text)
    return re.sub(r"\n{3,}", "\n\n", text).strip()


def format_response(text):
    out, fenced = [], False
    for line in text.strip().splitlines():
        if line.lstrip().startswith("```"):
            fenced = not fenced
        elif not fenced:
            line = re.sub(r"^(#{1,4}) ", r"##\1 ", line)
            # Links to local files would break outside the workspace.
            line = re.sub(r"\[([^\]]+)\]\((?!https?:)[^)]+\)", r"`\1`", line)
        out.append(line)
    return "\n".join(out)


def stamp(when):
    return datetime.fromisoformat(when.replace("Z", "+00:00")).astimezone(ZONE).strftime("%b %d, %Y, %I:%M:%S %p %Z")


def main():
    source, target = Path(sys.argv[1]), Path(sys.argv[2])
    log = sorted(entries(source), key=lambda e: e[0])
    steps = sum(kind == "prompt" for _, kind, _ in log)
    parts = [
        "# AI conversation log: Toolshop Playwright tests",
        "This is the Claude Code working conversation in order, generated from the session transcript. "
        "**Prompts keep their original wording.** The only text changed is personal information, which is marked "
        "`[email removed]` or `[name removed]`, or shortened to `~` in file paths. Headings, spacing and links were "
        "reformatted for reading.",
        "Tool commands, their raw output and automated notifications are left out. The transcript did not save some "
        "of the assistant's short progress notes, so those are missing; the longer responses describe the results, "
        "including failed attempts.",
        f"**Prompts:** {steps}  \n**Started:** {stamp(log[0][0])}  \n**Last entry:** {stamp(log[-1][0])}",
    ]
    step = 0
    for i, (when, kind, text) in enumerate(log):
        if kind == "prompt":
            step += 1
            parts += ["---", f"## Step {step}", f"### Prompt ({stamp(when)})", format_prompt(text)]
            if i + 1 < len(log) and log[i + 1][1] == "prompt":
                parts.append("*Sent while earlier work was running; answered in a later step.*")
        else:
            parts += [f"### Response ({stamp(when)})", format_response(text)]
    result = redact("\n\n".join(parts)) + "\n"

    leaks = EMAIL.findall(result) + [n for n in NAMES if re.search(r"(?<!\w)" + re.escape(n) + r"(?!\w)", result, re.I)]
    if leaks or str(Path.home()) in result:
        sys.exit("ERROR: personal details remain; log not written")
    target.parent.mkdir(exist_ok=True)
    target.write_text(result, encoding="utf-8")
    print(f"Wrote {target.name}: {steps} prompts, {len(log) - steps} responses")


if __name__ == "__main__":
    main()
