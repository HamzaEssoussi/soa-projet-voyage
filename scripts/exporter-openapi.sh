#!/usr/bin/env bash
# Exporte les contrats OpenAPI des services démarrés vers docs/openapi/.
# Prérequis : docker compose --profile v2 up -d --build
set -eu
cd "$(dirname "$0")/.."
while read -r service port; do
  curl -sSf "localhost:$port/q/openapi" -o "docs/openapi/$service.yaml"
  echo "docs/openapi/$service.yaml"
done <<'LISTE'
orchestrateur 8080
paiement-service 8081
hotel-service 8082
vols-service 8083
hotel-service-v2 8084
LISTE
