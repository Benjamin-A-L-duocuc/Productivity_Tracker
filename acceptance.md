# Acceptance scenarios (Gherkin)

## Today

Scenario: Big-3 with priorities and indented actions
  Given 2 goals with status=active and priorities 6 and 4
  And goal A has 2 actions
  When I open Today
  Then I see 2 big-3 blocks showing "6 · 4"
  And each action appears indented under its goal

Scenario: Free-time goals collapsed by default
  Given 3 goals with status=free_time
  When I open Today
  Then the free-time accordion is collapsed
  And expanding it reveals the 3 goals

Scenario: Habits status chip
  Given morning has 4 habits and night has 3
  And 2 morning habits are checked today
  When I open Today
  Then I see "Morning 2/4 · Night 0/3"

## Big 3

Scenario: Promote when slots available
  Given 2 active goals
  And a bank goal G
  When I tap Promote on G
  Then a confirm modal appears
  And on confirm, G.status = active and I am prompted for priorities summing to 10

Scenario: Promote when slots full triggers swap
  Given 3 active goals
  When I promote a bank goal
  Then a swap modal asks which active goal to demote
  And on confirm, the chosen goal becomes bank and the new goal becomes active

Scenario: Demote requires confirm
  Given an active goal
  When I tap Remove from Big 3
  Then a confirm modal appears
  And on confirm, status = bank and priorities are rebalanced

Scenario: Priorities must sum to 10
  Given 3 active goals
  When I try to save priorities summing to 8
  Then the save is blocked and the remainder is shown

Scenario: Cap is a maximum, not a minimum
  Given 1 active goal
  Then the app does not prompt me to add more

## Goals

Scenario: Mark achieved requires honesty check
  Given an active goal
  When I tap Mark achieved
  Then the "Don't bullshit yourself" modal appears
  And on cancel, nothing changes
  And on confirm, status = achieved and the reward fires if any

Scenario: Editing requires confirm
  Given any goal
  When I edit and save
  Then a confirm modal appears before saving

Scenario: Deleting requires stronger confirm
  Given any goal
  When I tap delete
  Then a stronger confirm modal appears
  And on confirm, the goal is deleted

Scenario: No percentage completion
  Given a goal with 5 actions, 2 checked today
  When I open its detail
  Then no percentage is shown
  And I see "2 of 5 actions today" and the goal status

Scenario: Category inheritance on child creation
  Given a parent goal with categories {Study, Finance}
  When I create a child
  Then at least one of {Study, Finance} is preselected
  And I may add more categories

Scenario: Multiple categories allowed
  Given a goal
  When I assign categories {Study, Finance}
  Then both are stored

Scenario: Single parent
  Given a goal with a parent
  When I try to assign a second parent
  Then the action is rejected

## Actions

Scenario: Checking an action is friction-free
  Given an action on Today
  When I tap it
  Then it is checked and logged immediately, with no modal

Scenario: Actions hidden when parent is not active or free_time
  Given a goal in bank with actions
  When I open Today
  Then those actions are not shown

## Habits

Scenario: Checking a habit is friction-free
  Given a habit on the Habits tab
  When I tap it
  Then it is checked for today, with no modal

Scenario: Routine requires all members
  Given "Morning Routine" has 3 habits
  When 2 are checked and 1 is not
  Then the routine is not satisfied

## Gate rules

Scenario: Habit-only gate
  Given app rule for com.x requiring habit H
  When I launch com.x and H is unchecked today
  Then the overlay lists H under "Complete these to unlock:"
  When I check H
  Then the overlay dismisses and com.x opens, and gate_event(unlocked) is logged

Scenario: Routine gate
  Given app rule requiring routine "Morning Routine"
  When any member is unchecked
  Then the overlay lists the routine
  When every member is checked
  Then the app unlocks

Scenario: Action gate tied to a big-3 goal
  Given app rule requiring action A whose parent is active
  When A is unchecked today
  Then the overlay lists A
  When A is checked
  Then the app unlocks

