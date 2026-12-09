# Build plan (walking skeleton → full)

Each slice: build → unit tests → manual demo. Done = tests green + demo works.

1.  DB + Today (read-only, seeded fixtures)
    - Room schema mirrors schema.sql
    - Seed sample goals, actions, habits
    - Today renders big-3, indented actions, free-time accordion, habits chip
    - Test: renders fixtures exactly

2.  Actions & habits check/uncheck
    - Check/uncheck actions from Today
    - Habits tab + check/uncheck
    - No modal, no toast
    - Test: tap → row in DB; Today reflects

3.  Goal lifecycle (manual)
    - Create / edit / delete goals with confirm modals
    - Mark achieved with don't-bullshit modal
    - Achieved tab read-only
    - Test: all transitions match state-machines.md

4.  Big 3 management
    - Promote / demote with confirm + swap modal
    - Priority editor enforcing sum = 10
    - Test: cap enforced; sum enforced; swap works

5.  Categories & rewards
    - Category labels; inheritance on child creation (≥1)
    - Rewards attached; fire on achieved
    - Test: inheritance at least 1; reward fires

6.  Gate rules (config + overlay)
    - Settings → CRUD
    - Overlay on app launch
    - Requirement evaluation: habit / routine / action
    - Reject action requirement not on a big-3 parent
    - Test: each requirement type; unlock logging

7.  Emergency bypass
    - 5 taps ≤ 2s, top-left, silent
    - Test: 4 taps no-op; 5th unlocks; bypass_event logged

8.  Re-lock schedule
    - unlock_until / relock_at
    - Test: re-lock at HH:MM; day change resets

9.  Time windows
    - Set start/end on goals
    - Callout at 30% remaining, rounded, min 1 day; suppressed < 6 days
    - window_passed review
    - Test: threshold math incl. edge cases

10. Re-entry + self-messages
    - Hiatus detection (missed day)
    - Card below fold, non-blocking
    - Answer → reflection_event(kind=hiatus)
    - Message templates editable in Settings
    - Test: only after missed day; logged once

11. Weekly review + imbalance
    - Review screen
    - Imbalance calc (>25pp mismatch)
    - Test: mismatch flags

12. Notifications (single 5am, off by default)
    - Test: enabling schedules exactly one daily

13. Backup / export
    - JSON export via file picker
    - Import with confirm
    - Test: full roundtrip on all tables

14. Manifest & dependency audit
    - Assert merged manifest lacks INTERNET
    - Audit dependency tree for network modules
    - Test: automated check fails the build if INTERNET appears