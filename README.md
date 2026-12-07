# CareerAI: an evidence-grounded assistant for Vu Dinh's professional background

CareerAI answers recruiter and interviewer questions about Vu Dinh's experience, education, projects and working style. **The model is not allowed to write facts.** It only:
- classifies the question
- picks evidence-record IDs from the records retrieved for that question

Java then validates those IDs and shows the selected records **verbatim**, with their source, provenance and any stale or ambiguity note. If the evidence is missing or the question is unclear, the assistant abstains or asks for clarification. If the model is down or returns something unusable, it falls back to a clearly labelled degraded mode.

Built for the BJAK Engineering Manager / Lead Engineer practical exercise. Vu Dinh is the accountable engineer. Claude Code (AI) wrote most of the code and documentation under his review; see [AI usage](#ai-usage).

## Run it (about 5 minutes)
Prerequisites: **JDK 21 or newer** (reference: Temurin 21). You don't need Maven: the wrapper downloads Maven 3.9.11.

```bash
./mvnw test                                   # 55 tests: mocked provider, no key needed
cp .env.example .env                          # then set ANTHROPIC_API_KEY in .env (optional)
set -a; source .env; set +a
./mvnw spring-boot:run                        # http://localhost:8080
curl -s localhost:8080/api/ask -H 'Content-Type: application/json' \
     -d '{"question":"What was Vu'\''s role at DBS Bank?"}'
scripts/eval.sh live                          # 25-case evaluation, table printed + saved to eval/results/
```

Without `ANTHROPIC_API_KEY`, everything still runs. Answers come back as `PROVIDER_UNAVAILABLE` in degraded mode (keyword-search excerpts), and the eval run is labelled `no-provider`.

**Provider:** Anthropic Messages API, default model `claude-haiku-5-5`. You can change the model with `CAREERAI_MODEL`. Every setting is listed in [`.env.example`](.env.example).

**Expected cost of one live evaluation run:** about **USD 0.01**. This is an estimate, not a measurement:
- 26 calls (25 cases plus 1 warm-up)
- about 2,000 input and about 300 output tokens per call
- USD 0.10 / 0.50 per million input / output tokens, the cached list price; re-check before relying on it

## Architecture

```mermaid
flowchart LR
  Q[Question] --> V[Validate: non-blank, ≤500 chars]
  V --> R[BM25 top-8 over approved records]
  R -->|no match| A0[INSUFFICIENT_EVIDENCE<br/>model not called]
  R --> M["Claude (structured JSON only):<br/>intent, answerability, evidence IDs,<br/>clarification IDs, unsupported_premise, reason"]
  M -->|timeout / 429 / 5xx / no key| F1[PROVIDER_UNAVAILABLE<br/>degraded: top-3 excerpts]
  M -->|bad JSON / unknown or<br/>non-retrieved ID| F2[INVALID_MODEL_RESPONSE<br/>degraded: top-3 excerpts]
  M --> J[Java renders: fixed template +<br/>verbatim records + source/provenance<br/>+ stale/ambiguity notes]
  J --> S[ANSWERED / INSUFFICIENT_EVIDENCE /<br/>CLARIFICATION_REQUIRED / OUT_OF_SCOPE]
```

| Package | Responsibility |
|---|---|
| `knowledge` | Strict Markdown loader: one `##` section per record, with metadata. Startup fails on malformed evidence. |
| `retrieval` | In-memory Okapi BM25 over title, aliases and content |
| `llm` | `AnthropicClient`: Spring `RestClient`, connect 3s / read 20s, at most 1 retry on timeout/429/5xx/network with capped `retry-after`, typed failures (including refusal and truncation) |
| `answer` | `AnswerService`: the pipeline, ID validation, ambiguity-group expansion, rendering from `Templates` |
| `web` | `POST /api/ask` and a single static page |
| `eval` | Deterministic scorer and the one-command runner |

**What this does and doesn't guarantee.** Deterministic rendering constrains generation: no model-written sentence ever reaches the user. It does not guarantee correctness. The model can still:
- choose irrelevant evidence
- miss required evidence
- pick the wrong status
- combine true excerpts in a misleading way

The evaluation measures these failure modes (relevance, completeness, status). The architecture does not rule them out.

**How a fact is traced to its source.** Every factual string in a response is an `EvidenceView`:
- the record ID
- the title, period and excerpt, copied exactly from `knowledge/*.md`
- the source document and provenance (`real` or `candidate-statement`)

The only other text in a response comes from `Templates`, and none of those templates says anything about Vu. If the model cites an ID that doesn't exist or wasn't retrieved for this question, the whole model response is discarded.

**Why this design.** The decisions are in [`docs/decisions.md`](docs/decisions.md). The short version:
- **Retrieval:** BM25 rather than putting the whole CV in the prompt. That gives a deterministic "no evidence" gate before any model call and sends less personal data to the provider.
- **Answering (ADR-2, Vu's decision):** the model selects evidence and Java renders it, rather than the model writing prose that is checked afterwards. Lexical checks can't stop "contributed to" from becoming "independently led".
- **Cost of that choice:** answers are excerpts, not fluent prose.

**Knowledge sources.** The full design is in [`docs/knowledge.md`](docs/knowledge.md).

| Source | Records |
|---|---|
| CV, 29 Jun 2026 version (approved; contact details removed; client and internal project names generalised in `[brackets]`) | 17 |
| CareerAI project | 2 |
| Five working-style principles stated by Vu (AI-assisted wording, approved by Vu; not verified achievements) | 5 |

- **Stale information:** the 2009-era "Career Objectives" paragraph is flagged stale. It is always shown with its note and can't be used as evidence of current plans.
- **Unresolved overlap:** the 2009 study/work date overlap is modelled as an unresolved ambiguity. Both records are always shown together, and no explanation is invented.
- **Adding a source:** drop a new `.md` file with front matter into `knowledge/`.

## Evaluation

The 25 labelled cases (5 per category) were written and committed **before any run**, in `7e78b11`. The label refinements were also committed before any run, in `58d2080`. Metric definitions (numerator, denominator, pass bar) are in [`docs/evaluation.md`](docs/evaluation.md). All scoring is deterministic: there is no LLM judge.

### Results actually obtained
| Run | What it measures | Result |
|---|---|---|
| [`20261207-173143-no-provider-baseline`](eval/results/20261207-173143-no-provider-baseline.md) | **No API key was available**, so this measures retrieval and the deterministic degraded path only. **It is not a model evaluation.** | Retrieval recall@8: **95.5% (21/22)**. Unsupported-claim rate: **0% (0/25)**. Citation validity: **100% (23/23)**. Overall correctness: **4% (1/25)**, as expected, because every case degraded. |
| Live run | Not yet run: no `ANTHROPIC_API_KEY` in this environment | **Pending.** Run `scripts/eval.sh live` with a key. |

So **p95 latency and cost per question have not been measured yet.** The p95 method is nearest-rank over warm calls, with one warm-up call discarded.

There are four kinds of evidence: mocked tests, a dataset-integrity test, the retrieval-only/degraded run, and live model runs. They support different claims; see the table in [`docs/evaluation.md`](docs/evaluation.md#kinds-of-evidence-in-this-repository). Limitations L1–L3 are **left open on purpose**, and their root causes and fixes are documented there.

### Failures observed so far
Both come from the no-provider run and don't depend on the model.

1. **C4 "What did he do there?" returns `INSUFFICIENT_EVIDENCE` instead of `CLARIFICATION_REQUIRED`.**
   - Root cause: every token is a stop word, so BM25 returns nothing, and the gate that abstains before calling the model fires first. The model never gets the chance to ask for clarification.
   - Risk: low. It's a safe abstention, but an unhelpful one.
   - Mitigation (not implemented): when retrieval is empty and the question contains an unresolved referent ("there", "that", "it"), return `CLARIFICATION_REQUIRED`.
2. **C2 misses `cv-exp-capgemini` in the BM25 top 8.**
   - Root cause: "working" in "before he started working" matches the `working style` alias on all 5 working-style records.
   - Impact: hidden in practice, because rendering always expands the 2009 ambiguity group and shows Capgemini anyway.
   - Mitigation (not implemented; the aliases are frozen): match aliases as whole phrases rather than as tokens.

Further failures will come from the live run and will be analysed in `docs/evaluation.md`, with every run kept.

### What the evaluation shows, and what it doesn't
- **Shows:** status handling, whether the selected evidence is correct and complete against the labels, and that nothing reaches the user except verbatim record text plus fixed templates.
- **Doesn't show:** that an answer is fully correct in meaning or complete. With n = 25, each case is worth 4 points. There is no consistency testing across reworded questions, no multi-turn testing, and no test of injection planted inside the knowledge files.

### If this guarded money movement
Each item below is a separate, blocking gate:
- **Monetary correctness:** exact decimal checks against ledger ground truth.
- **Authorisation:** cases where the actor isn't allowed to act.
- **Idempotency:** replayed and duplicated requests.
- **Auditability:** every decision linked to its inputs, model version and prompt hash.
- **Adversarial suites:** injection, social engineering, confusable payees.

And the operating rules around them:
- The evaluation runs on every change, in CI.
- Labelled production samples are added continuously.
- A release is blocked on any regression in a zero-tolerance metric. Bars like 90% are not good enough for money.
- Production is sampled and shadow-scored after release.

## Security and privacy
- **Secrets:** the API key comes only from the `ANTHROPIC_API_KEY` environment variable. `.env` is git-ignored, and the key is never logged or included in error messages.
- **Untrusted input:** the question is treated as untrusted. Its `<` and `>` characters are neutralised so it can't close the prompt delimiters, and the model has no tools.
- **Data sent to the provider:** the question plus the top-8 retrieved records, which are approved CV, project or principle text. Never contact details.
- **Provider retention and training:** **not verified in this session.** It is an assumption that Anthropic's commercial API terms exclude training on API data by default and retain it for a limited period. Check the current terms before using this with real users.
- **Personal data in the repo:** the knowledge base contains no contact details, and a pattern test enforces that. Two personal-data strings exist in early commits; they will be removed before the first push using [`docs/history-sanitisation-plan.md`](docs/history-sanitisation-plan.md).

## Scope: built vs deliberately not built
**Built:**
- strict knowledge loading
- BM25 retrieval
- the Anthropic client with timeouts, bounded retry and typed failures
- the evidence-constrained pipeline
- deterministic fallback
- the minimal UI
- the deterministic evaluation runner
- 55 automated tests

**Deliberately excluded** (time box, and they don't help prove the approach):
- semantic or hybrid retrieval, and reranking
- multiple providers
- fluent answer synthesis
- conversation memory
- streaming
- caching
- circuit breakers
- authentication
- production observability
- automated ingestion
- learned injection detection
- CI
- a polished UI

**Before production:**
- run and analyse live evaluations
- add CI with the evaluation as a release gate
- rate limiting and authentication on `/api/ask`
- structured logging and metrics without question text
- a circuit breaker around the provider
- a decision on response caching

**What breaks first at 100× traffic:** the provider call. It is synchronous with a 20-second read timeout and one retry, so request threads block and 429s rise. The deterministic fallback keeps responses safe, but they become degraded. BM25 over 24 records is not a bottleneck.

## Next three improvements
1. Run the live evaluation several times. Analyse the failures, add questions that are rewordings of existing ones to test consistency, and keep every run.
2. Add CI (GitHub Actions) running the tests and, with a key, the evaluation as a release gate against the stored baseline.
3. Select evidence at sentence level, so answers quote only the relevant bullets. This would improve relevance without letting the model write text.

**Small extensions for the live review:**
- Fix C4: an empty retrieval combined with an unresolved referent leads to clarification.
- Match aliases as phrases (C2).
- Add 5 cases that are rewordings of existing questions, to measure consistency.

## Self-review: the two changes I'd request on this PR
1. **`EvalRunner.run` is one long method with metrics built as strings.** It should be split into a typed result plus a renderer, with direct unit tests for `CaseScorer`. Its whole-word matcher is also duplicated in `DatasetIntegrityTest`.
2. **Degraded mode shows the top-3 keyword hits even for out-of-scope or injection questions.** In the no-provider baseline, E4 showed CV records in response to a request for the API key. The records are verbatim and harmless, but irrelevant and confusing. Degraded mode should show titles only, or nothing, when no record has a meaningful score.

## AI usage
The details are in [`docs/ai-usage.md`](docs/ai-usage.md).

**What the AI did.** Claude Code wrote most of the code, the knowledge transcription, the eval labels and the documentation.

**What Vu decided:**
- approved the plan and the architecture
- **rejected AI-written answer prose in favour of evidence selection** (ADR-2)
- approved the CV content, redactions, working-style statements, eval labels and pass bars
- chose the history policy

Vu's architecture review was prepared with ChatGPT's assistance.

**Review findings on AI output.** These are implementation findings, not evaluation failures:
- a tokenizer bug
- an invented approval claim in AI-written knowledge content
- personal-data strings in an AI-written test
- two label mistakes caught by the integrity test

**Things the model is not allowed to decide:**
- the factual text shown to users
- which professional facts are approved

**Reuse.** No templates or starter projects were used. The Maven wrapper files were generated by `maven-wrapper-plugin`.

## Time spent
| Period (SGT, 2026-12-07) | What |
|---|---|
| 15:21–15:54 | Plan, knowledge layer, reviews, eval dataset (includes Vu's review time between messages) |
| 15:54–~17:24 | **Pause.** No development activity. Vu's review or away time; the split isn't known. |
| ~17:24–17:35 | Label refinement, Phase 3 pipeline, eval runner, UI, README |

Active development so far is **about 44 minutes** (33 + ~11), counted from commit and file timestamps. **The 120-minute box has not been exceeded.** How much of the pause was Vu's review is unknown, so the total working time is uncertain.
