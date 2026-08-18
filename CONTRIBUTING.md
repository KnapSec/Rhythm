# Contributing to Rhythm

Thanks for considering a contribution. Rhythm is a small, opinionated project with a
few hard rules that exist for real reasons — read this before opening a PR, it'll save
a round-trip.

## The non-negotiables

These are load-bearing product and privacy decisions, not style preferences. A PR that
violates one of these will be asked to change regardless of how good the rest of it is.

1. **No `INTERNET` permission, ever, for any reason.** This is Rhythm's entire privacy
   guarantee and it's enforced by the manifest, not a policy. No analytics SDK, no crash
   reporter, no remote config, no network call of any kind.
2. **No `ACCESS_NOTIFICATION_POLICY` / no `setBypassDnd`.** Rhythm never overrides Do Not
   Disturb. Quiet hours (the app's own setting) is the intended answer to night-time
   reminders.
3. **No `fallbackToDestructiveMigration()`.** Every Room schema version bump ships a real
   `Migration` plus a test that runs it against the previously committed schema in
   `data/schemas/`. Silently wiping a user's history is not an acceptable failure mode
   for a local-only app with no cloud backup to fall back on.
4. **No wall-clock calls below `:app`.** `core/model`, `core/schedule`, and `data` take
   time only through an injected `java.time.Clock` — never `Instant.now()`,
   `System.currentTimeMillis()`, or `ZoneId.systemDefault()`. This is what makes the
   schedule/streak/gamification logic deterministically testable, and it's enforced by
   a Detekt `ForbiddenMethodCall` rule in CI (`./gradlew detektMain`), not just convention.
5. **`setAlarmClock()` stays the primary alarm-scheduling path.** If you're touching
   `AlarmScheduler`, read `alarm-architecture` in project memory (or ask) before changing
   the degradation ladder — this took real research to get right and the wrong choice
   silently breaks reminder delivery under Doze.

## Before you start

For anything beyond a small, obvious fix, please open an issue first describing what
you want to do. This project has a lot of "we tried the obvious thing and it was wrong
for a specific reason" history, and a quick conversation up front beats a PR that has to
be reworked or declined.

## Building and testing locally

```bash
./gradlew assembleDebug assembleRelease   # both variants must build with zero warnings
./gradlew test                             # all unit tests
./gradlew detektMain                       # static analysis, incl. the wall-clock rule
./gradlew ktlintCheck                      # formatting
./gradlew lint                             # Android lint
```

All five are required to pass — this is exactly what CI (`.github/workflows/ci.yml`)
runs on every push and PR. Pinned dependency versions live in `gradle/libs.versions.toml`,
which has comments explaining *why* each one is pinned where it is — read them before
bumping anything, several of the newest-looking versions silently require a higher
`compileSdk` than this project currently targets.

### Pre-existing findings

`detekt-baseline-*.xml` and `app/lint-baseline.xml` snapshot findings that predate a
tool being wired into CI — they let CI fail on **new** issues without demanding every
pre-existing one be fixed as the price of adding a check. Don't add new entries to a
baseline to make your own PR pass; fix the finding, or ask if you think it's a false
positive (a few are — see the comments in `.editorconfig` and `Notifier.kt` for examples
of documented, deliberate suppressions rather than silent baseline additions).

## Code style

Formatting is enforced by ktlint (`./gradlew ktlintFormat` to auto-fix). `.editorconfig`
documents which of ktlint's default rules are deliberately disabled and why — mostly
wrapping/trailing-comma opinions that disagree with this codebase's existing,
internally-consistent hand-formatting, not because formatting doesn't matter.

Beyond that: match the surrounding file's style. Comments explain *why*, not *what* —
a comment describing what a line of code obviously does is a sign to delete the comment,
not add detail to it.

## Sign off your commits (DCO)

Every commit must include a `Signed-off-by` line, added automatically with:

```bash
git commit -s -m "Your commit message"
```

This certifies the following (the [Developer Certificate of Origin](https://developercertificate.org/)):

```
Developer Certificate of Origin
Version 1.1

Copyright (C) 2004, 2006 The Linux Foundation and its contributors.

Everyone is permitted to copy and distribute verbatim copies of this
license document, but changing it is not allowed.


Developer's Certificate of Origin 1.1

By making a contribution to this project, I certify that:

(a) The contribution was created in whole or in part by me and I
    have the right to submit it under the open source license
    indicated in the file; or

(b) The contribution is based upon previous work that, to the best
    of my knowledge, is covered under an appropriate open source
    license and I have the right under that license to submit that
    work with modifications, whether created in whole or in part
    by me, under the same open source license (unless I am
    permitted to submit under a different license), as indicated
    in the file; or

(c) The contribution was provided directly to me by some other
    person who certified (a), (b) or (c) and I have not modified
    it.

(d) I understand and agree that this project and the contribution
    are public and that a record of the contribution (including all
    personal information I submit with it, including my sign-off) is
    maintained indefinitely and may be redistributed consistent with
    this project or the open source license(s) involved.
```

## License

Rhythm is licensed under GPL v3 (see `LICENSE`). By contributing, you agree your
contribution is licensed under the same terms.

## Reporting a security issue

Please don't open a public issue — see `SECURITY.md`.
