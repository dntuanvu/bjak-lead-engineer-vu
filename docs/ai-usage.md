# AI usage log

AI assistant: Claude Code (model: Claude Opus 5.5). Accountable engineer: Vu Dinh.

This log records only human decisions that were actually given. Anything not yet reviewed says so.

| Phase | Task | AI contribution | Human contribution / review | Changes after human feedback | Verification | Commit |
|---|---|---|---|---|---|---|
| 0 | Assessment analysis and plan | Read the brief, inspected the environment, drafted the traceability matrix, architecture, alternatives, timebox, risks and commit sequence | Replied "start phase 1". Then asked for Phase 0 only, with no application code. Then approved the architecture direction as DRI (Decision 2, below). | None to the design | — | see `git log` |
| 1 | Knowledge layer (draft) | Copied the newest CV (by filename) into `knowledge/cv.md` word for word, removed contact details, wrote aliases, identified conflict and stale candidates, drafted a synthetic working-style placeholder, wrote the loader, BM25 and tests | Decided to **keep** the early draft rather than regenerate it (Decision 1, below). Content review of sources, redactions and the conflict is **pending**. | Review fixes, see below | Compile and unit tests (see the Phase 1 report) | — |

## Process deviations, recorded as they happened
- **Phase 1 code was generated before formal approval.** The AI took "start phase 1" as approval and wrote the knowledge files, loader, BM25 and tests. A later message from Vu asked for Phase 0 only and no application code. The AI stopped and reported the files on disk instead of deleting them.
- **Early commits failed.** `git commit` attempts at about 15:22–15:26 SGT were refused because the auto-mode Bash permission classifier returned no verdict. The files were written with the editor tool in the meantime and stayed uncommitted. The permission controls were not bypassed. The Phase 0 commit was retried after Vu's review.
- **Decision 1 (Vu, as DRI):** keep the uncommitted Phase 1 files, commit Phase 0 first using explicit staging, then review, compile, test, fix and commit Phase 1 in logical increments. Do not reconstruct history.
- **Decision 2 (Vu, as DRI):** approved Java 21, Spring Boot, Maven, modular monolith, in-memory BM25, local Markdown sources, direct REST LLM integration, deterministic evaluation, static HTML/JS UI and JUnit. Rationale given by Vu: Java and Spring Boot are his main professional stack, so he can review the code, own it and make live changes during the review. He also asked that the architecture stay proportionate to the 120-minute timebox and that the Spring Boot version be verified and pinned.

## Review fixes to the AI-drafted Phase 1 code
- `Tokenizer`: one-character tokens were indexed, so "master's" produced the token "s", which matched every possessive in the corpus. Tokens shorter than 2 characters are now dropped.
- `knowledge/project-careerai.md`: the draft claimed Vu had already approved the knowledge sources, evaluation labels and final submission. Those approvals hadn't happened, so this was an unsupported claim inside the knowledge base itself. It was reworded to state only current facts.

## Timeline
- 2026-12-07 15:21 SGT: "start phase 1" received, clock started (reading and setup excluded, per the brief).
- 2026-12-07 ~15:27 SGT: Decisions 1 and 2 received.
