## Summary

<!-- Briefly describe what changed and why. -->

Fixes #

## Type of Change

- [ ] `feat` — new feature
- [ ] `fix` — bug fix
- [ ] `docs` — documentation only
- [ ] `refactor` — code restructuring without behavior change
- [ ] `chore` — build, dependencies, or repository maintenance

## Screenshots (UI or Widget Changes)

<!-- Attach before/after screenshots for Compose UI or Glance widget changes (include both light and dark themes if relevant). -->

## Checklist

- [ ] Follows Conventional Commits (`feat(scope): ...`, `fix(scope): ...`)
- [ ] `./gradlew test assembleDebug` passes locally
- [ ] Does not manually hardcode `versionCode` in Gradle files
- [ ] No secrets, router passwords, tokens, keystores, or `local.properties` included
- [ ] User-facing strings live in `res/values/strings*.xml` (and `res/values-in/strings*.xml` when applicable)
- [ ] If widgets changed: checked both `OduCompactWidget` and `OduDetailedWidget`
- [ ] If radio write payloads changed: verified with `UbusPayloadsTest`
