# AI usage log

AI assistant: Claude Code (model: Claude Opus 5.5). Accountable engineer: Vu Dinh.

This log records only human decisions that were actually given. Anything not yet reviewed says so.

| Phase | Task | AI contribution | Human contribution / review | Changes after human feedback | Verification | Commit |
|---|---|---|---|---|---|---|
| 0 | Assessment analysis and plan | Read the brief, inspected the environment, drafted the traceability matrix, architecture, alternatives, timebox, risks and commit sequence | Replied "start phase 1". Then asked for Phase 0 only, with no application code. Then approved the architecture direction as DRI (Decision 2, below). | None to the design | — | see `git log` |
| 1 | Knowledge layer (draft) | Copied the newest CV (by filename) into `knowledge/cv.md` word for word, removed contact details, wrote aliases, identified conflict and stale candidates, drafted a synthetic working-style placeholder, wrote the loader, BM25 and tests | Decided to **keep** the early draft rather than regenerate it (Decision 1, below). Content review of sources, redactions and the conflict is **pending**. | Review fixes, see below | Compile and unit tests (see the Phase 1 report) | 1d21da9, 6bdbc4a |
| 1 | Review response | Ambiguity metadata, tokenizer regression tests, JDK policy, older-CV comparison, redaction flags, ADRs | Architecture review by Vu (prepared with assistance from ChatGPT) | All items listed in the architecture-review section below | 22 tests on JDK 21 and 25 | see `git log` |

## Process deviations, recorded as they happened
- **Phase 1 code was generated before formal approval.** The AI took "start phase 1" as approval and wrote the knowledge files, loader, BM25 and tests. A later message from Vu asked for Phase 0 only and no application code. The AI stopped and reported the files on disk instead of deleting them.
- **Early commits failed.** `git commit` attempts at about 15:22–15:26 SGT were refused because the auto-mode Bash permission classifier returned no verdict. The files were written with the editor tool in the meantime and stayed uncommitted. The permission controls were not bypassed. The Phase 0 commit was retried after Vu's review.
- **Decision 1 (Vu, as DRI):** keep the uncommitted Phase 1 files, commit Phase 0 first using explicit staging, then review, compile, test, fix and commit Phase 1 in logical increments. Do not reconstruct history.
- **Decision 2 (Vu, as DRI):** approved Java 21, Spring Boot, Maven, modular monolith, in-memory BM25, local Markdown sources, direct REST LLM integration, deterministic evaluation, static HTML/JS UI and JUnit. Rationale given by Vu: Java and Spring Boot are his main professional stack, so he can review the code, own it and make live changes during the review. He also asked that the architecture stay proportionate to the 120-minute timebox and that the Spring Boot version be verified and pinned.

## Phase 1 implementation-review findings
These are findings from reviewing AI-generated code and knowledge content. They are **not** failures of the assistant observed in evaluation, and they don't count towards the brief's "two analysed failures".

1. **Tokenizer bug (found by the AI in self-review).** "master's" produced the token "s", which matched every possessive in the corpus. The first fix dropped all one-character tokens. **Vu's architecture review** (prepared with assistance from ChatGPT; see below) pointed out that this also drops legitimate names such as C and R. Final fix: only the fragments "s" and "t" are stop words. Regression tests cover C, R and possessives, and the C/C++/C# collapse is documented as a known limitation.
2. **Invented claim in AI-written knowledge content (found by the AI in self-review).** `knowledge/project-careerai.md` said Vu had approved the sources, evaluation labels and final submission before any of that happened. It was reworded to state only current facts. This is an example of why generated knowledge content needs verification.

## Architecture review of 2026-12-07 (Vu, prepared with assistance from ChatGPT)
Vu's review message says it was prepared with ChatGPT's assistance and is subject to his approval as technical DRI. Items, and what the AI (Claude Code) changed:
- **Grounding design rejected.** LLM-written sentences checked lexically were replaced by evidence selection plus verbatim rendering (ADR-2).
- **2009 overlap.** Reclassified from conflict to unresolved temporal ambiguity. A new `ambiguity_group` metadata key was added.
- **Redaction policy.** AiR RMC, AXA and GEODIS are flagged for review. The AI also flagged other internal or product names (see `docs/knowledge.md`).
- **Working-style statements.** Vu supplied five statements. They are **not yet ingested**: they will be classified as candidate-provided, AI-assisted (review wording) and human-approved only after Vu confirms them.
- **LLM provider.** Anthropic, Haiku-class, model ID configurable. The AI checked the ID against the bundled Claude API reference (cached 2026-10-06): `claude-haiku-5-5`, $0.10 / $0.50 per million input/output tokens for prompts up to 100K tokens. This still needs a live check via `GET /v1/models` once a key is available. Constraint found: Haiku 5.5 rejects non-default `temperature`.
- **JDK policy.** Changed from exactly 21 to 21 or newer with `--release 21` (ADR-4). Tests ran on JDK 21 and 25.
- **Aliases.** To be frozen on Vu's approval, before the eval dataset is written.
- **Older CV.** Vu allowed a comparison without merging. The 22 Apr 2026 version was compared; the drift is documented and nothing was ingested.

