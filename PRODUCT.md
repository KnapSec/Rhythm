# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

Primary: anyone trying to build and hold a routine — explicitly including ADHD users
(Kunal runs ADHD mode himself; reference apps in this space market to ADHD users too).
The job spans the full range from micro health nudges (hydrate, you've been sitting too
long, take a stroll, blink your eyes) through major fixed-time events (6am wake alarm,
8am gym-prep notification), plus recurring task sets on daily, weekly, or single-day-of-
week cadences (e.g. every Saturday 11am is laundry time), surfaced on a home-screen
widget showing today's routine/task list.

## Product Purpose

Keeps people in a routine by firing a heads-up notification with a small "ting" for
every scheduled activity, spanning micro health nudges through major fixed-time events.
Free, open-source, native Android. Success = the notification lands on time, every time,
and the person builds a durable routine without ever hitting a paywall, account, or
subscription.

## Positioning

100% local — no account, no cloud, no analytics, no `INTERNET` permission at all,
verifiable in the manifest rather than merely claimed. Free forever, open-source
(GPLv3), download-and-run from GitHub Releases, no credit card. No other app in this
category can truthfully make "cannot phone home" and "gamified habit-building" true at
the same time. (Pre-launch — this claim is not yet market-tested.)

## Operating Context

- Three item kinds on one model (`ItemKind`): ROUTINE (repeats, counts toward streaks),
  TASK (once or undated, disappears when done), REMINDER (any cadence, no checkbox).
- Recurring schedules include daily, weekly, and single-day-of-week patterns (e.g.
  "every Saturday 11am — laundry").
- A home-screen widget surfaces today's routine/task list (Glance-based; designed, not
  yet built — see Capabilities and Constraints).
- Alarms must survive Doze/battery optimization — reliability is a first-order product
  requirement, not infrastructure, because a nudge that lands late or not at all defeats
  the product's one job.
- Quiet hours are the app's own mechanism for not disturbing the user at night; Rhythm
  never overrides the system Do Not Disturb setting.

## Capabilities and Constraints

- No `INTERNET` permission, ever — enforced structurally, not just by policy.
- No `ACCESS_NOTIFICATION_POLICY` / no DND override, ever.
- No `fallbackToDestructiveMigration` — every schema bump ships a real migration + test.
- No long onboarding (explicitly ruled out; the ~20-step flows in reference apps are the
  anti-pattern here).
- Gamification — levels, streaks, badges, an activity grid — is built. Dedication tiers
  ("I'll do it" / "I swear" / "Pinky promise", each with its own forgiveness rule) and a
  shield ledger are designed but not yet built.
- Monetization: no paywall ships, ever, without an explicit future decision. The data
  model supports a future `EntitlementLevel` (`FREE`/`PRO`) and a shield ledger with
  `source: EARNED | GRANTED | PURCHASED`, but `PURCHASED` is never written and no billing
  code exists. Build the shape, never the feature.
- Widgets (Glance): not yet built. Open decision — which widget ships first, undecided.
- Emoji per item: user-settable, falls back to a category icon. Open decision — native
  Unicode keyboard vs. a curated ~40-emoji offline grid, undecided.
- Platform is Android only, indefinitely — no iOS/cross-platform planned. Stay native
  Kotlin + Compose; do not migrate to React Native because reference apps use it.

## Brand Commitments

Name: Rhythm. Identity: warm off-white canvas, indigo accent — draws UI/UX inspiration
from reference apps (DearMe, MyRoutine) but must not become a clone of either. Tone:
"cute, modern, well designed... but not girly" (Kunal's words). Amber is reserved
exclusively for streaks and rewards — never used for warnings or errors.

## Evidence on Hand

None. Pre-launch, no users, no beta feedback, no usage data yet. Future work must not
fabricate testimonials, review quotes, install counts, or usage claims.

## Product Principles

1. The joy IS the function — a habit app that looks safe and grey doesn't get opened,
   so it builds no habits, however correct it is under the hood.
2. Reliability is a feature, not infrastructure — a nudge that fires late in Doze has
   already failed at the one job Rhythm exists to do.
3. Privacy is structural, not promised — no `INTERNET` permission is enforced by the
   OS, not asserted by a policy page.
4. Build the shape, never the feature — monetization structure lives in the data model;
   no paywall, no billing code, ever, until explicitly decided otherwise.
5. Short, clear, one obvious next action — never a wall of identical rows (the direct
   design consequence of taking ADHD users seriously).

## Accessibility & Inclusion

ADHD users are an explicit, named audience, not an afterthought — short/clear copy, one
obvious next action, never a wall of identical rows. Baseline floor, established and not
to be relaxed: ≥48dp touch targets, readable at 200% font scale, colour never the sole
carrier of meaning, TalkBack correct, every contrast pair ≥4.5:1 (text) / ≥3:1
(graphical).
