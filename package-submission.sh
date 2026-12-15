#!/bin/bash
# Builds the submission ZIP: ToolshopTest.java, the ai-logs folder and the MP4, and nothing else.
# Usage: ./package-submission.sh /path/to/video.mp4 [output.zip]
set -euo pipefail

fail() { echo "ERROR: $*" >&2; exit 1; }

ROOT="$(cd "$(dirname "$0")" && pwd)"
VIDEO="${1:-}"
OUT="${2:-$ROOT/Final422-submission.zip}"
TEST="$ROOT/src/test/java/ToolshopTest.java"
LOGS="$ROOT/ai-logs"
LOG_NAME="02-working-chat-claude-code-2026-12-14"
SESSION="00a129a6-a192-4f15-9c1e-573e00054f8f"
TRANSCRIPTS="${TRANSCRIPTS:-$HOME/.claude/projects/$(echo "$ROOT" | tr '/' '-')}"

[ -n "$VIDEO" ] || fail "give the MP4 path: ./package-submission.sh /path/to/video.mp4"
[ -s "$VIDEO" ] || fail "video not found or empty: $VIDEO"
case "$VIDEO" in *.mp4|*.MP4) ;; *) fail "not an .mp4 file: $VIDEO" ;; esac
[ "$(head -c 8 "$VIDEO" | tail -c 4)" = "ftyp" ] || fail "file has no MP4 header: $VIDEO"
[ -s "$TEST" ] || fail "missing $TEST"
[ -s "$TRANSCRIPTS/$SESSION.jsonl" ] || fail "missing transcript: $TRANSCRIPTS/$SESSION.jsonl"

# Refresh the working-chat export so it includes everything up to this run.
mkdir -p "$LOGS"
cp -p "$TRANSCRIPTS/$SESSION.jsonl" "$LOGS/$LOG_NAME.jsonl"
if [ -d "$TRANSCRIPTS/$SESSION/tool-results" ]; then
  mkdir -p "$LOGS/$LOG_NAME-tool-results"
  cp -Rp "$TRANSCRIPTS/$SESSION/tool-results/." "$LOGS/$LOG_NAME-tool-results/"
fi

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT
mkdir "$WORK/stage" "$WORK/check"
cp -p "$TEST" "$WORK/stage/ToolshopTest.java"
cp -Rp "$LOGS" "$WORK/stage/ai-logs"
cp -p "$VIDEO" "$WORK/stage/$(basename "$VIDEO")"
find "$WORK/stage" -name .DS_Store -delete

(cd "$WORK/stage" && zip -qrX "$WORK/submission.zip" .)

# Verify by reopening the archive and comparing every file with what was staged.
unzip -tq "$WORK/submission.zip"
unzip -q "$WORK/submission.zip" -d "$WORK/check"
diff -r "$WORK/stage" "$WORK/check" || fail "the archive differs from the staged files"
[ "$(ls -A "$WORK/check" | wc -l)" -eq 3 ] || fail "expected exactly three top-level items"
mv -f "$WORK/submission.zip" "$OUT"

echo "Verified: $OUT"
unzip -l "$OUT"
ls "$LOGS"/01-* >/dev/null 2>&1 || echo "WARNING: no planning chat (ai-logs/01-*) is included." >&2
