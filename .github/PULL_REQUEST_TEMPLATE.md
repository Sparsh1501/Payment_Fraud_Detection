<!--
Thanks for the contribution! Please fill in the sections below so reviewers
can understand and verify your change.
-->

## Summary

<!-- One or two sentences describing what this PR does. -->

## Motivation

<!-- Why is this change needed? Link issues with `Closes #123` if applicable. -->

## Changes

<!-- Bullet list of the most significant changes. -->

-

## How was this tested?

- [ ] `./gradlew build` passes locally (Java unit tests)
- [ ] `pytest -q` passes locally (Python tests)
- [ ] `./gradlew integrationTest` passes locally (Testcontainers, Docker required)
- [ ] Manual verification via `POST /api/v1/simulate`
- [ ] Other (describe):

## Checklist

- [ ] I read [CONTRIBUTING.md](../CONTRIBUTING.md).
- [ ] My commit messages follow Conventional Commits.
- [ ] I added tests for new behaviour / a regression test for the fix.
- [ ] I updated documentation (README, code comments, OpenAPI annotations).
- [ ] If I changed the ML feature contract, I kept Java + Python in sync
      and re-trained the model.
- [ ] I did **not** commit secrets, real customer data, or large model
      artifacts.

## Screenshots / logs (optional)

<!-- Helpful for UI/dashboard or metric changes. -->
