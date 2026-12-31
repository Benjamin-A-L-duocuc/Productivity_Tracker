# Locked decisions (ADRs)

- D1.  Android only. No iOS, no web, no desktop.
- D2.  Hard no-network. Manifest excludes INTERNET. Dependencies audited.
       No telemetry / analytics / crash reporters / update checks.
- D3.  Local SQLite via Room. No cloud, no accounts.
- D4.  Big-3 = cap, not target. 1, 2, or 3 valid. Never auto-promote.
- D5.  Active priorities sum to 10. Enforced on promote / edit. Live remainder.
- D6.  No percentage completion on goals. Actions checked individually.
       Goal state = status only.
- D7.  Categories are labels, not a tree. No filtering / navigation by category.
- D8.  Single parent per goal; multiple categories allowed.
- D9.  Friction only on the listed actions (SPEC §20). Everything else
       is zero-friction.
- D10. Emergency bypass = 5 taps in ≤ 2s, top-left, silent, for a
       configurable duration (default 10 min, 1–120). Shared daily quota
       across all gated apps (default 3 per logical day, 0–20), shown on the
       overlay; at 0 the bypass is disabled. Never surfaced in review or
       reflection. Expiry re-evaluates requirements silently.
- D11. No freeze / skip days. Streaks are not a metric. Metric is
       "showed up % over window."
- D12. Time-window callout = 30% remaining, rounded to nearest day, min 1
       day. Suppressed if total window < 6 days.
- D13. Habits live on their own tab. Goals do not own habits; gate rules
       reference habits.
- D14. Gate rules live in Settings, not on habit or goal detail.
- D15. Today is read-mostly. Structural changes via Bank / Settings.
- D16. All copy editable in Settings. Done-prompt, demote/edit/delete copy,
       and self-messages are data, not code strings.
- D17. Re-entry is post-return, not pre-return. Never gate Today on the
       hiatus prompt.
- D18. Single optional notification at 05:00, off by default. No others.
- D19. Rewards are user-authored and sparse. App never suggests rewards.
- D20. Backups via local file picker only. No network transfer.
- D21. Actions must belong to medium or small goals. Never to big goals.
- D22. Gate action requirements must reference an action whose parent chain
       includes a big-3 goal. Enforced at config time.
- D23. Demote returns to Bank by default. Priority rebalance enforced.
- D24. Calendar heatmaps show the last 52 logical days as shaded cells:
       completion % of due active habits on Habits, and of visible actions
       on Today. Archived habits and hidden actions are never counted.
       Buckets: no data, 0%, 1–24%, 25–49%, 50–74%, 75–99%, 100%.