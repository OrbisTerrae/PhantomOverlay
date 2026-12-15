# Project status and next steps

Updated 2026-12-15.

## Completed

PR [#2](https://github.com/OrbisTerrae/PhantomOverlay/pull/2) was merged to `master` in commit [`2922ba4`](https://github.com/OrbisTerrae/PhantomOverlay/commit/2922ba4c9990223658ae912f0445cda6fe3c638e).

The app now includes:

- More reliable SRT parsing, GPS range checks, atomic loads, and dynamically sized cue storage.
- Per-instance flight state and repeatable calculations.
- Escaped UTF-8 XML output, including safe zero-altitude and one-cue Motion FCPXML handling.
- Multi-file GPX, KML, and FCPXML export with a chosen destination, collision-safe names, per-file results, and background progress.
- A Java 21 baseline, bundled dependency, macOS app-image build, and regression checks.

## Validation

- The regression harness has 39 checks. The JAR and macOS app image both built locally; generated XML outputs were parsed during regression and sample-batch validation.
- GitHub Actions run [#15](https://github.com/OrbisTerrae/PhantomOverlay/actions/runs/49509936530) passed the Java 21 and Java 25 jobs. Its macOS packaging job was cancelled before starting. Local macOS app packaging passed, but the macOS CI job still needs a successful run.
- Sample-batch validation exported nine XML files from three GPS SRTs and rejected two metadata-only SRTs with an explanation that GPS data was missing.

## Next steps

1. Re-run the macOS packaging workflow and confirm the app-image job passes in CI.
2. Prepare a signed and notarized macOS download, then publish it as a GitHub Release.
3. Test representative generated FCPXML files in Final Cut Pro and document any format limitations.
4. Consider overwrite confirmation, batch cancellation, and remembering export preferences as usability improvements.

Items 2–4 are future product work; they do not block building or using the current app.
