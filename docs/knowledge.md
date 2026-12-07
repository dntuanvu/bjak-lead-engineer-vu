# Knowledge layer

## What the assistant can see
Only the Markdown files in `knowledge/`. Nothing is fetched at runtime and nothing else on the machine is read.

| File | Source | Provenance | Records |
|---|---|---|---|
| `cv.md` | CV PDF dated 29 Jun 2026 (`Vu Resume Latest 29062026.pdf`, newest version by filename) | real | 17 |
| `project-careerai.md` | This repository | real | 2 |
| `working-style.synthetic.md` | AI-drafted placeholder | **synthetic** | 2 |

## Collection, cleaning, structuring
1. **Collect.** The CV PDF was read once, offline, by the AI assistant. There's no runtime PDF parsing, so no PDFBox dependency and no layout-dependent parsing bugs.
2. **Clean.** CV wording is kept **verbatim**. Status: provisional authoritative source (Vu, 2026-12-07). The content is **not yet approved**. Only layout was removed (bullets, headings). No sentence was paraphrased or strengthened. Contact details were removed (see below).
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

| Item | Status | Treatment so far |
|---|---|---|
| Home address, phone number, e-mail | Removed | A test asserts they're absent |
| Employer names and job titles | Kept | Policy |
| `AiR RMC` (Pan-United platform) | **Flagged for review** | Kept verbatim until decided |
| `AXA Insurance` (Capgemini client) | **Flagged for review** | Kept verbatim until decided |
| `GEODIS France` (IBM GDC client) | **Flagged for review** | Kept verbatim until decided |
| `Market Data Live Engine` (DBS), `FHN3`, `AON-Care` (Fullerton), `PlayTagg` (Six Capital), `POEMS`, `ePFR` (Phillip) | **Flagged for review**: internal or product names flagged by AI | Kept verbatim until decided |
| Working-style notes | Synthetic placeholder | To be replaced by Vu's own statements once he confirms them |

## Conflicts, gaps and stale facts
1. **2009 date overlap: unresolved temporal ambiguity, not a conflict.**
   - The Bachelor degree is dated *Sep 2005 – Sep 2009* (`cv-edu-hcmus`). Capgemini is dated *from Jul 2009* (`cv-exp-capgemini`).
   - Study and work can legitimately overlap, so both records carry `ambiguity_group` (not `conflict_group`). Both original ranges are kept, and no explanation is invented.
   - Planned behaviour: when either record is selected, both are rendered with the ambiguity note. The status stays `ANSWERED` (the dates themselves are certain). A question that depends on the order of events ("did he graduate before starting work?") gets `INSUFFICIENT_EVIDENCE` with both records shown.
2. **Stale narrative (proposed main example, pending Vu's confirmation).** `cv-career-objective` is written as a forward-looking goal ("in order to be a Solution Architect") and stops at the startup period. It is flagged `stale: true` (see the treatment below).
3. **Version drift between CV versions, not ingested.** The 22 Apr 2026 CV was compared with the 29 Jun 2026 CV, with Vu's permission. Nothing from the older version was merged. Differences found:
   - Summary: "over 10 years" vs "15+ years".
   - SISTIC: the older version claims systems that "handle over 1M concurrent requests" with Redis, Queue-it and Cloudflare WAF. **The approved version does not contain this number.**
   - Pan-United: the older version names GKE Autopilot, Keycloak IAM, Cloud SQL, Redis and GCP Pub/Sub. The newer version says "cloud-native architecture on Google Cloud".
   - DBS: the older version mentions Bloomberg/ICE feeds, Spring Boot/MariaDB/React, and "Drove hiring, appraisals".

   The assistant must not state any of these from memory of an older CV. They are candidate eval cases for *unsupported numerical claims* and *missing evidence*.

### Stale-record treatment (proposed)
The record is kept verbatim. Whenever it is rendered, a fixed limitation note is shown with it: "This passage is an older career-objective narrative; later dated roles supersede it." The LLM may not select it as the only evidence for questions about the *current* role.

## Retrieval aliases: freeze
The aliases were written by AI from the CV wording before any evaluation question existed. They are **frozen once Vu approves them**, and that freeze must happen **before** the eval dataset is written. After the freeze, any alias change needs a documented reason in `docs/ai-usage.md`, and the baseline evaluation results are kept, never overwritten.
