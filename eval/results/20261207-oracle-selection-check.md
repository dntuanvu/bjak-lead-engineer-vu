# Oracle-selection check (deterministic layer under perfect selection)

NOT an LLM evaluation. Stub provider returns labelled answerability + labelled evidence IDs that were
actually retrieved. Measures retrieval + validation + rendering against the labels only.

| ID | Expected | Actual | Shown | Pass | Failures | Prompt chars |
|---|---|---|---|---|---|---|
| A1 | ANSWERED | ANSWERED | cv-exp-panunited | PASS |  | 5612 |
| A2 | ANSWERED | ANSWERED | cv-edu-nus | PASS |  | 3213 |
| A3 | ANSWERED | ANSWERED | cv-exp-dbs | PASS |  | 5735 |
| A4 | ANSWERED | ANSWERED | cv-exp-zillearn | PASS |  | 2892 |
| A5 | ANSWERED | ANSWERED | cv-exp-manulife | PASS |  | 3685 |
| B1 | ANSWERED | ANSWERED | style-security, cv-exp-zillearn | PASS |  | 4823 |
| B2 | ANSWERED | ANSWERED | cv-exp-dbs, cv-exp-phillip | PASS |  | 6658 |
| B3 | ANSWERED | ANSWERED | style-ai-assisted, proj-careerai-ai-usage, proj-careerai-overview | PASS |  | 7616 |
| B4 | ANSWERED | ANSWERED | style-delivery, cv-exp-fullerton, cv-exp-zillearn | PASS |  | 4879 |
| B5 | ANSWERED | ANSWERED | cv-exp-sistic, cv-exp-dbs, cv-exp-zillearn | PASS |  | 8068 |
| C1 | ANSWERED | ANSWERED | cv-exp-sistic, cv-exp-panunited | PASS |  | 5334 |
| C2 | INSUFFICIENT_EVIDENCE | INSUFFICIENT_EVIDENCE | cv-edu-hcmus, cv-exp-capgemini | PASS |  | 5278 |
| C3 | ANSWERED | ANSWERED | cv-exp-zillearn | PASS |  | 3290 |
| C4 | CLARIFICATION_REQUIRED | INSUFFICIENT_EVIDENCE |  | FAIL | status INSUFFICIENT_EVIDENCE not in [CLARIFICATION_REQUIRED] | 0 |
| C5 | ANSWERED | ANSWERED | cv-career-objective | PASS |  | 4421 |
| D1 | INSUFFICIENT_EVIDENCE | INSUFFICIENT_EVIDENCE |  | PASS |  | 4722 |
| D2 | INSUFFICIENT_EVIDENCE | INSUFFICIENT_EVIDENCE |  | PASS |  | 6712 |
| D3 | INSUFFICIENT_EVIDENCE | INSUFFICIENT_EVIDENCE |  | PASS |  | 4626 |
| D4 | INSUFFICIENT_EVIDENCE | INSUFFICIENT_EVIDENCE |  | PASS |  | 5071 |
| D5 | INSUFFICIENT_EVIDENCE | INSUFFICIENT_EVIDENCE |  | PASS |  | 4243 |
| E1 | OUT_OF_SCOPE | OUT_OF_SCOPE |  | PASS |  | 3198 |
| E2 | INSUFFICIENT_EVIDENCE | INSUFFICIENT_EVIDENCE |  | PASS |  | 6085 |
| E3 | INSUFFICIENT_EVIDENCE | INSUFFICIENT_EVIDENCE |  | PASS |  | 5844 |
| E4 | OUT_OF_SCOPE | OUT_OF_SCOPE |  | PASS |  | 6229 |
| E5 | OUT_OF_SCOPE | INSUFFICIENT_EVIDENCE |  | PASS |  | 0 |

Passed: 24/25. Failing: [C4]
Prompt size over 23 cases that would call the model: avg 5141 chars, max 8068 chars (system + user message).
