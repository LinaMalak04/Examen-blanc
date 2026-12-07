#!/usr/bin/env bash
# Envoie des commandes aleatoires pendant N secondes (defaut 40) pour alimenter le Real time Data Analytics.
# Usage : bash scripts/simulate-orders.sh [duree_en_secondes]
GW=${GW:-http://localhost:8888}
KC=${KC:-http://localhost:8180}
DURATION=${1:-40}
TOKEN=$(curl -s -X POST "$KC/realms/exam-realm/protocol/openid-connect/token" -d grant_type=password \
  -d client_id=exam-frontend -d username=user1 -d password=1234 | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).access_token))')
ids() { curl -s "$GW$1" -H "Authorization: Bearer $TOKEN" | node -e "let s='';process.stdin.on('data',d=>s+=d).on('end',()=>console.log(JSON.parse(s).filter(x=>$2).map(x=>x.id).join(' ')))"; }
CUSTOMERS=($(ids /api/customers 'true'))
PRODUCTS=($(ids /api/products 'x.state==="DISPONIBLE" && x.quantity>50'))
echo "${#CUSTOMERS[@]} clients, ${#PRODUCTS[@]} produits disponibles, simulation pendant ${DURATION}s"
END=$((SECONDS + DURATION)); N=0
while [ $SECONDS -lt $END ]; do
  C=${CUSTOMERS[$((RANDOM % ${#CUSTOMERS[@]}))]}
  P=${PRODUCTS[$((RANDOM % ${#PRODUCTS[@]}))]}
  Q=$((RANDOM % 3 + 1)); D=$(( (RANDOM % 3) * 5 ))
  curl -s -o /dev/null -X POST "$GW/api/orders" -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
    -d "{\"customerId\":\"$C\",\"lines\":[{\"productId\":\"$P\",\"quantity\":$Q,\"discount\":$D}]}" &
  N=$((N + 1))
  sleep 0.$((RANDOM % 6 + 2))
done
wait
echo "$N commandes envoyees"
