#!/bin/bash
# Puts the A10s' platform patches on a synced LineageOS tree, and takes them off again.
# Run from the top of the tree:
#
#   bash device/samsung/a10s/patches/apply-patches.sh --check   only test, change nothing
#   bash device/samsung/a10s/patches/apply-patches.sh           switch the tree to the A10s
#   bash device/samsung/a10s/patches/apply-patches.sh --back    switch it back
#
# WHY a switch: the tree is shared with other phones, whose patches change the same projects
#   (some even the same lines). Every patched project gets its own branch, $BRANCH, that
#   starts at the commit the repo manifest asks for. The branch or commit it was on before is
#   written down in .repo/a10s-before and comes back with --back, with nothing lost.
# WHY a fixed git identity: git am refuses to commit without one. The patch author is kept.
# WHY no --3way: it needs the patches' pre-image blobs, which shallow (--depth=1) trees do
#   not have.
BRANCH=a10s-a16
VER=lineage-23.2

mode=apply
case "$1" in
  "") ;;
  --check) mode=check ;;
  --back) mode=back ;;
  *) sed -n '2,8p' "$0"; exit 1 ;;
esac

top=$(pwd)
base="$(cd "$(dirname "$0")" && pwd)/$VER"
saved="$top/.repo/a10s-before"
[ -d "$top/.repo" ] || { echo "run this from the top of the LineageOS tree"; exit 1; }
[ -d "$base" ] || { echo "no patch set: $base"; exit 1; }
id=(-c user.name=a10s-patches -c user.email=a10s-patches@localhost -c commit.gpgsign=false)
projects=$(cd "$base" && find . -name '*.patch' -printf '%h\n' | sed 's|^\./||' | sort -u)

# The commit the manifest wants. repo keeps it as refs/remotes/m/<manifest branch>.
manifest_rev() {
  git -C "$top/$1" for-each-ref --format='%(refname)' refs/remotes/m | head -n 1
}

# Every project must be there and clean before anything is touched.
bad=0
for proj in $projects; do
  if [ ! -e "$top/$proj/.git" ]; then
    echo "!! project missing from the tree: $proj"; bad=1
  elif [ -n "$(git --no-optional-locks -C "$top/$proj" status --porcelain --untracked-files=no)" ]; then
    echo "!! $proj has uncommitted changes; commit or reset them first"; bad=1
  elif [ -z "$(manifest_rev "$proj")" ]; then
    echo "!! $proj has no refs/remotes/m/ branch; run repo sync on it first"; bad=1
  fi
done
[ "$bad" = 0 ] || { echo "STOPPED: nothing was changed"; exit 1; }

if [ "$mode" = back ]; then
  [ -f "$saved" ] || { echo "nothing to do: the tree is not switched to the A10s"; exit 0; }
  while read -r proj ref; do
    if git -C "$top/$proj" checkout -q "$ref" --; then
      echo "   $proj -> $ref"
    else
      echo "!! could not switch $proj back to $ref"; bad=1
    fi
  done < "$saved"
  [ "$bad" = 0 ] || { echo "STOPPED: fix the lines marked !! and run --back again"; exit 1; }
  rm -f "$saved"
  echo "BACK OK: every project is where it was before"
  exit 0
fi

count=0
for proj in $projects; do
  echo "== $proj"
  wt="$top/$proj"
  rev=$(manifest_rev "$proj")
  if [ "$mode" = check ]; then
    wt=$(mktemp -d)
    git -C "$top/$proj" worktree add -q --detach "$wt" "$rev" || { echo "!! no worktree for $proj"; bad=1; continue; }
  else
    now=$(git -C "$wt" symbolic-ref -q --short HEAD || git -C "$wt" rev-parse HEAD)
    # Written down once: running the script twice must not save our own branch.
    if [ "$now" != "$BRANCH" ] && ! grep -qs "^$proj " "$saved"; then
      echo "$proj $now" >> "$saved"
    fi
    git -C "$wt" checkout -q -B "$BRANCH" "$rev" || { echo "!! could not make $BRANCH in $proj"; exit 1; }
  fi
  for p in "$base/$proj"/*.patch; do
    if ! git "${id[@]}" -C "$wt" am -q "$p"; then
      git -C "$wt" am --abort > /dev/null 2>&1
      echo "!! does not apply: ${p#$base/}"; bad=1
      break
    fi
    count=$((count + 1))
    echo "   $(basename "$p" .patch)"
  done
  if [ "$mode" = check ]; then
    git -C "$top/$proj" worktree remove --force "$wt"
    git -C "$top/$proj" worktree prune
  fi
done

if [ "$mode" = check ]; then
  [ "$bad" = 0 ] && echo "CHECK OK: all $count patches apply (nothing was changed)" \
    || { echo "CHECK FAILED: see the lines marked !! (nothing was changed)"; exit 1; }
else
  [ "$bad" = 0 ] && echo "APPLY OK: $count patches, the tree is switched to the A10s" \
    || { echo "APPLY FAILED: see the lines marked !!. Run it with --back to undo."; exit 1; }
fi
