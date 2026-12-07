#!/usr/bin/env bash
# Runs the 25-case evaluation through the real pipeline and prints a results table.
# Live model evaluation requires ANTHROPIC_API_KEY (e.g. `set -a; source .env; set +a`).
# Without it, the run is labelled "no-provider" and measures only retrieval + degraded mode.
# Usage: scripts/eval.sh [label]
set -euo pipefail
cd "$(dirname "$0")/.."
./mvnw -q -B -DskipTests package
java -jar target/careerai-0.1.0.jar \
  --spring.main.web-application-type=none \
  --careerai.eval.enabled=true \
  --careerai.eval.label="${1:-run}" \
  --logging.level.root=WARN
