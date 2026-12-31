# SPEC — Personal Goal Gate App

Single-user, Android-only, fully offline app for habit tracking, goal focus,
and gating access to selected apps behind completion of routines and actions.

## 1. Purpose
- Track habits (morning / night / other).
- Track goals in a hierarchy: big → medium → small → action.
- Maintain a strict "Big 3" active focus (1–3 medium/small goals).
- Hold a Bank of inactive goals and a free-time list (also shown on Today).
- Gate selected apps behind habit / routine / action requirements.
- Provide reflection, self-messages, and time-window callouts.
- 100% local. No network. No accounts.

## 2. Platform & constraints
- Android only.
- Manifest MUST NOT declare `android.permission.INTERNET`.
- No dependency may transitively declare INTERNET, telemetry, analytics,
  crash reporters, or update checks.
- Storage: SQLite (Room). UI: Compose recommended; framework choice free
  provided it does not add network.
- All timestamps stored as epoch ms (UTC); all dates as local `YYYY-MM-DD`.

## 3. Navigation
Bottom bar, in this order:
1. Today
2. Bank
3. Achieved
4. Habits
5. Settings

## 4. Domain model
See `schema.sql` for canonical tables. Summary:
- Category: label; many-to-many with goals (`goal_category`); optional `inherited`.
- Goal: id, title, type, parent_id, status, priority, time_window_start/end,
  time_window_reviewed, why_note, timestamps.
  - type ∈ {big, medium, small, action}
  - status ∈ {bank, active, free_time, achieved, archived}
  - single parent; multiple categories.
- Action checks: `action_check(goal_id, date)`; only when type=action.
- Habit: section ∈ {morning, night, other}, schedule_type ∈
  {daily, weekdays, weekly_count, custom}.
- Habit group (routine): named; members via `habit_group_member`.
- Habit checks: `habit_check(habit_id, date)`.
- App rule: per package; requirements via `app_rule_requirement`
  (source_type ∈ {habit, routine, action}); unlock_until, relock_at.
- Gate events: unlocked / relocked / bypassed.
- Bypass events: silent; never surfaced.
- Reflection events: hiatus / weekly_review / window_passed.
- Message templates: user-authored, contextual, editable in Settings.
- Settings: key/value.

## 5. Goal types
- **big** — long-term (months to years). Never active. Parent of medium/small.
- **medium** — week-to-month. Eligible for big-3.
- **small** — ~week. Eligible for big-3. May be child of medium or independent.
- **action** — daily checkbox. Parent must be medium or small. Cannot be
  big-3. Active only when parent is `active` or `free_time`.

No percentage completion exists on any goal. Goal state = status only.

## 6. Categories
- Labels, not a tree.
- Goal may have multiple categories.
- Child creation preselects inherited categories (at least 1 must remain).
  User may drop, keep, or add.
- No filtering or navigation by category in this version.

## 7. Big 3 (active)
- Cap is 3. 1 or 2 are valid. Never auto-promoted.
- Only `type ∈ {medium, small}` may be active.
- Each active goal MUST have a priority (0–10). Sum across active goals = 10.
- Priority split shown on Today (e.g., `5 · 3 · 2`).
- Promotion:
  - If slots < 3: confirm modal → status = active → user sets priorities
    that sum to 10.
  - If slots = 3: swap modal → choose one active to demote (to `bank`) →
    then promote.
- Demotion: confirm modal → status = bank → rebalance priorities (sum = 10).
- Editing any active goal: confirm modal.

## 8. Free-time goals
- status = free_time.
- Shown on Today inside a collapsed accordion; different color.
- Same structure as big-3, no priority requirement, unlimited count.
- Can be promoted to active (same flow as bank).
- Editable with confirm modal.

## 9. Actions
- type = action; parent must be `medium` or `small`.
- Rendered on Today indented under parent; visual weight comparable to
  parent title, distinguished by indentation and a checkbox affordance.
- Checked via `action_check(goal_id, date)`; no confirmation.
- Actions on bank/achieved/archived parents are inactive (hidden from Today).
- Actions are never promoted, never big-3, never individually achieved.
- When parent is achieved, actions become `status = archived`.

## 10. Rewards
- User-authored; attached to a goal.
- Fire when the goal is marked achieved.
- Shown in-app (snackbar / modal); dismissable.
- Sparse by design; app never suggests a reward.

## 11. Habits & routines
- Habit sections: morning, night, other (loose change).
- Routine = `habit_group` with member habits.
- Check: `habit_check` (one per habit per local date). No confirmation.
- Habits tab is the only place to manage habits and routines.
- Shows a 52-week calendar heatmap shaded by % of due active habits
  completed each logical day; archived habits excluded.

## 12. Gate rules (configured in Settings → Gate rules)
- One rule per app package.
- Rule contains ≥1 requirement and an unlock schedule.
- Requirement source:
  - `habit` — individual habit checked today.
  - `routine` — every member habit of the group checked today.
  - `action` — action checked today; the action's parent chain MUST include
    a big-3 (`active`) goal. Enforced at config time.
