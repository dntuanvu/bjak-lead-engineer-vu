# Decision record

Status key: **Accepted (Vu)** = decided or approved by Vu Dinh as technical DRI. **Proposed** = drafted by AI, awaiting approval.

## ADR-1 — Lexical retrieval (BM25) instead of putting the whole CV in the prompt
- **Status:** Accepted (Vu, Decision 2, 2026-12-07).
- **Context:** About 20 records. The whole CV would easily fit in one prompt.
- **Decision:** In-memory BM25 top-k, with a score threshold that abstains before any LLM call.
- **Rejected:** Full CV in every prompt. It is simpler and has no retrieval misses, but it gives no deterministic "no evidence" gate and sends all personal data on every call.
- **Consequence:** Retrieval misses cause wrong abstentions. They are measured as evidence recall in the evaluation.

## ADR-2 — Evidence-constrained hybrid answering, not LLM-written factual prose
- **Status:** Accepted direction (Vu, architecture correction, 2026-12-07). Implementation details below are Proposed.
- **Context:** The first proposal let the LLM write answer sentences, validated by citation IDs, numbers and proper nouns. Vu rejected it with a counter-example. Source: "Vu contributed to the design of a GKE platform." Generated: "Vu independently led the entire design of a GKE platform." Every lexical check passes, yet the scope of responsibility is invented.
- **Decision:** The LLM **classifies and selects**. Java **validates and renders**.
  1. BM25 retrieves candidate records.
  2. The LLM returns structured JSON only:
     - `status` (enum)
     - `selected_evidence_ids` (from the retrieved set)
     - `reason_code` (enum)
     - for clarification, `clarification_options` as evidence IDs or enum values

     It returns **no factual free text**.
  3. Java rejects anything unknown, unretrieved or malformed.
  4. Java renders each answer from a controlled template plus the **verbatim approved excerpts**: record title, period, content, source and provenance labels.
  5. Records in an ambiguity group, or flagged stale or synthetic, are always rendered with their notes. Both sides of an ambiguity group are shown together.
  6. Insufficient, ambiguous or conflicting evidence leads to clarification or abstention. A provider failure leads to a deterministic fallback (top BM25 excerpts, `degraded=true`) or abstention.
- **Rejected:** LLM paraphrase with lexical validation (fails Vu's counter-example). Also rejected: LLM-as-judge for grounding, because it trusts one model to police another's facts.
- **Consequences:**
  - Answers read less fluently: they're excerpts, not prose.
  - Rendered text can't contain words that aren't in an approved record. The exception is the fixed template text, which makes no claims about Vu.
  - **This does not guarantee a correct answer.** The LLM can still choose irrelevant evidence, miss relevant evidence (an incomplete answer), or pick the wrong status. A true excerpt shown next to the wrong question can still mislead.
  - So the evaluation measures four separate properties:

| Property | Meaning | How it's ensured or measured |
|---|---|---|
| Citation validity | Every cited ID exists and was retrieved for this question | Enforced in code; violations are rejected and counted |
| Evidence relevance | Selected IDs are on the case's list of acceptable IDs | Measured: precision against labels |
| Factual grounding | Every rendered factual string is verbatim from an approved record | Holds by construction; a test checks the rendered output against the record text |
| Answer completeness | All required evidence for the case was selected | Measured: recall against labels |

## ADR-3 — Java 21 and Spring Boot 3.5.16
- **Status:** Accepted (Vu, Decision 2).
- **Decision and rationale (Vu):** Java and Spring Boot are Vu's main professional stack, so he can review the code, own it and make live changes during the review. Spring Boot 3.5.16 is the newest 3.x release on Maven Central, and the build was verified on Temurin 21.0.9.
- **Rejected:** Python, the common choice for LLM prototypes. Vu would be less able to own the code during a live review.

## ADR-4 — Build JDK policy: JDK 21 or newer, bytecode pinned to 21
- **Status:** Proposed (Vu raised the question; AI recommendation below).
- **Context:** The first draft enforced exactly JDK 21. Reviewers may only have a newer JDK installed (this machine's default is 25).
- **Decision:** Maven Enforcer requires `[21,)`. `maven.compiler.release=21` (from `java.version`) fixes the bytecode version and restricts the API surface to Java 21. JDK 21 is the reference: it's used in CI and the README.
- **Evidence:** The full suite passes on Temurin 21.0.9 and on OpenJDK 25.0.3. The class files are major version 65 (Java 21).
- **Rejected:** Requiring exactly JDK 21. It's more reproducible, but a reviewer without JDK 21 couldn't run the project, and `--release 21` already removes the main compatibility risk.
- **Residual risk:** Runtime behaviour can differ between JDKs (GC, default charset is already UTF-8 since 18). The reference result is the JDK 21 run.

## ADR-6 — Thin slice: what was deliberately not built
- **Status:** Accepted (Vu, scope adjustment, 2026-12-07).
- **Decision:** Stop at a vertical slice that shows these pieces working end to end:
  - retrieval
  - real LLM integration
  - evidence-constrained rendering
  - safe abstention
  - deterministic failure handling
  - a reproducible evaluation
- **Rejected:** hybrid retrieval and reranking, multiple providers, prose synthesis, memory, streaming, caching, circuit breakers, authentication, production observability, automated ingestion, CI, a polished UI.
- **Evidence:** at 24 records, BM25 recall@8 is already 95.5%, so retrieval sophistication isn't the bottleneck. The risk the brief weights most heavily is fabrication, and that is handled by the architecture, not by more features.
- **Known cost, observed:** the "no match → abstain without calling the model" gate turns a question with an unresolved referent (C4) into `INSUFFICIENT_EVIDENCE` instead of a clarification request. Accepted for now and documented as an extension.

## ADR-5 — Deterministic evaluation scoring
- **Status:** Accepted (Vu, Decision 2).
- **Decision:** Each case is scored on four things, without an LLM judge:
  - expected status
  - evidence IDs (relevance and completeness)
  - forbidden evidence IDs
  - required and forbidden terms in the rendered answer

  Because answers are verbatim excerpts, ID-level scoring is meaningful.
- **Rejected:** LLM-as-judge. It isn't needed when answers are made of excerpts, and the brief would require agreement reporting.
