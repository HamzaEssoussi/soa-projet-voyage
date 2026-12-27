#!/usr/bin/env bash
# Rejoue les scénarios de démonstration sur la pile Docker et vérifie chaque résultat.
# Prérequis : docker compose up -d --build. Usage : bash scripts/scenarios.sh
set -u
cd "$(dirname "$0")/.."

ORCH=localhost:8080/api/v1 PAIE=localhost:8081/api/v1 HOTEL=localhost:8082/api/v1 VOLS=localhost:8083/api/v1
CLIENT=client1:client1-pass
ADMIN=admin:admin-pass
ID_DEMO=$(date +%s)
OK=0 KO=0
CODE="" CORPS=""

appel() { # appel <arguments curl> : remplit CODE et CORPS
  local sortie
  sortie=$(curl -s -m 30 -w '\n%{http_code}' -H 'Content-Type: application/json' "$@")
  CODE=${sortie##*$'\n'}
  CORPS=${sortie%$'\n'*}
}
champ() { sed -nE "s/.*\"$1\":\"?([^\",}]*)\"?[,}].*/\1/p" <<<"$CORPS"; }
verifier() { # verifier <libellé> <attendu> <obtenu>
  if [ "$2" = "$3" ]; then OK=$((OK + 1)); printf '  [OK] %s : %s\n' "$1" "$3"
  else KO=$((KO + 1)); printf '  [KO] %s : attendu %s, obtenu %s\n         %s\n' "$1" "$2" "$3" "$CORPS"; fi
}
solde() { appel -u "$ADMIN" "$PAIE/comptes/$1"; champ solde; }
sieges() { appel "$VOLS/vols/$1"; champ nombreSiegesDispo; }
libres() { appel "$HOTEL/chambres/$1/disponibilite?dateArrivee=$D1&dateDepart=$D2"; champ disponibles; }
date_vol() { # première date du vol <numero> après <date>
  appel "$VOLS/vols?size=100"
  tr '{' '\n' <<<"$CORPS" | grep "\"numero\":\"$1\"" | sed -nE 's/.*"dateDepart":"([^"]+)".*/\1/p' | sort | awk -v d="$2" '$0 > d' | head -1
}
demande() { # demande <compte> <vol> <places> <chambre> [retour]
  local retour=""
  [ $# -ge 5 ] && retour=",\"numeroVolRetour\":\"$5\",\"dateVolRetour\":\"$D2\""
  echo "{\"compte\":\"$1\",\"numeroVol\":\"$2\",\"dateVol\":\"$D1\",\"places\":$3,\"chambreId\":$4,\"dateArrivee\":\"$D1\",\"dateDepart\":\"$D2\",\"chambres\":1$retour}"
}
reserver() { # reserver <identifiants> <clé> <corps>
  appel -u "$1" -X POST "$ORCH/reservations" -H "Idempotency-Key: $2-$ID_DEMO" -d "$3"
}
attendre_statut() { # attendre_statut <id> <statut> <secondes>
  for _ in $(seq 1 "$3"); do
    appel -u "$CLIENT" "$ORCH/reservations/$1"
    [ "$(champ statut)" = "$2" ] && return
    sleep 1
  done
}

D1=$(date_vol TU714 0000)
D2=$(date_vol TU715 "$D1")
echo "Vol aller TU714 le $D1, retour TU715 le $D2"

echo; echo "1. Réservation complète (vol aller-retour + hôtel + paiement)"
S0=$(solde TN001) P0=$(sieges "TU714/$D1")
reserver "$CLIENT" succes "$(demande TN001 TU714 1 2 TU715)"
verifier "code HTTP" 201 "$CODE"
verifier "statut" CONFIRMEE "$(champ statut)"
ID1=$(champ id)
verifier "sièges restants" $((P0 - 1)) "$(sieges "TU714/$D1")"
S1=$(solde TN001); echo "  solde : $S0 -> $S1"

echo; echo "2. Idempotence : même Idempotency-Key renvoyée"
reserver "$CLIENT" succes "$(demande TN001 TU714 1 2 TU715)"
verifier "même réservation" "$ID1" "$(champ id)"
verifier "solde inchangé" "$S1" "$(solde TN001)"
reserver "$CLIENT" succes "$(demande TN001 TU714 2 2 TU715)"
verifier "clé réutilisée avec un autre corps" 422 "$CODE"

echo; echo "3. Solde insuffisant : le vol et l'hôtel déjà réservés sont compensés"
P1=$(sieges "TU714/$D1") L1=$(libres 2)
reserver client2:client2-pass solde "$(demande TN002 TU714 1 2)"
verifier "code HTTP" 409 "$CODE"; echo "  $CORPS"
verifier "sièges rendus" "$P1" "$(sieges "TU714/$D1")"
verifier "chambres rendues" "$L1" "$(libres 2)"

echo; echo "4. Paiement en panne : compensation différée puis convergence"
docker compose stop paiement-service >/dev/null 2>&1
reserver "$CLIENT" panne "$(demande TN001 TU714 1 2)"
verifier "code HTTP (résultat non définitif)" 202 "$CODE"
verifier "statut" ANNULATION_EN_COURS "$(champ statut)"
ID4=$(champ id)
verifier "sièges déjà rendus" "$P1" "$(sieges "TU714/$D1")"
docker compose start paiement-service >/dev/null 2>&1
echo "  paiement redémarré, attente de la reprise automatique (toutes les 15 s)"
attendre_statut "$ID4" ECHOUEE 60
verifier "statut final" ECHOUEE "$(champ statut)"
verifier "solde inchangé" "$S1" "$(solde TN001)"

echo; echo "5. Annulation par le client : partielle, puis totale"
appel -u "$CLIENT" -X POST "$ORCH/reservations/$ID1/annulations" -d '{"element":"HOTEL"}'
verifier "statut" PARTIELLEMENT_ANNULEE "$(champ statut)"
appel -u "$CLIENT" -X POST "$ORCH/reservations/$ID1/annulations" -d '{"element":"TOUT"}'
verifier "statut" ANNULEE "$(champ statut)"
verifier "remboursement intégral (plus de 7 jours avant)" "$S0" "$(solde TN001)"

echo; echo "6. Contrôles HTTP"
appel "$ORCH/reservations"; verifier "sans authentification" 401 "$CODE"
appel -u "$CLIENT" "$PAIE/comptes"; verifier "rôle insuffisant" 403 "$CODE"
appel -u client2:client2-pass "$ORCH/reservations/$ID1"; verifier "réservation d'un autre client" 404 "$CODE"
appel -u "$CLIENT" -X POST "$ORCH/reservations" -d "$(demande TN001 TU714 1 2)"; verifier "Idempotency-Key absente" 400 "$CODE"
reserver "$CLIENT" capacite "$(demande TN001 TU714 5 2)"; verifier "capacité dépassée" 422 "$CODE"
appel -u "$ADMIN" -X PUT "$HOTEL/chambres/1" -d '{"type":"SIMPLE","capacite":1,"nombreTotal":10,"prixNuit":80}'
verifier "PUT sans If-Match" 428 "$CODE"
appel -u "$ADMIN" -X PUT "$HOTEL/chambres/1" -H 'If-Match: "ancien"' -d '{"type":"SIMPLE","capacite":1,"nombreTotal":10,"prixNuit":80}'
verifier "PUT avec ETag périmé" 412 "$CODE"
ETAG=$(curl -si "$HOTEL/chambres/1" | tr -d '\r' | sed -nE 's/^etag: //Ip')
appel "$HOTEL/chambres/1" -H "If-None-Match: $ETAG"; verifier "GET conditionnel" 304 "$CODE"

echo; echo "Résultat : $OK vérifications réussies, $KO échec(s)"
[ "$KO" -eq 0 ]
