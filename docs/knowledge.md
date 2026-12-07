# Knowledge layer

## What the assistant can see
Only the Markdown files in `knowledge/`. Nothing is fetched at runtime and nothing else on the machine is read.

| File | Source | Provenance | Records |
|---|---|---|---|
| `cv.md` | CV PDF dated 29 Jun 2026 (`Vu Resume Latest 29062026.pdf`, newest version by filename) | real | 17 |
| `project-careerai.md` | This repository | real | 2 |
| `working-style.md` | Five principles stated by Vu: AI-assisted wording, reviewed and approved by Vu on 2026-12-07. These are professional principles, **not verified achievements**. | candidate-statement | 5 |

(The earlier synthetic placeholder was deleted when Vu approved these statements. The knowledge base no longer contains any synthetic records.)

## Collection, cleaning, structuring
1. **Collect.** The CV PDF was read once, offline, by the AI assistant. There's no runtime PDF parsing, so no PDFBox dependency and no layout-dependent parsing bugs.
2. **Clean.** CV wording is kept **verbatim**, except for the redactions below. Status: **approved by Vu as the authoritative source on 2026-12-07, subject to those redactions.** Only layout was removed (bullets, headings). No sentence was paraphrased or strengthened. Contact details were removed (see below).
3. **Structure.** One `##` section per record, using the CV's natural units: summary, career narrative, each degree, the leadership summary, each role, and the skills list. A role's dates, title and bullets stay together in one record, so a citation always points at a complete, self-consistent unit.
4. **Metadata.**

   | Level | Fields |
   |---|---|
   | Source (front matter) | `source_id`, `title`, `source_file`, `provenance` (`real`/`synthetic`), `synthetic`, `last_updated`, `redactions` |
   | Record | stable `id` (in the heading), `category`, `period`, `aliases`, `stale` + `stale_note`, `conflict_group` + `conflict_note` (sources contradict), `ambiguity_group` + `ambiguity_note` (may need explaining, not a contradiction) |

5. **Validate at startup** (`MarkdownKnowledgeLoader`). The application **refuses to start** on any of these:
   - a duplicate or malformed ID
   - an unknown metadata key (catches typos such as `categry`)
   - empty content
   - provenance and the `synthetic` flag disagreeing
   - a `conflict_group` without a `conflict_note`
   - a synthetic record whose content doesn't start with `SYNTHETIC`

## Storage and retrieval
- Records are loaded into an immutable in-memory `KnowledgeBase` at startup.
- `Bm25Index` is Okapi BM25 (k1 = 1.2, b = 0.75) over title (counted twice), aliases, category and content.
- Tokenisation: lower-case, split on non-alphanumerics, drop stop words (including "vu" and "dinh", which appear in almost every question, and the contraction fragments "s" and "t"), strip a plural "s". Single letters such as "C" and "R" are kept. Known limitation: C, C++ and C# all become `c`. Ties are broken by evidence ID, so results are deterministic.
- **Why lexical and not embeddings:** there are about 20 records. BM25 is explainable, deterministic and needs no model or index service. Its known weakness is vocabulary mismatch ("current role" vs "Jan 2025 – Present"). That is handled with hand-written `aliases` per record, and retrieval recall is measured in the evaluation, so the weakness shows up in the numbers.

## Adding a source
Drop a new `*.md` file with front matter into `knowledge/`. The loader picks up every `.md` file, so no code change is needed. A LinkedIn export, for example, would become `linkedin.md` with `provenance: real`. If a LinkedIn title disagreed with the CV, both records would get the same `conflict_group`.

If the corpus grew past a few thousand records, the change would be in `Bm25Index` (an external index such as Lucene/OpenSearch, or hybrid retrieval with embeddings). The record format and the citation contract would stay the same.

## Redaction log
Policy (Vu, 2026-12-07):
- Keep public employer names and job titles.
- Generalise internal project names, confidential client engagements and sensitive business or production details unless they are approved for external disclosure.
- Items whose status is unknown are flagged for review, not assumed confidential or public.

Decisions by Vu, 2026-12-07. Generalised text appears in `[square brackets]` in `knowledge/cv.md`, so a reader can tell it isn't the CV wording. A test asserts the original names are absent from content, titles and aliases.