- Overlay trigger: launch of a gated app.
- Overlay content:
  - Top-left: bypass button (red, small).
  - "Complete these to unlock:" followed by the requirement list, each
    labeled by source.
  - Each requirement deep-links into the relevant completion flow.
  - All satisfied → overlay dismisses; log gate_event(unlocked).
- Schedule:
  - `unlock_until`: `end_of_day` | `HH:MM` | NULL (= end_of_day).
  - `relock_at`: `HH:MM` | NULL.
  - Reaching `relock_at` re-engages gate silently; log gate_event(relocked).
  - Day change resets to locked.

## 13. Emergency bypass
- Red button top-left of the gate overlay.
- Requires 5 taps within ≤ 2 seconds total.
- Unlocks immediately for a configured duration (default 10 minutes,
  configurable 1–120 in Settings → Gate rules).
- Limited to a shared daily quota of attempts across all gated apps
  (default 3 per logical day, configurable 0–20 in Settings → Gate rules).
- The overlay displays the attempts available today. At 0, the 5-tap
  bypass does nothing and the app stays locked.
- No confirmation, no modal, no toast.
- Tab changes, back presses, IME toggles, and system UI do not re-lock
  early; only the timer expiry (or a day change) does.
- On expiry, requirements are evaluated silently (no `relocked` event).
- Logs bypass_event + gate_event(bypassed).
- Never surfaced in any UI, reflection, or review, except the overlay's
  remaining-attempts line.

## 14. Today view
Top → bottom:
1. Date + "today's activity" summary (e.g., "3 of 7 actions · Morning 2/4").
2. 52-week action heatmap, shaded by % of visible actions completed.
3. Active (big-3) blocks: title, priority, actions indented beneath.
4. Free-time accordion (collapsed by default): same structure, diff color.
5. Habits chip: `Morning 2/4 · Night 0/3`.
6. Time-window banners inline at the top of their section (if any).
7. Single self-message tile (context = general).
8. Re-entry card (if hiatus detected) — below the fold, non-blocking.

Today writes: check/uncheck actions; open goal detail; deep-link from overlay.

Heatmaps: 52 logical days ending today; cell buckets by completion ratio:
no data, 0%, 1–24%, 25–49%, 50–74%, 75–99%, 100%. Tap a day to see
`completed/total` and percentage. Future cells are blank.

## 15. Re-entry after hiatus
- Trigger: last_open_date < today − 1 (yesterday missed entirely).
- Non-blocking card below the fold on Today:
  1. "You were away N days. What happened?" → Bullshit / Things happened / Mix.
  2. Mix → single slider for "% that was bullshit".
  3. Show a self-authored message (context = hiatus).
  4. Log reflection_event(kind=hiatus, payload JSON).
  5. Card disappears. Never gates entry.
- Today's smallest next action = first unchecked action of the highest-priority
  active goal; if none, first unchecked habit of morning section.

## 16. Time windows
- Optional `time_window_start` / `time_window_end` on any goal.
- Callout threshold = 30% of total window remaining,
  rounded to nearest day, minimum 1 day.
- Suppressed entirely if total window < 6 days.
- Callout = inline banner on Today and on goal detail. No push.
- On window pass: reflection_event(kind=window_passed) + optional message.

## 17. Weekly review & imbalance
- Reached from Settings, or a gentle once-per-week prompt on Today.
- Shows:
  - Actions checked across the window (default last 7 days).
  - Per active goal: declared priority vs actual check ratio.
  - Imbalance flag when declared vs actual differ by > 25 percentage points.
- No streaks. Metric is "showed up % over window."
- Dismissable without answering.

## 18. Self-messages
- Stored in `message_template`. All bodies authored by the user;
  seeded with placeholders "Edit me".
- Contexts: hiatus, morning, night, done_prompt, bypass_screen,
  demote_prompt, edit_prompt, delete_prompt, general.
- Editable any time in Settings.
- Shown:
  - hiatus → re-entry card
  - done_prompt → the "Don't bullshit yourself" modal
  - bypass_screen → gate overlay, below requirements
  - morning / night → Today, after the relevant section
  - general → single tile on Today

## 19. Notifications
- Optional single local notification at 05:00. Off by default.
- Purpose: open Today. Body is short.
- No other push notifications, ever.
- Time-window callouts and re-entry cards are in-app only.

## 20. Friction map
Modal confirmation ONLY for:

| Action | Friction |
|---|---|
| Mark goal achieved | Don't-bullshit modal |
| Promote to big-3 | Confirm modal (swap if full) |
| Demote / remove from big-3 | Confirm modal |
| Edit any goal | Confirm modal |
| Delete any goal | Confirm modal (stronger copy) |
| Emergency bypass | 5 taps ≤ 2s |

Everything else: zero friction.

## 21. Settings
- Gate rules (list/add/edit per app)
- Big-3 priorities (live editor; sum = 10)
- Habits (manage habits + routines)
- Self-messages (per context)
- Friction copy (done / demote / edit / delete prompts)
- Time windows (read-only rules: 30%, ≥ 6d)
- Notifications (toggle single 5am)
- Reflection log (list of reflection_event; filter by kind)
- Backup (export/import JSON via local file picker)

## 22. Backup
- Export: JSON dump of all tables via Android file picker (local only).
- Import: replace DB from JSON, gated by a confirm modal.