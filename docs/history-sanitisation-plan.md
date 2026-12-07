# History sanitisation plan (dry-run verified, not yet applied)

**Status:** prepared by Claude Code (AI). Dry run done on a throwaway clone on 2026-12-07. **Not applied to this repository.** The repository must not be pushed until this has been applied and verified. Vu decided this as a limited privacy exception to "no history rewriting".

## Scope
Remove two strings from `MarkdownKnowledgeLoaderTest.java`: a 4-digit fragment of Vu's phone number and his street name.
- They were introduced in `6bdbc4a` and removed from the working tree in `98faa0f`.
- They are replaced by `[REDACTED]`.

**Kept:**
- commit messages, authors and dates, and commit order
- the author e-mail (Vu's decision)
- the original client and project names (option (a))

This file doesn't repeat the strings.

## Procedure (built-in `git filter-branch`; `git-filter-repo` is not installed)
Run this as the **last step before the first push**, after the live evaluation is committed. Replace `<phone-fragment>` and `<street-name>` with the two strings:
```bash
git clone --no-local <repo> sanitised && cd sanitised
FILTER_BRANCH_SQUELCH_WARNING=1 git filter-branch -f --tree-filter \
  'f=src/test/java/com/vudinh/careerai/knowledge/MarkdownKnowledgeLoaderTest.java; [ -f "$f" ] && sed -i "" -e "s/<phone-fragment>/[REDACTED]/g" -e "s/<street-name>/[REDACTED]/g" "$f" || true' -- --all
rm -rf .git/refs/original && git reflog expire --expire=now --all && git gc --prune=now
git log -p --all | grep -c -e '<phone-fragment>' -e '<street-name>'   # must print 0
./mvnw test                                                           # must pass
```
After that:
1. Update the commit hashes quoted in `docs/*.md`, `README.md` and `eval/dataset.json`. Map old to new by matching commit subjects. Commit this as `docs: update commit references after history sanitisation`.
2. Record the rewrite in `docs/ai-usage.md`.
3. Push `sanitised` as the new private repository, never the original. Then tag `submission` (only after Vu approves).

## Dry-run result (2026-12-07, scratch clone)
| Check | Result |
|---|---|
| Commits before and after | 22 / 22 |
| Messages, dates and order | Identical |
| Authors | Unchanged (single author) |
| Hashes changed | 19: every commit from `6bdbc4a` onwards. The first 3 are unchanged. |
| Strings remaining in `git log -p --all` | 0 and 0 (after removing the `refs/original` backup) |
| `./mvnw test` at the rewritten HEAD | Passed |

Other scans of the full history:
- no API keys (`sk-ant-`)
- no assigned `ANTHROPIC_API_KEY`
- no private keys
- no full phone number, postal code or unit number
- the e-mail appears only in commit author metadata, never in file contents
