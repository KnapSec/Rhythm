## What does this change and why?

## Checklist

- [ ] `./gradlew assembleDebug assembleRelease test detektMain ktlintCheck lint` all pass locally
- [ ] Commits are signed off (`git commit -s`) — see `CONTRIBUTING.md`
- [ ] No new `INTERNET`-capable permission, no `ACCESS_NOTIFICATION_POLICY`, no `fallbackToDestructiveMigration`
- [ ] Any Room schema change ships a real `Migration` + a test against the committed previous schema
- [ ] No wall-clock calls (`Instant.now()`, `currentTimeMillis()`, `systemDefault()`) added below `:app`
