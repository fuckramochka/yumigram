# B04 — local workflow revision binding

**Local result: workflow source can be tied to the reported T32 source commit, but the Git checkout contains no raw GitHub Actions run record for #315.** This review used local refs and object history only; no API call, artifact download, or APK inspection was made.

## Locally verifiable source identity

- Current checkout HEAD is `c350160e9194215f36eabc895b7c34a916b4791c`, the T32 commit named by the masterplan and artifact-baseline note.
- Local history records the latest change to `.github/workflows/build.yml` as commit `53756b2a26e8ff94acd2f0c947eef6959c257ed9`, authored/committed `2026-12-13T23:17:04Z` (`Make APK checksum generation fail safely`). It is an ancestor of HEAD.
- The current workflow is blob `d210f7e8fa434de3a5003606f9fa5b111064c3a1`. `git hash-object .github/workflows/build.yml` and `git rev-parse HEAD:.github/workflows/build.yml` both return that blob, so the working file matches the committed object and has no local content delta.
- Local log output shows no later commit changing this workflow between `53756b2...` and T32. Thus, if the masterplan's reported run #315 head SHA `c350160...` is correct, the checked-in workflow revision at that SHA is the same source blob documented in `b04-ci-artifact-scope.md`.

## Not present in the local repository

- No raw Actions metadata record for run number 315 / ID `53116465856`: event, attempt, `head_sha`, resolved workflow path/ref, artifact IDs, artifact names, creation/expiry, or uploaded archive digests.
- No evidence that the logged named artifact lookups used the artifact name from the workflow at run #315. The source name is `Yumigram-arm64-v8a` for normal builds and `Yumigram-plugin-test-arm64-v8a` for plugin-test builds.
- No APK or `.apk.sha256` sidecar bytes to hash, inspect, or bind to a local release.
- A successful current source-level workflow definition is not proof that its steps completed in the historical run. The masterplan/artifact-baseline text is the only local record of #315 job/step completion; it is not the API response or artifact payload.

## B04 disposition

Keep the source conclusion narrow: the workflow at the reported T32 head defines an APK+checksum artifact with a known name/path. The local Git evidence does not prove the historical run record or current retention state. B04 remains **PARTIAL** until raw APK bytes are obtained with provenance and the size/digest are independently recomputed. Do not infer J02/J09 install, signer, manifest, ELF, reproducibility, or release evidence from the commit history.
