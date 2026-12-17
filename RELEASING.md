# Releasing

Things to check before and after every release.

## Before the release

### Run integration tests

Run `./gradlew :integration-tests:integrationTest` to verify that all integration tests pass and don't surface any
surprises.

### Update icon sets

Each `frontend/silk-icons-*` module pins an upstream version with `silkIcons.version` in its `build.gradle.kts`. For
each one:

1. Bump `silkIcons.version`. Font Awesome and Lucide use release tags; Material Icons and Material Symbols use a commit
   SHA from https://github.com/google/material-design-icons.
2. Run `./gradlew :frontend:silk-icons-<set>:fetchIcons`, then `generateIcons`, and check the diff for removed or
   renamed icons, which break users.

### Kobweb IntelliJ plugin checks

For the steps in this section, clone the [Kobweb IntelliJ plugin](https://github.com/varabyte/kobweb-intellij-plugin)
(referred to as "KIP" from here on out) locally.

#### Update icon previews

KIP has a tool that generates its gutter icon previews. If any icon set changed, regenerate them, because the tool
downloads the newest upstream releases rather than the versions pinned in the earlier "Update icon sets" section.

1. In the KIP repo, run `./gradlew :tools:icon-previews-generator:generate`.
2. Skim the contact sheets in `build/icon-previews/sheets` to check that the previews look right.
3. Copy `build/icon-previews/data` into `kobweb-intellij-plugin/icon-previews/v*/` in the
   [`varabyte/data`](https://github.com/varabyte/data) repo, using the latest version folder available (e.g. `v1`).
4. Commit and push the data.

In this way, KIP users will get access to the new previews without us needing to push out a new release.

#### Update import migrations

If any top-level declarations moved to a new package since the last release, add them to
[`migrations.txt`](https://github.com/varabyte/data/blob/main/kobweb-intellij-plugin/import-migrations/v1/migrations.txt)
in the `varabyte/data` repo. KIP uses this list to offer a quick fix that rewrites the user's old imports.

To find moves, look for deprecations added since the last release whose messages tell users to change an import.

It is safe to commit and push the data, even before the release goes out. KIP only offers a migration's quick fix
once its new location exists in the user's Kobweb version.

#### Verify new project / module templates

KIP's New Project and New Module wizards don't follow Kobweb's latest release. Instead, they use the
version in `kobweb-intellij-plugin/module-templates/verified-kobweb-version.txt` in the `varabyte/data` repo. So a new
release only reaches plugin users once that file is bumped.

1. In the KIP repo, check out `main` and
   run `./gradlew :plugin:runLatestIde -Pkobweb.moduleTemplates.fetchVersionFromBranch=dev`.
2. Create a new Kobweb project (and a new module in an existing one), and check that they sync and build.

If they don't, this doesn't need to block the Kobweb release! Instead, fix the KIP codebase afterward, and publish
that fix before bumping the verified version.

### Remove old deprecated code

Before 1.0, deprecated code is removed once it's been deprecated for (at least) six months. (Our `@Deprecated` tags
don't record when something was deprecated, so use `git blame` on the annotation to find out.)

## After the release

These are steps to follow after all Kobweb artifacts are available on Maven Central and the release has been published.

### Update the verified release version

_This section completes the [project templates](#verify-new-project--module-templates) steps from before._

If the project templates worked with the new version, bump
[`verified-kobweb-version.txt`](https://github.com/varabyte/data/blob/main/kobweb-intellij-plugin/module-templates/verified-kobweb-version.txt)
to it. If they didn't, leave the file alone until a plugin release with the fix is out, then bump it.

If something breaks later, downgrade the file; no plugin release is needed.
