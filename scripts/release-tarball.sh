#!/usr/bin/env bash
#
# Build a clean community-edition release tarball with `git archive`.
#
# `git archive` packages ONLY version-controlled files at the given ref, so the
# artifact never contains your local working tree: no .env, no build output, no
# node_modules/target/dist, no .gitignored AI working memory. This is the
# supported way to publish a community-edition snapshot — do NOT zip the working
# directory.
#
# Usage:
#   scripts/release-tarball.sh [ref] [outdir]
#     ref      git ref (tag / branch / commit) to archive   [default: HEAD]
#     outdir   output directory for the tarball             [default: release]
#
# Examples:
#   scripts/release-tarball.sh                 # archive HEAD
#   scripts/release-tarball.sh v1.0.0          # archive a release tag
#
set -euo pipefail

REF="${1:-HEAD}"
OUTDIR="${2:-release}"

cd "$(git rev-parse --show-toplevel)"
NAME="$(basename "$(pwd)")"
VERSION="$(git describe --tags --always "$REF" 2>/dev/null || git rev-parse --short "$REF")"
PREFIX="${NAME}-${VERSION}/"
TARBALL="${OUTDIR}/${NAME}-${VERSION}.tar.gz"

mkdir -p "$OUTDIR"

if [ "$REF" = "HEAD" ] && [ -n "$(git status --porcelain)" ]; then
  echo "WARN: working tree has uncommitted changes; the archive uses committed HEAD, not your working tree." >&2
fi

git archive --format=tar.gz --prefix="$PREFIX" -o "$TARBALL" "$REF"

# Safety net: a public release must never carry secrets, personal AI memory, or
# local build/runtime artifacts. git archive already excludes untracked/ignored
# files, but assert it here so a future mistracked file fails the release loudly.
listing="$(tar -tzf "$TARBALL")"
bad="$(printf '%s\n' "$listing" \
  | grep -E '(^|/)(\.env(\.|$)|\.claude/memory/|\.auth/|asset-data/|test-results/|node_modules/|target/|dist/)' \
  | grep -vE '\.env\.(example|template|sample)$' || true)"
if [ -n "$bad" ]; then
  echo "ERROR: release archive contains paths that must not ship:" >&2
  printf '  %s\n' "$bad" >&2
  rm -f "$TARBALL"
  exit 1
fi

count="$(printf '%s\n' "$listing" | grep -c .)"
echo "✓ ${TARBALL}  (${count} entries)"
echo "  top level:"
printf '%s\n' "$listing" \
  | sed "s#^${PREFIX}##" \
  | awk -F/ 'NF>1 {print $1"/"} NF==1 && $1!="" {print $1}' \
  | sort -u | sed 's/^/    /'
