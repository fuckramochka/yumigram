# B02 — Gitlink freshness crosswalk

Crosswalk checked against the recorded inventory at superproject commit
`c350160e9194215f36eabc895b7c34a916b4791c`. No submodules were initialized,
updated, or fetched.

## Changes relative to `gitlinks-lock-inventory.md`

- No gitlink path or SHA delta was found. The inventory's 29 path/SHA pairs
  match the current `git ls-files -s` gitlink entries.
- `.gitmodules` defines 29 paths, exactly matching those 29 gitlink paths; no
  config-only or gitlink-only path was found.
- `git submodule status --recursive` reports all 29 entries with the `-`
  prefix, still uninitialized. No checked-out submodule HEADs are available to
  compare against the recorded gitlink SHAs.
- The superproject HEAD still matches the commit recorded in the inventory.

## Configuration detail

The two jlatexmath subsection names in `.gitmodules` are crossed relative to
their paths: section `TMessagesProj/lib/jlatexmath` maps to
`TMessagesProj_Modules/jlatexmath`, and section `TMessagesProj_Modules/jlatexmath`
maps to `TMessagesProj/lib/jlatexmath`. Both configured paths are present as
gitlinks and use the same URL and SHA. Git uses each section's `path` value for
the checkout location; this naming difference does not create a path coverage
mismatch in the observed crosswalk.

This is a metadata crosswalk only. It does not verify remote reachability,
submodule contents, internal manifests, or whether the recorded commits are
available from their remotes.
