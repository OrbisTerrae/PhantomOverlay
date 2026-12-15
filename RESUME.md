# Phantom Overlay development handoff

Updated 2026-12-15.

## Current state

- Work is on `codex/app-improvements`; pull request [#2](https://github.com/OrbisTerrae/PhantomOverlay/pull/2) remains open.
- Latest local code commit: `1a9eeca` (`Isolate SRT flight state per instance`).
- The matching change is pushed to GitHub as `8ea4e60270f57635ea719e9ad5715b3a97cf8cd4`. The local and remote commit IDs differ because the GitHub connector created the remote commit directly.
- GitHub Actions run 10 for that remote commit completed successfully.
- Do not merge unless requested.

## What changed

Each `SRT` now owns its parsed flight data and statistics. The UI and batch exporter use their own `SRT` instance, preventing flights or statistics from leaking between separate app windows/export jobs. Regression coverage checks the instance isolation.

## Verification

On this Mac, Ant 1.10.17 is available at `/private/tmp/apache-ant-1.10.17/bin/ant`. These commands completed successfully:

```sh
/private/tmp/apache-ant-1.10.17/bin/ant -q -Dbuild.dir=/private/tmp/app-isolation-build -Ddist.dir=/private/tmp/app-isolation-dist clean test-regression jar
/private/tmp/apache-ant-1.10.17/bin/ant -q -Dbuild.dir=/private/tmp/app-isolation-build -Ddist.dir=/private/tmp/app-isolation-dist clean test-regression "Phantom Overlay"
```

The regression harness now contains 39 checks. The app image launcher was generated. `git diff --check` passed. Compilation emits existing deprecation/unchecked warnings in `FileDrop.java` and the Swing UI.

## Resume checklist

1. Review PR #2. The user has not asked to merge it.
2. The checkout has unrelated pre-existing modified build/NetBeans files and untracked sample/export artifacts. Do not stage them without checking with the user. The SRT isolation code and regression test were committed separately from that clutter.

## Archive

The source archive is generated from the final committed Git tree (so untracked sample exports are excluded): `/private/tmp/PhantomOverlay-source.tar.gz`.
