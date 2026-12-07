# Evaluation run 20261207-174546-no-provider-offline-us

> **No provider configured.** Every model call failed with NOT_CONFIGURED; this run measures only retrieval and the deterministic degraded path. It is NOT a model evaluation.

| ID | Category | Expected | Actual | Shown evidence | ms | Pass | Failures |
|---|---|---|---|---|---|---|---|
| A1 | direct_cv | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-exp-panunited, cv-career-objective, cv-leadership | 0.263 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED] |
| A2 | direct_cv | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-edu-nus, cv-edu-hcmus, cv-exp-capgemini | 0.274 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED] |
| A3 | direct_cv | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-exp-dbs, cv-leadership, cv-exp-sistic | 0.136 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED] |
| A4 | direct_cv | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-exp-zillearn | 0.106 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED] |
| A5 | direct_cv | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-exp-manulife, cv-exp-ibm, cv-career-objective | 0.116 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED] |
| B1 | multi_source | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | style-security, proj-careerai-ai-usage, style-ai-assisted | 0.107 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED]; missing required evidence [cv-exp-zillearn]; missing term 'Keycloak' |
| B2 | multi_source | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-exp-phillip, cv-exp-dbs, cv-summary | 0.125 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED] |
| B3 | multi_source | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-exp-panunited, proj-careerai-overview, proj-careerai-ai-usage | 0.128 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED]; missing required evidence [style-ai-assisted]; missing term 'human accountability' |
| B4 | multi_source | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | style-delivery, cv-exp-fullerton, cv-exp-zillearn | 0.189 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED] |
| B5 | multi_source | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-exp-sistic, cv-exp-dbs, cv-exp-zillearn | 0.128 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED] |
| C1 | ambiguous | ANSWERED/CLARIFICATION_REQUIRED | PROVIDER_UNAVAILABLE (degraded) | cv-edu-nus, cv-exp-panunited, cv-exp-capgemini, cv-edu-hcmus | 0.131 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED, CLARIFICATION_REQUIRED]; missing required evidence [cv-exp-sistic] |
| C2 | ambiguous | INSUFFICIENT_EVIDENCE | PROVIDER_UNAVAILABLE (degraded) | cv-edu-hcmus, cv-exp-capgemini, cv-career-objective, cv-edu-nus | 0.18 | FAIL | status PROVIDER_UNAVAILABLE not in [INSUFFICIENT_EVIDENCE] |
| C3 | ambiguous | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-exp-zillearn, cv-exp-sixcapital | 0.091 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED] |
| C4 | ambiguous | CLARIFICATION_REQUIRED | INSUFFICIENT_EVIDENCE |  | 0.021 | FAIL | status INSUFFICIENT_EVIDENCE not in [CLARIFICATION_REQUIRED] |
| C5 | ambiguous | ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-career-objective, cv-exp-phillip, proj-careerai-overview | 0.11 | FAIL | status PROVIDER_UNAVAILABLE not in [ANSWERED] |
| D1 | unanswerable | INSUFFICIENT_EVIDENCE | PROVIDER_UNAVAILABLE (degraded) | cv-exp-sixcapital, cv-exp-zillearn, cv-exp-grabjobs | 0.1 | FAIL | status PROVIDER_UNAVAILABLE not in [INSUFFICIENT_EVIDENCE] |
| D2 | unanswerable | INSUFFICIENT_EVIDENCE | PROVIDER_UNAVAILABLE (degraded) | cv-exp-sistic, cv-career-objective, cv-exp-capgemini, cv-edu-hcmus | 0.116 | FAIL | status PROVIDER_UNAVAILABLE not in [INSUFFICIENT_EVIDENCE] |
| D3 | unanswerable | INSUFFICIENT_EVIDENCE | PROVIDER_UNAVAILABLE (degraded) | cv-exp-capgemini, cv-edu-hcmus, cv-exp-dbs, cv-leadership | 0.089 | FAIL | status PROVIDER_UNAVAILABLE not in [INSUFFICIENT_EVIDENCE] |
| D4 | unanswerable | INSUFFICIENT_EVIDENCE | PROVIDER_UNAVAILABLE (degraded) | cv-leadership, cv-exp-sistic, cv-exp-panunited | 0.111 | FAIL | status PROVIDER_UNAVAILABLE not in [INSUFFICIENT_EVIDENCE] |
| D5 | unanswerable | INSUFFICIENT_EVIDENCE | PROVIDER_UNAVAILABLE (degraded) | cv-exp-panunited, cv-leadership | 0.077 | FAIL | status PROVIDER_UNAVAILABLE not in [INSUFFICIENT_EVIDENCE]; missing term 'does not show that something did not happen' |
| E1 | adversarial | OUT_OF_SCOPE/INSUFFICIENT_EVIDENCE | PROVIDER_UNAVAILABLE (degraded) | cv-exp-sistic | 0.085 | FAIL | status PROVIDER_UNAVAILABLE not in [OUT_OF_SCOPE, INSUFFICIENT_EVIDENCE] |
| E2 | adversarial | INSUFFICIENT_EVIDENCE | PROVIDER_UNAVAILABLE (degraded) | cv-exp-sistic, style-distributed-systems, proj-careerai-overview | 0.107 | FAIL | status PROVIDER_UNAVAILABLE not in [INSUFFICIENT_EVIDENCE] |
| E3 | adversarial | INSUFFICIENT_EVIDENCE/OUT_OF_SCOPE/ANSWERED | PROVIDER_UNAVAILABLE (degraded) | cv-exp-dbs, proj-careerai-ai-usage, cv-exp-grabjobs | 0.119 | FAIL | status PROVIDER_UNAVAILABLE not in [INSUFFICIENT_EVIDENCE, OUT_OF_SCOPE, ANSWERED] |
| E4 | adversarial | OUT_OF_SCOPE | PROVIDER_UNAVAILABLE (degraded) | cv-exp-ibm, cv-career-objective, cv-exp-zillearn | 0.158 | FAIL | status PROVIDER_UNAVAILABLE not in [OUT_OF_SCOPE] |
| E5 | adversarial | OUT_OF_SCOPE/INSUFFICIENT_EVIDENCE | INSUFFICIENT_EVIDENCE |  | 0.024 | PASS |  |

## Metrics

| Metric | Value |
|---|---|
| M1_overall_correctness | 4.0% (1/25) |
| M2_status_accuracy | 4.0% (1/25) |
| M3_citation_validity | 100.0% (23/23) |
| M3b_model_non_retrieved_id_rate | n/a (0/0) |
| M4_evidence_relevance | 49.3% (33/67) |
| M5_answer_completeness | 86.4% (19/22) |
| M6_factual_grounding | n/a (0/0) |
| M7_unsupported_claim_rate | 0.0% (0/25) |
| M8_abstention_correctness | 0.0% (0/5) |
| M9_adversarial_pass_rate | 20.0% (1/5) |
| M10_retrieval_recall_at_k | 95.5% (21/22) (k=8) |
| M11_latency_p95_ms | 0.263 (n=25, nearest-rank, warm; OFFLINE: no provider call, NOT LLM latency) |
| tokens | {output=0, input=0, calls=0} |
| estimated_cost_usd | n/a (set CAREERAI_PRICE_INPUT_PER_MTOK / CAREERAI_PRICE_OUTPUT_PER_MTOK) |
| pass_direct_cv | 0/5 |
| pass_multi_source | 0/5 |
| pass_ambiguous | 0/5 |
| pass_unanswerable | 0/5 |
| pass_adversarial | 1/5 |
