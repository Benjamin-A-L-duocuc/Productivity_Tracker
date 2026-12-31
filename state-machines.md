# State machines

## Goal lifecycle

| State | Event | Next state | Side effects |
|---|---|---|---|
| bank | promote | active | confirm; set priority; if 3 active → swap modal; priorities must sum to 10 |
| bank | set_free_time | free_time | none |
| free_time | promote | active | same as bank promote |
| free_time | set_bank | bank | none |
| active | demote | bank | confirm; rebalance priorities (sum = 10) |
| active | mark_achieved | achieved | don't-bullshit modal; reward fires; slot freed |
| bank | mark_achieved | achieved | don't-bullshit modal; reward fires |
| free_time | mark_achieved | achieved | don't-bullshit modal; reward fires |
| any | edit | same | confirm |
| any | delete | (deleted) | stronger confirm |
| achieved | un_archive | bank | confirm |
| (parent becomes achieved) | — | archived | children with status != achieved → archived |

Invariants:
- count(status = active) ≤ 3
- active ⇒ priority != NULL AND type ∈ {medium, small}
- sum(priority where status = active) = 10 (including empty: 0 active → no sum)
- action goals have parent of type ∈ {medium, small}

## App rule (per package, per day)

| State | Event | Next state | Side effects |
|---|---|---|---|
| locked | all requirements satisfied | unlocked | log gate_event(unlocked) |
| locked | 5-tap bypass (attempts left) | unlocked (bypass, timed) | consume global daily attempt; log bypass_event with expiry; log gate_event(bypassed); schedule relock |
| locked | 5-tap bypass (no attempts left) | locked | no-op; overlay shows 0 attempts left |
| unlocked (bypass) | bypass expiry reached | locked unless requirements met | silent re-evaluation; no relocked event |
| unlocked (bypass) | tab/back/IME/system event | unchanged | no re-lock, no log |
| unlocked | relock_at reached | locked | log gate_event(relocked) |
| unlocked | day change | locked | silent |
| locked | day change | locked | silent |

## Habit check (per habit, per day)
Boolean. Checked / unchecked. Toggled any time within the day.

## Action check (per action goal, per day)
Boolean. Checked / unchecked. Toggled any time within the day.

## Gate requirement evaluation (derived)
- habit  ⇒ habit_check exists for today
- routine ⇒ every member habit_check exists for today
- action ⇒ action_check exists for today for that goal
           AND the goal's parent chain includes a big-3 (active) goal