# History sanitisation plan (prepared, not executed)

**Status:** prepared by Claude Code (AI) for Vu's final submission review. **Not executed.** The repository must not be pushed until this has been run and verified. Vu decided this on 2026-12-07 as a limited privacy exception to "no history rewriting".

## What is removed
Two literal strings that an AI-written redaction test (`MarkdownKnowledgeLoaderTest`) contained in commits `6bdbc4a` through `537cd08`:
- a 4-digit fragment of Vu's phone number
- his street name

They are fixed in `98faa0f` and later, where pattern checks replace them. Nothing else is changed: commit author e-mails stay, and the original client and project names stay (Vu's option (a)).

This file deliberately does not repeat the strings.

## Procedure (`git filter-repo`, run on a fresh clone)
1. **Make a fresh working copy:** `git clone --no-local <repo> sanitise && cd sanitise`.
2. **Write the replacement file outside the repo** (it contains the two strings; never commit it): `/tmp/careerai-redact.txt` with one line per string, `<literal>==>[REDACTED]`.
3. **Rewrite:** `git filter-repo --replace-text /tmp/careerai-redact.txt`.
   - Only blob contents change.
   - Commit messages, authors, author and committer dates, and commit order are preserved.
   - Commit hashes from `6bdbc4a` onwards change.
4. **Verify both strings are gone from every revision:** `git log -p --all | grep -c -e '<string1>' -e '<string2>'` must print `0`.
5. **Verify the build:** `./mvnw test` passes at HEAD.
6. **Fix stale hash references:** hashes quoted in `docs/*.md` (for example the alias-freeze commit) will point to pre-rewrite commits. Map them using `.git/filter-repo/commit-map` and update them in one final commit, `docs: update commit references after history sanitisation`.
7. **Record the rewrite** in `docs/ai-usage.md`: that it happened, why, which strings (described, not quoted), and the old→new hash mapping for any referenced commits.
8. **Delete the temporary file** `/tmp/careerai-redact.txt`. Only then push and tag `submission`.

## Prerequisite
`git filter-repo` must be installed (`brew install git-filter-repo`). Using `git filter-branch` instead is not recommended.
