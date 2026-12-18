# Releasing

Things to check before and after every release.

## Before the release

### Confirm versions

* See if any versions should be bumped up in `libs.versions.toml`
* See if any of the bundler versions should be upgraded (search for `NodeBundlerBlock(defaultVersion = "...")`).
* Check `README.md` badges
* Check `COMPATIBILITY.md` table

Usually by the time we release we've already bumped these versions up in previous commits, but now is a great time to
triple check.

### Verify Dokka

In the project root, run `./gradlew :tools:aggregate-docs:dokkaGenerate`
You may get an actionable error about missing projects, which looks like:

```
Execution failed for task ':tools:aggregate-docs:validateDokkaConfiguredProjects' (registered in build file 'tools/aggregate-docs/build.gradle.kts').
> The following project(s) are missing an explicit Dokka entry in `tools/aggregate-docs`:
   - projects.x
   - projects.y
   - projects.z

  Please make an explicit choice:
   - Add to `includedProjects` if public documentation should be generated.
   - Add to `excludedProjects` if this module is internal/private.
```

If so, fix it! For example, in `/tools/aggregate-docs/build.gradle.kts`, add the projects listed above _alphabetically_
into the relevant lists:
```kotlin
val includedProjects = setOf(
    /*...*/,
    projects.x,
    projects.z,
)

val excludedProjects = setOf(
    /*...*/,
    projects.y
)
```

By ensuring this step passes now, you can avoid get surprised by a failing documentation workflow on the CI after you
publish the latest version.

### Prepare the templates

This step glosses over the fact you should already have updated all `dev` templates to use `<X.Y.Z>-SNAPSHOT` (already
committed and pushed) and have tested that they work.

Before publishing, the templates directory should be set to the `main` branch, with contents identical to `dev` except
versions changed to remove their `SNAPSHOT` suffix. The current changes should be committed locally but
_not pushed yet_. (They will get pushed later, after the release artifacts are published.)

### Create a release branch

* Create a release branch, snapshotted from `dev`.
* The branch should be named like `<X.Y.Z>`.
* When published, we will create an associated tag prepended with a `v`, i.e. `v<X.Y.Z>`.
* In the release branch (not `dev`!), open `libs.versions.toml` and remove the `SNAPSHOT` suffix from the version.
* Add the `libs.versions.toml` change and the templates. The commit message should be "Update Kobweb to <X.Y.Z>"
* Push the release branch to GitHub.

### Prepare the release notes

https://github.com/varabyte/kobweb/releases/new

Use previous releases as a template for what the shape of it should look like. But in general:

* a quick intro
* a `libs.versions.toml` snippet of which versions to include
* an important note pointing to the README section about updating a project
* an optional cautionary note, before diving into sections.
* Common sections
  * Frontend: General client behavior, not covered by more specific section cases
  * Silk: Widget additions
  * Markdown: Updates related to Markdown support
  * Workers: Updates related to the Workers feature
  * Backend: Server features
  * KSP: Changes to our KSP processors
  * Gradle: High level changes related to the various Gradle plugins (e.g. changes that affect all plugins)
* Thanks! (For external contributions)
* Divider
* A link to the diff between this release and the last.

In general, we try to include bullet points that users would actually care about. If a fix is super niche, or the work,
even if very hard, should be invisible to the user, we just don't mention it.

Any links into code or the README should use the tag that the release will get published under. This means it won't
exist while you are drafting the release notes but will work right after.

We recommend starting these first, so you can continue to work on them while going through the following steps in this
document.

> [!IMPORTANT]
> When these are done, do not submit them yet. Just save the draft. They will be published after the artifacts are
> available on Maven Central.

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

## Do the release!

1. Run the [Publish Action Workflow](https://github.com/varabyte/kobweb/actions/workflows/publish.yml) against the new
   release branch with "Release" checked and "Gradle Plugin Portal" unchecked.
2. Wait for the artifacts to show up on Maven Central (this usually takes 30+ minutes).
3. Run the workflow again with only "Release" and "Gradle Plugin Portal" checked.

## After the release

These are steps to follow after all Kobweb artifacts are available on Maven Central and the release has been published.

### Push the templates

Under the `templates` dir, push any `main` commits.

### Update branches

* `main`
  * `git checkout main`
  * `git reset --hard v<X.Y.Z-1>` (i.e. reset main to the previous release tag)
    * In most cases this is a no-op, but occasionally we have misc README patch fixes made to `main` after a release.
  * `git push --force` (if changed)
    * Resetting the state like this will let us submit the new release without using `force`, so that any `Fix`
      commits should be picked up by GitHub.
  * `git reset --hard v<X.Y.Z>`
  * `git push`
* `dev`
  * `git reset --hard v<X.Y.Z>`
  * Update the `kobweb-framework` version in `libs.versions.toml` to `<X.Y.Z+1>-SNAPSHOT`
  * Commit as `Begin working on <X.Y.Z+1>` and push.

### Publish the release notes

Now is the time to publish the release notes.

Make sure to check the "Create a discussion for this release" targeting the "Announcements" forum.

### Announce it on social media

* Discord Varabyte channel
* Kobweb channel on Kotlin Slack
* (Optional) Add notes to the automatic Bluesky post

### Update the verified release version

_This section completes the [project templates](#verify-new-project--module-templates) steps from before._

If the project templates worked with the new version, bump
[`verified-kobweb-version.txt`](https://github.com/varabyte/data/blob/main/kobweb-intellij-plugin/module-templates/verified-kobweb-version.txt)
to it. If they didn't, leave the file alone until a plugin release with the fix is out, then bump it.

If something breaks later, downgrade the file; no plugin release is needed.
