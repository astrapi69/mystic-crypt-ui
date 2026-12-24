# Implementation Workflow

## Session start

1. Review recent changes: `git log --oneline -10`.
2. Run `make test` (establish a green baseline) unless the session is docs-only.
3. Only then start on the task.

Fresh-worktree precondition: a new `git worktree add` has no build state; the first
`make test` there does the full Gradle build. Never mask exit codes with `| tail`; after
every commit verify HEAD moved (`git log -1`) — a hook can roll a commit back while
printing "Passed".

## Two hands on the same branch

`git pull --ff-only` before every merge and before every push. The maintainer also merges
pull requests on GitHub, so `develop` can move while a local merge is being prepared - it
did, and the push was rejected mid-merge. The repair is to reset onto the remote and
verify the content arrived, never to force. Two hands on a branch are normal; two hands
without a sync are how a merge silently loses a commit.

The other half of the same rule is the maintainer's: say when a pull request is merged in
the browser.

**A merge goes through the pull request** - `gh pr merge` or the button - never by pushing
the branch head onto `develop`. A pushed head puts the content there while the pull
request stays open and unmerged: no CI run on the merged state, no record that the change
arrived through review, and a comment afterwards rescues the trail but not the missing
run. One way in also removes the collision above, because there is then only one place
where `develop` moves. It waits for every check develop's branch protection requires, including one that has
not reported yet - a codecov status arriving after the merge is how mystic-crypt#183 reached develop
unchecked; in the libraries `gh pr merge --auto --merge` lets GitHub do the same waiting (#493).

**A merge does not move the branch somebody is standing on.** `scripts/merge-pr.sh` waits for CI,
which can take as long as CI takes, and it used to end by checking out `develop` in whatever tree it
was started from. Started in the background, it moved HEAD under work in progress and the next commit
landed on `develop` (#340). It now leaves HEAD alone, and `scripts/update-local-branch.sh` brings
the local target up wherever it is checked out, except in a worktree with uncommitted changes, which
it leaves as it is and names (#543). The general form: a long-running command that changes the checkout is a second
pair of hands in the same tree, and the fix is to take the checkout out of it, not to remember not to
work meanwhile.

**Chain with `&&`, never `;`.** A merge that fails must stop the branch deletion behind
it. `;` ran that deletion twice today and closed a pull request each time (#299, #312).
This is `never mask exit codes` in the other direction: a failure that prevents the
following steps is the wanted outcome, not an inconvenience.

## Order for new features

1. Check whether the feature belongs in a plugin or in the core (architecture.md).
2. Look at existing patterns (e.g. how `plugins/file-crypt-plugin` is structured).
3. Model/support layer first (testable without Swing), TDD per tdd.md.
4. UI wiring (panel, action, menu contribution).
5. CLI capability goes into the mystic-crypt library first, then is consumed here.
6. Unit + integration tests; for every user-visible UI change at least one e2e UI test
   (the `*UiTest` suites automate what the manual plan would otherwise carry; what only a
   human can check goes as a numbered case into the topic file of the manual test plan that
   `docs/manual-tests/testplan-mystic-crypt-ui.md` lists).
7. Conventional commit, push, PR against `develop` (PR-PFLICHT).

## Order for new plugins

1. Scaffold `plugins/{name}-plugin/` following an existing plugin.
2. Wire the Makefile target `plugin-{name}` + `plugins:` aggregate, the izpack installer
   config, and the test framework in the same change.
3. Submenu + settings (visible or INTERNAL, architecture.md), tests, e2e test.

## Not allowed (AI-specific)

- Introduce new dependencies without asking first.
- Change architectural decisions (vault format, plugin mechanism, persistence) without
  asking.
- Change mystic-crypt / crypt-data library code from inside this repo (separate repos,
  separate release cycles).
- Generate code "for later". Only what is needed now.
- Delete, comment out, weaken, or `@Disabled` existing tests to make `make test` green.
- Hand-roll crypto where the libraries provide it.
- In autonomous mode, guess when something is unclear. Stop and document the
  uncertainty instead.