Scenario: Action gate rejected when not tied to a big-3 goal
  When configuring a requirement with an action whose parent is not active
  Then the configuration is rejected

Scenario: Re-lock schedule
  Given an app is unlocked with relock_at 20:00
  When 20:00 passes
  Then the gate re-engages silently and gate_event(relocked) is logged

## Emergency bypass

Scenario: 5 taps required
  Given the gate overlay
  When I tap the bypass button 4 times within 2s
  Then nothing happens
  When I tap a 5th time
  Then the app unlocks immediately, bypass_event is logged, no UI is shown

Scenario: Bypass lasts for configured duration
  Given emergency bypass, default 10 minutes
  When I unlock via bypass and switch tabs or return to the app
  Then the app stays unlocked and no extra bypass_event is logged
  When the configured duration expires and requirements are still missing
  Then the gate returns silently without gate_event(relocked)

Scenario: Bypass duration is configurable
  Given Settings → Gate rules
  When I change the bypass duration to 25 minutes
  Then new bypasses last 25 minutes
  And values outside 1–120 are rejected

Scenario: Overlay shows bypass attempts left
  Given the global daily bypass quota is 3 and 1 bypass was used today
  When the overlay appears on any gated app
  Then it shows that 2 of 3 attempts are left today

Scenario: Bypass quota is shared and enforced
  Given the global daily bypass quota is 3
  When 3 bypasses are used across any gated apps today
  Then further 5-tap bypasses do nothing and the gate stays locked
  And the overlay shows no attempts left today
  When the logical day resets
  Then the attempts available return to 3

Scenario: Bypass attempts setting is configurable
  Given Settings → Gate rules
  When I change attempts per day to 5
  Then the quota is 5 for all gated apps
  And values outside 0–20 are rejected

Scenario: Bypass not surfaced
  Given N bypass events this week
  When I open the weekly review
  Then bypass events are not shown

## Calendar heatmaps

Scenario: Today heatmap reflects action checks
  Given visible actions under active and free-time goals today
  When I check 3 of 5 actions
  Then today's cell shows 60% in the 50–74% bucket
  And tapping it shows "3/5 actions (60%)"

Scenario: Habits heatmap excludes archived and not-due habits
  Given 2 due active habits, 1 archived habit, and 1 habit not scheduled today
  When I open the Habits tab
  Then today's cell total is 2
  And checking 1 due habit shows 50% in the 50–74% bucket

Scenario: Future days are blank
  Given the 52-week heatmap ends today
  Then cells after today have no shade and no counts

## Re-entry

Scenario: Hiatus prompt is non-blocking
  Given last open was 3 days ago
  When I open Today
  Then Today loads normally
  And a hiatus card appears below the fold with Bullshit / Things happened / Mix

Scenario: Mix asks for percentage
  Given the hiatus card
  When I choose Mix
  Then a single slider appears for % that was bullshit

Scenario: Answer shows self-message and logs
  When I submit the hiatus answer
  Then a self-authored message (context=hiatus) is shown
  And reflection_event(kind=hiatus) is logged

## Time windows

Scenario: Callout at 30%
  Given a goal with a 10-day window and 7 days remaining
  Then no callout appears
  When 3 days remain
  Then an inline banner appears on Today

Scenario: Suppress for short windows
  Given a goal with a 5-day total window
  Then no callout ever appears

## Weekly review

Scenario: Imbalance flag
  Given active priorities 5/3/2 and actual check ratios 2/8/0
  When I open the weekly review
  Then an imbalance flag is shown for goals 1 and 2

## Notifications

Scenario: Only one, off by default
  Given a fresh install
  Then no notifications are scheduled
  And INTERNET permission is not declared
  When I enable the 5am notification
  Then exactly one notification is scheduled daily at 05:00

## No-network

Scenario: No internet permission
  Given the app is installed
  Then android.permission.INTERNET is not declared in the merged manifest
  And no dependency transitively declares it

## Settings

Scenario: All copy editable
  Given Settings
  Then done-prompt, demote/edit/delete copy, and all message templates
    are editable and persist across restarts