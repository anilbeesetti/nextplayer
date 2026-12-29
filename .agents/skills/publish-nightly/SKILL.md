---
name: publish-nightly
description: Run the Next Player nightly (pre-release) process in anilbeesetti/nextplayer. Use whenever the user asks to prepare, publish, cut, ship, or resume a nightly, pre-release, preview, or test build of Next Player, or wants testers to try what is on main before the next stable release. Bumps the version name and code, curates release notes and the Fastlane changelog, takes the release PR through CI and merge, then publishes a GitHub pre-release and Google Play internal testing build. For stable X.Y.Z releases, use publish-stable instead.
compatibility: Git, authenticated GitHub CLI with write access, and the repository's GitHub Actions/Fastlane publishing setup.
---

# Next Player nightly

A nightly is an on-demand pre-release of the next stable version. Nothing runs on a schedule.

Read `../publish-stable/SKILL.md` first and follow its whole process: research, notes, version bump, PR, CI, merge, publisher, verification, and recovery. This file lists only the differences. Where they conflict, this file wins.

| | Example |
|---|---|
| Version name | `0.23.0-nightly.5` |
| Tag, GitHub title | `v0.23.0-nightly.5` |
| Version code | Next unused code, as for a stable release |
| PR branch | `release-0.23.0-nightly.5` |
| Publisher branch | `release/v0.23.0-nightly.5` |
| Play changelog | `<versionCode>.txt` |
| Play track | Internal testing (`internal`), not open testing |

A request to publish a nightly authorizes its PR, merge, internal upload, and public GitHub pre-release. A request to only prepare or dry-run does not authorize the later steps.

## Choose the version yourself

Do not ask for a version unless the choice is unclear. State the one you picked.

- **Base:** if `main` is already at `X.Y.Z-nightly.N`, keep `X.Y.Z`. If `main` is at a stable version, use its next minor, so `0.22.0` leads to `0.23.0`. Use another base if the user names one. It must be newer than the latest stable.
- **Counter:** one more than the highest `nightly.N` for that base across tags, releases including drafts, and `release/v*` branches. Start at 1. Resume an unfinished nightly instead of skipping its number. The exception is a nightly that needs a new upload, because Play used its code and the build cannot be recovered: move to the next number and code, and leave the failed publisher branch alone.

Stop if there are no app changes since the previous nightly or stable release, or if a stable release is in progress: an open stable release PR, a publisher run that has not finished, or a stable version without a public GitHub release. They would compete for version codes. Also check whether another release is in review on Play, because committing the nightly upload can pull it out of review and resubmit it. If one is, or you cannot tell, explain this and ask before continuing.

## Check F-Droid before starting

F-Droid reads git tags and ignores GitHub's pre-release flag. A nightly tag carries a higher version code, so F-Droid would ship it to stable users unless its config filters tags. Fetch `https://gitlab.com/fdroid/fdroiddata/-/raw/master/metadata/dev.anilbeesetti.nextplayer.yml` and confirm that `UpdateCheckMode` excludes nightlies, for example:

```yaml
UpdateCheckMode: Tags ^v[0-9]+\.[0-9]+\.[0-9]+$
```

If it does not, stop before publishing and tell the user which change `fdroiddata` needs. You can prepare the PR, but leave it unmerged so `main` does not sit at an unpublished nightly version. Continue only if the user accepts that F-Droid users may receive the nightly.

IzzyOnDroid skips releases that carry the pre-release flag, so a nightly must never be public without it.

## Write the notes

Use the same style and filtering as a stable release, with these ranges:

- **First nightly for a base:** changes since the latest stable release.
- **Later nightlies:** changes since the previous published nightly for that base. Testers already have the rest.

End with a Full Changelog link for the same range. The Play changelog covers the same range in the same short format.

## Publish

Push the exact merged commit to `release/vX.Y.Z-nightly.N`. The existing `publish.yaml` uploads it to internal testing, then creates a public GitHub pre-release.

Replace the generated notes as `publish-stable` describes. Then verify that the release is public and marked as a pre-release, its tag resolves to the merged commit, all five APKs are nonempty, and the latest stable is still GitHub's "Latest" release.

## Report

Give the version and code, PR URL and merge SHA, publisher run URL, public pre-release URL, and Play internal testing status. If anything is incomplete, name the step and the safe next action.
