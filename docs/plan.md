# Phase 0 — Plan (approved)

> **Superseded in part (2026-12-07):** Vu rejected steps 3–4 below (LLM-written sentences checked lexically). The current design is ADR-2 in `docs/decisions.md`: the LLM selects evidence and Java renders verbatim excerpts. This file is kept unchanged below as the original plan.

Approved by Vu Dinh on 2026-12-07 ("start phase 1"). Drafted by Claude Code (AI); see `docs/ai-usage.md`.

## Approach
Thin, evidence-constrained RAG in a Spring Boot 3.5 / Java 21 modular monolith:

1. Knowledge = Markdown files in `knowledge/`; each `##` section is one record with a stable evidence ID and metadata.
2. Retrieval = in-memory BM25 over records. A score threshold short-circuits to `INSUFFICIENT_EVIDENCE` without calling the LLM.
3. The LLM receives only the retrieved records (delimited, treated as untrusted data) and must return JSON: status + short sentences, each citing evidence IDs.
4. A deterministic `GroundingValidator` rejects unknown/unretrieved IDs, uncited sentences, numbers or proper nouns absent from the cited evidence, and flags conflict groups.
5. On any provider or validation failure: deterministic fallback (verbatim excerpts, `degraded=true`) or safe abstention.
6. The UI always shows verbatim cited excerpts beside the answer.

Rejected simpler alternative: whole CV in the prompt, no retrieval. Rejected because it gives no pre-LLM abstention gate, sends all personal data on every call and offers no measurable retrieval step. Its advantage (no retrieval misses) is tracked via a recall@k metric.

## Timebox (≈120 min of work)
| Phase | Min | Gate |
|---|---|---|
| 1 Knowledge layer | 20 | sources + conflict approval |
| 2 Eval dataset (committed before any live run) | 20 | labels + pass bars approval |
| 3 Pipeline + failure handling | 35 | grounding approval |
| 4 Web UI | 10 | — |
| 5 Run eval, analyse ≥2 failures | 20 | — |
| 6 Docs | 15 | submission approval |

## Deliberate exclusions
Embeddings/vector DB, Spring AI/LangChain4j, LLM-as-judge, chat memory, streaming, auth, persistence, Docker, live LinkedIn/GitHub ingestion, more than one real LLM provider.

## Top risks
1. Semantic inflation ("led" vs "contributed") passes lexical checks → mitigated by visible excerpts, forbidden-claim eval labels, documented as a residual risk.
2. BM25 vocabulary mismatch → per-record aliases, recall@k metric, generous k.
3. Small n + model nondeterminism → temperature 0, deterministic scorer, report n and method, manual review of every failure.
