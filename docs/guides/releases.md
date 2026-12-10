# Releases

How work reaches a release: which branch a change goes to, how release branches are kept on top of `main`, and how a release is published. Migrations have their own rules for releases: [Database migrations](migrations.md).

## What it is

- **Two kinds of release.**
  - A **feature release** (`X.Y.0`) comes from a release branch `release/vX.Y.0`. New features go there, as pull requests into that branch.
  - A **fix release** (`X.Y.Z` with Z above 0) comes from `main`. Fixes go to `main` as pull requests.
- **Versions are checked.** `./toolchain.sh ci-version` runs in CI: a release branch carries its own version, `main` and its fixes carry one patch above the newest release, and no branch carries a version that is already released.
- **Each release branch has its own draft pull request** into `main`, open from the moment the branch has a commit of its own. That pull request is the release.
- **Release branches stay on top of `main`.** `./toolchain.sh release-sync` (run locally) rebases every open release branch onto `main`, renumbers the branch's own migration patch above `main`'s newest, signs the rewritten commits and pushes them with a lease; a conflict stops it and lists the files. The Release Sync workflow runs `release-sync --check` after every push and only shows on each release pull request whether it is behind. `main` reaches a release branch only this way, never by a merge.
- **Publishing is a label.** Adding the label `release` starts the Release workflow (`.github/workflows/release.yml`):
  - on the release pull request: it marks it ready, fast-forwards `main` to the branch head, tags the version and publishes the GitHub release (`./toolchain.sh release-feature <pr>`);
  - on a merged pull request into `main`: it tags `main`'s head with its version and publishes a fix release (`./toolchain.sh release-fix`).
  Nobody creates tags or GitHub releases by hand.
- **After a release.** `./toolchain.sh release-next` opens the pull request that bumps `main` to the next patch and, after a feature release, the next release branch with its version bump and its draft release pull request. The bumps are merged by hand.

## Checklist: getting a change released

1. Pick the target: a fix of something already released goes to `main` (`fix/<slug>`), a new feature to the open `release/vX.Y.0` branch (`feature/<slug>`).
2. A schema change on a release branch extends the release's one patch (see [Database migrations](migrations.md)); `./toolchain.sh ci-migration-order` runs the same check as CI.
3. Add the changelog entry in the topmost version block of `CHANGELOG.md` and `CHANGELOG.de.md` in the same pull request.
4. Before releasing a feature release: `./toolchain.sh release-check <pr>` confirms the pull request targets `main` at the right version, is unreleased, has a changelog block, has green CI on its head and that `main` can be fast-forwarded to it. It changes nothing.
5. Add the `release` label. For fixes, label the merged pull request into `main`.
6. Afterwards run `./toolchain.sh release-next`, then `release-sync` so the open release branches sit on the new `main`.

## Traps

- **Merging `main` into a release branch** breaks the fast-forward the release depends on. Use `release-sync`.
- **Rebasing and merging the release pull request by hand** is also handled (the workflow tags `main`'s head once CI passed), but the hashes on `main` then differ from the branch's.
- **A second migration patch on a release branch** fails `ci-migration-order`; add to the existing one.
- **A fix pull request into `main` without the label** is merged but not released; label it, or run the workflow by hand without a number to release the fixes on `main`.