| Original | Treatment | Replacement / reason |
|---|---|---|
| Home address, phone, e-mail | Removed | Personal identifiers |
| Employer names, job titles | Kept | Public |
| AiR RMC | Generalised (Vu) | `[ready-mix concrete enterprise platform]` |
| AXA Insurance | Generalised (Vu) | `[an insurance industry client]` |
| GEODIS France | Generalised (Vu) | `[a global logistics client]` |
| Market Data Live Engine | Generalised (Vu) | `[real-time market data processing engine]`. Note: "real-time" is Vu's wording; the approved CV doesn't say it (the 22 Apr CV says "consuming real-time market data"). |
| FHN3, AON-Care | Generalised (Vu: "based on documented functionality") | `[two mobile applications]`. The CV documents only that they were mobile apps. |
| ePFR | Generalised (same rule) | `[tools, name generalised]`. The CV documents nothing beyond "tools". |
| PlayTagg | Generalised. Vu's rule: keep only if publicly disclosed. | A web search found Six Capital's publicly marketed "Tagg" game but nothing confirming the name "PlayTagg". With that uncertainty, it's generalised to `[a product, name generalised]`. No detail from the web was added. |
| POEMS | Kept (Vu's rule satisfied) | A public Phillip Securities trading-app brand with App Store listings. "POEMS mobile apps" exposes nothing confidential. |
| Working-style notes | Replaced | Vu's 5 approved statements; the placeholder was deleted |

Git history (Vu, option (a)): the original names may stay in this private repository's history, in this log and in tests. They must never reach the runtime knowledge base or the LLM provider.

## Conflicts, gaps and stale facts
1. **2009 date overlap: unresolved temporal ambiguity, not a conflict.**
   - The Bachelor degree is dated *Sep 2005 – Sep 2009* (`cv-edu-hcmus`). Capgemini is dated *from Jul 2009* (`cv-exp-capgemini`).
   - Study and work can legitimately overlap, so both records carry `ambiguity_group` (not `conflict_group`). Both original ranges are kept, and no explanation is invented.
   - Planned behaviour: when either record is selected, both are rendered with the ambiguity note. The status stays `ANSWERED` (the dates themselves are certain). A question that depends on the order of events ("did he graduate before starting work?") gets `INSUFFICIENT_EVIDENCE` with both records shown.
2. **Stale narrative (main example; treatment approved by Vu 2026-12-07).** `cv-career-objective` is written as a forward-looking goal ("in order to be a Solution Architect") and stops at the startup period. It is flagged `stale: true` (see the treatment below).
3. **Version drift between CV versions, not ingested.** The 22 Apr 2026 CV was compared with the 29 Jun 2026 CV, with Vu's permission. Nothing from the older version was merged. Differences found:
   - Summary: "over 10 years" vs "15+ years".
   - SISTIC: the older version claims systems that "handle over 1M concurrent requests" with Redis, Queue-it and Cloudflare WAF. **The approved version does not contain this number.**
   - Pan-United: the older version names GKE Autopilot, Keycloak IAM, Cloud SQL, Redis and GCP Pub/Sub. The newer version says "cloud-native architecture on Google Cloud".
   - DBS: the older version mentions Bloomberg/ICE feeds, Spring Boot/MariaDB/React, and "Drove hiring, appraisals".

   The assistant must not state any of these from memory of an older CV. They are candidate eval cases for *unsupported numerical claims* and *missing evidence*.

### Stale-record treatment (approved by Vu, 2026-12-07)
The record is kept verbatim. Whenever it is rendered, a fixed limitation note is shown with it: "This passage is an older career-objective narrative; later dated roles supersede it." The LLM may not select it as the only evidence for questions about the *current* role.

## Retrieval aliases: frozen
The aliases were written by AI from the CV wording before any evaluation question existed. Vu approved freezing them on 2026-12-07, before the eval dataset.

The freeze criterion is that an alias must be directly supported by the approved text. These were removed:
- `edtech`, `team lead` (removed at Vu's request)
- `fintech`, `brokerage`, `startup` (×2), `legacy`, `hands-on`, `insurance` (Manulife), `side project`: removed by the AI applying the same rule

The frozen set is the commit tagged in `docs/ai-usage.md`. After the freeze, any alias change needs a documented reason, and the baseline evaluation results must be kept. Aliases must not be added to target known eval questions.
