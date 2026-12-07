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
2. **Clean.** CV wording is kept **verbatim**. Only layout was removed (bullets, headings). No sentence was paraphrased or strengthened. Contact details were removed (see below).
3. **Structure.** One `##` section per record, using the CV's natural units: summary, career narrative, each degree, the leadership summary, each role, and the skills list. A role's dates, title and bullets stay together in one record, so a citation always points at a complete, self-consistent unit.
4. **Metadata.**

   | Level | Fields |
   |---|---|
   | Source (front matter) | `source_id`, `title`, `source_file`, `provenance` (`real`/`synthetic`), `synthetic`, `last_updated`, `redactions` |
   | Record | stable `id` (in the heading), `category`, `period`, `aliases`, `stale` + `stale_note`, `conflict_group` + `conflict_note` |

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
- Tokenisation: lower-case, split on non-alphanumerics, drop stop words (including "vu" and "dinh", which appear in almost every question), strip a plural "s". Ties are broken by evidence ID, so results are deterministic.
- **Why lexical and not embeddings:** there are about 20 records. BM25 is explainable, deterministic and needs no model or index service. Its known weakness is vocabulary mismatch ("current role" vs "Jan 2025 – Present"). That is handled with hand-written `aliases` per record, and retrieval recall is measured in the evaluation, so the weakness shows up in the numbers.

## Adding a source
Drop a new `*.md` file with front matter into `knowledge/`. The loader picks up every `.md` file, so no code change is needed. A LinkedIn export, for example, would become `linkedin.md` with `provenance: real`. If a LinkedIn title disagreed with the CV, both records would get the same `conflict_group`.

If the corpus grew past a few thousand records, the change would be in `Bm25Index` (an external index such as Lucene/OpenSearch, or hybrid retrieval with embeddings). The record format and the citation contract would stay the same.

## Redacted or synthetic content

| Item | Treatment | Why |
|---|---|---|
| Home address, phone number, e-mail | Removed | Personal identifiers that don't help answer professional questions. A test asserts they're absent. |
| Employer and client names (Pan-United, SISTIC, DBS, AXA, GEODIS, etc.) | **Kept, as written in the CV. Pending owner confirmation.** | They're on the CV the owner shares with recruiters. |
| Working-style notes | **Synthetic placeholder** | No real source for working style has been provided yet. Every synthetic record must start with `SYNTHETIC`, and the loader enforces this. |

## Conflicts, gaps and stale facts
All candidates come from the real CV. **Pending owner confirmation.**

1. **Date overlap (modelled as a conflict).** The Bachelor degree runs *Sep 2005 – Sep 2009* (`cv-edu-hcmus`) and the first role, Capgemini, starts *Jul 2009* (`cv-exp-capgemini`). The two ranges overlap by about two months, and the CV doesn't explain it. Both records share `conflict_group: overlap-2009-study-vs-capgemini`. Planned behaviour: when an answer cites either record, the status becomes `CONFLICTING_EVIDENCE` and **both** records are shown with the conflict note. The system doesn't guess which date is right or invent an explanation such as "worked part-time before graduating".
2. **Stale narrative.** `cv-career-objective` describes becoming a Solution Architect as a future goal, and it stops at the startup period. It's flagged `stale: true`. Planned behaviour: the answer carries a limitation noting the record is out of date, and later dated roles take precedence.