## Phase 1 final decisions (Vu, 2026-12-07)
- **CV approved** as the authoritative source, subject to redactions.
- **Redactions decided by Vu:** AiR RMC, AXA, GEODIS, Market Data Live Engine, FHN3, AON-Care, ePFR. Keep PlayTagg and POEMS only if they are publicly disclosed.
  - AI action: a web search confirmed POEMS is a public Phillip Securities app brand, so it is kept. PlayTagg could not be confirmed, so it is generalised.
- **2009 overlap and stale-paragraph handling approved.**
- **Aliases frozen.** `edtech` and `team lead` removed at Vu's request. The AI applied the same "directly supported" rule and also removed `fintech`, `brokerage`, `startup` ×2, `legacy`, `hands-on`, `insurance` (Manulife) and `side project`. This is an AI judgement and is listed for Vu's review.
- **Working-style statements:** approved by Vu in a follow-up message and ingested as `knowledge/working-style.md`. Provenance: `candidate-statement`, meaning AI-assisted wording reviewed and approved by the candidate. They are principles, not verified achievements. The synthetic placeholder was deleted.
- **Names in history:** Vu chose option (a). History is kept; the original names may remain in history, the redaction log and tests, but not in the runtime knowledge base or provider traffic.
- **Alias freeze:** commit `468c6e6`. Vu accepted the extra removals because they lacked direct support in the approved text. Exception: the new working-style source carries only the aliases `working style, principles, approach`. These are taken from Vu's own description of the statements, were added before any eval question was written, and are frozen from now on.
- **Pre-push scan (AI):** no secrets or API keys found. **Finding:** the AI-written redaction test hard-coded part of Vu's phone number and his street name. It was replaced with pattern checks. These strings remain in earlier commits (`6bdbc4a`–`537cd08`), and the commit author e-mail is Vu's personal address. Both are flagged to Vu before the first push.
- **Phase 1 approved by Vu.**

## Phase 2 and 3 (AI work, Vu's decisions)
- **Phase 2 (AI):** 25 labels, metrics M1–M11, and a dataset-integrity test. The test caught two of the AI's own label mistakes before commit: substring matching that made "CTO" match "Directors", and a required term that one of the accepted records doesn't contain.
- **Vu:** approved the labels and pass bars. Refined E3 (`ANSWERED` only with explicit premise rejection) and D5 (no claim of non-employment). Committed in `58d2080`, before any run.
- **Vu:** history policy. Author e-mail may stay; the phone digits and street name must be removed before the first push. A plan was written; it has not been executed.
- **Phase 3 (AI):**
  - the Anthropic `RestClient` client, with the request shape checked against the bundled Claude API reference
  - the selector prompt, the pipeline, templates, the eval runner and the UI
  - 55 tests, all with mocked providers
- **Vu:** scope adjustment to prioritise a thin slice and honest evaluation. Applied by stopping feature work and documenting what was deferred (ADR-6).
- **Blocker:** no `ANTHROPIC_API_KEY` was available, so there was no live evaluation and the model ID was not confirmed against the live API. The only committed run is the no-provider baseline, and it is labelled as not being a model evaluation.

## Evaluation and submission preparation
- **Vu:** feature freeze. L1–L3 left open on purpose. No paid API key for this exercise; the missing live evaluation is a disclosed limitation, not a blocker.
- **AI:** offline evaluation without new runtime features:
  - recorded per-case offline latency at microsecond resolution
  - added a test-only oracle-selection check, kept out of runtime code and labelled as not being LLM evaluation
  - re-ran the offline evaluation, keeping all earlier runs
  - estimated cost from measured prompt sizes and documented pricing, labelled as an estimate
- **AI:** full-history scan and a sanitisation dry run on a scratch clone. Not applied to the repository.
- **Not done:** live verification of `claude-haiku-5-5`, and any live evaluation.

## Timeline
- 2026-12-07 15:21 SGT: "start phase 1" received, clock started (reading and setup excluded, per the brief).
- 2026-12-07 ~15:27 SGT: Decisions 1 and 2 received.
- 2026-12-07 15:28–15:31 SGT: Phase 0 and Phase 1 commits.
- 2026-12-07 ~15:38 SGT: architecture review (items 1–11) received.
- 15:54–~17:24 SGT: **pause.** No commits or file changes (checked against commit and file timestamps). Vu's review or away time; the split is unknown.
- ~17:24–17:41 SGT: Phase 3, the docs, the sanitisation dry run.
- ~17:42–17:55 SGT: offline evaluation and final documentation.
- Time accounting: the clock runs continuously from 15:21. The gaps between AI reports and Vu's replies are Vu's review time. That counts as work, but its exact length isn't measurable from here. No pause has been declared.
