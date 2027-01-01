# A02 route corpus duplicate review

Read-only review of `FEATURE_PARITY.csv` (44 rows) and
`feature-parity-route-additions.csv` (`ROUTE-21`–`ROUTE-43`, 23 rows). The
structural integrity check found no exact duplicate record, blank cell, or
duplicate ID. Source-path reuse alone does not make a row duplicate: one Java
activity often owns several distinct entry points and observable actions.

## Source overlaps and relationship

| Added row | Existing row(s) sharing a source path | Assessment |
|---|---|---|
| ROUTE-21 | ROUTE-04, ROUTE-15 | Profile QR and wallet recipient scan/share are narrower actions. Keep as children of profile/wallet navigation. |
| ROUTE-22 | ROUTE-02, ROUTE-03, ROUTE-04, CHAT-02 | Copilot has separate dock/profile/dialog/chat entry points and composer behavior. Shared launch owners; distinct flow. |
| ROUTE-23 | ROUTE-04, ROUTE-13 | Data-usage tabs/counters/reset are more specific than general data settings. Distinct child flow. |
| ROUTE-24 | ROUTE-02, ROUTE-11, CHAT-02 | Passkey operations are a privacy sub-route with a separate result contract. |
| ROUTE-25 | ROUTE-11 | Bot biometric/passcode is a specific bot-security flow, not the whole privacy settings route. |
| ROUTE-26 | ROUTE-02, CHAT-02 | Community membership-request review is a distinct list/action flow opened from dialogs. |
| ROUTE-27 | ROUTE-12 | Theme URL import/share adds URL validation and apply/cancel behavior to theme navigation. |
| ROUTE-28 | none | Distinct bot affiliate-program browsing flow. |
| ROUTE-29 | ROUTE-02 | News feed is a distinct main-tab child route. |
| ROUTE-30 | ROUTE-14 | Premium preview is an entry/eligibility owner; business settings are a distinct multi-screen configuration flow. |
| ROUTE-31 | ROUTE-02, ROUTE-13, CHAT-02 | Chat-filter membership/invite semantics specialize folder settings. |
| ROUTE-32 | ROUTE-01, ROUTE-13–16 | Proxy configuration has settings/login/deep-link ingress. Keep the target action separate from the ingress edge. |
| ROUTE-33 | ROUTE-15 | Wallet key/phrase/TON Connect/staking actions are separate children under wallet navigation. |
| ROUTE-34 | ROUTE-04 | Own-account edits are a narrower profile action than viewing a contact/profile. |
| ROUTE-35 | ROUTE-01, ROUTE-03, ROUTE-14–16 | Payment/passport destination flow reuses chat/deep-link ingress; preserve destination-specific data and cancellation outcomes. |
| ROUTE-36 | ID-01, SYSTEM-02, ROUTE-01, ROUTE-14–16, ROUTE-18 | Cross-cutting intent/manifest dispatch row. It overlaps ingress portions of multiple rows, not their destination contracts. Do not count the same launch edge twice. |
| ROUTE-37 | none | Dictation/transcription settings plus chat entry are a distinct voice flow. |
| ROUTE-38 | none | Yumigram settings/favorites/diagnostics routes are distinct settings contracts. |
| ROUTE-39 | ROUTE-05, ROUTE-06 | Group/channel administration expands the broad create/manage rows with specific member, rights, link, reaction, and request actions. |
| ROUTE-40 | ROUTE-04, ROUTE-05 | Contact creation/invite/select and group creation are related but have separate permission, identity, and cancellation results. |
| ROUTE-41 | none | Auto-delete, popup, profile-notification, privacy-user, and reaction settings are distinct preferences/lifecycle actions. |
| ROUTE-42 | ROUTE-12 | Wallpaper preview is the only direct overlap; recording, round-video, gallery, lite-mode, auto-download, and avatar construction remain distinct settings/media actions. |
| ROUTE-43 | ROUTE-20 | Statistics is the direct overlap. Post suggestions and call history/feedback are additional actions. Split or link the statistics child explicitly to avoid double counting. |

## Dedup disposition

- **No exact duplicate rows** were identified. The added rows carry different observable contracts from their broad parent/entry rows.
- **Potential double-counts are relationship-level**, especially ROUTE-36's ingress edge and ROUTE-43's statistics child. Several other rows reuse broad parents and should be represented as child routes instead of counted as additional parent coverage.
- The current CSV schema has no parent/child or additive-coverage marker. Before computing a route count, use an external mapping keyed by `id` (for example `parent_id`, `overlap_kind`, and `counting_rule`), or extend the schema in a separately reviewed change. Preserve user-visible child behavior; do not drop rows just because an entry-point class is shared.
- All 23 additions remain `NOT VERIFIED`; source overlap classification is not parity evidence. This review made no CSV changes and ran no tests or app checks.
