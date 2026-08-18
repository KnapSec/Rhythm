# Security Policy

## Rhythm's privacy/security model, in one paragraph

Rhythm has no `INTERNET` permission — the manifest declares no network permission of
any kind, verifiable by anyone with `aapt2 dump permissions <apk>`. There is no server,
no account, no analytics SDK, and no telemetry. All data (routines, tasks, reminders,
completion history, settings) stays in this app's private Room database and DataStore
on the device. That structurally rules out an entire class of vulnerability (server-side
data breaches, account takeover, man-in-the-middle) by construction, not by policy.

The remaining realistic attack surface is local: the APK itself, the exported/non-exported
components in `AndroidManifest.xml` (alarm and notification broadcast receivers), the
Room database, and the app's dependency supply chain.

## Supported versions

Rhythm is pre-1.0 and does not yet have a release branching or backport policy. Security
fixes land on `main`; please use the latest release from GitHub Releases.

## Reporting a vulnerability

**Please do not open a public GitHub issue for a security vulnerability.**

Use GitHub's private vulnerability reporting for this repository: go to the **Security**
tab → **Report a vulnerability**. This opens a private advisory visible only to the
maintainer and you, and is GitHub's own recommended channel for exactly this — it does
not require guessing at a contact email that may go unread.

Please include:
- The Rhythm version (or commit hash) affected.
- Steps to reproduce, and what you'd expect to happen instead.
- The realistic impact — what an attacker could actually do with it, and what access
  they'd need (e.g. physical device access, a malicious co-installed app, a crafted
  intent).

## What's explicitly out of scope

- Reports that require root access or a device the attacker already fully controls —
  Rhythm's threat model, like nearly every Android app's, assumes the OS sandbox holds.
- Social engineering, physical device theft, or anything not specific to Rhythm's code.
- Missing security headers, CSP, or other web-app concerns — Rhythm has no web surface.

## Response

This is a solo/small-team open-source project without a dedicated security team or SLA.
Reports will be acknowledged and triaged as soon as reasonably possible; there is no
bug bounty program.
