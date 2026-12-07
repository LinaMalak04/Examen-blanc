#!/usr/bin/env bash
# Jeu de donnees de demonstration, envoye via la gateway avec un jeton Keycloak (admin1).
# Usage : bash scripts/seed-data.sh   (necessite curl et node)
GW=${GW:-http://localhost:8888}
KC=${KC:-http://localhost:8180}
json() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{const o=JSON.parse(s);console.log(process.argv[1].split(".").reduce((a,k)=>a?.[k],o)??"")})' "$1"; }
TOKEN=$(curl -s -X POST "$KC/realms/exam-realm/protocol/openid-connect/token" \
  -d grant_type=password -d client_id=exam-frontend -d username=admin1 -d password=1234 | json access_token)
[ -z "$TOKEN" ] && { echo "Impossible d'obtenir un jeton Keycloak"; exit 1; }
post() { curl -s -X POST "$GW$1" -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" -d "$2" | tr -d '"'; }

echo "== Clients =="
C1=$(post /api/customers '{"name":"Hassan Alaoui","address":"12 Bd Zerktouni, Casablanca","email":"hassan.alaoui@mail.ma","phone":"0661234567"}')
C2=$(post /api/customers '{"name":"Salma Bennani","address":"5 Rue Ibn Sina, Rabat","email":"salma.bennani@mail.ma","phone":"0662345678"}')
C3=$(post /api/customers '{"name":"Youssef Idrissi","address":"20 Av. Hassan II, Mohammedia","email":"youssef.idrissi@mail.ma","phone":"0663456789"}')
echo "$C1 $C2 $C3"

echo "== Categories =="
CAT1=$(post /api/categories '{"name":"Informatique","description":"Ordinateurs, ecrans et accessoires"}')
CAT2=$(post /api/categories '{"name":"Telephonie","description":"Smartphones et tablettes"}')
CAT3=$(post /api/categories '{"name":"Impression","description":"Imprimantes et consommables"}')
echo "$CAT1 $CAT2 $CAT3"

echo "== Produits =="
P1=$(post /api/products "{\"name\":\"Ordinateur portable HP\",\"price\":8500,\"quantity\":500,\"state\":\"DISPONIBLE\",\"categoryId\":\"$CAT1\"}")
P2=$(post /api/products "{\"name\":\"Ecran Dell 27 pouces\",\"price\":2100,\"quantity\":800,\"state\":\"DISPONIBLE\",\"categoryId\":\"$CAT1\"}")
P3=$(post /api/products "{\"name\":\"Smartphone Samsung A55\",\"price\":4300,\"quantity\":600,\"state\":\"DISPONIBLE\",\"categoryId\":\"$CAT2\"}")
P4=$(post /api/products "{\"name\":\"Imprimante Canon\",\"price\":1200,\"quantity\":3,\"state\":\"DISPONIBLE\",\"categoryId\":\"$CAT3\"}")
P5=$(post /api/products "{\"name\":\"Tablette Lenovo\",\"price\":2900,\"quantity\":0,\"state\":\"PRODUCTION\",\"categoryId\":\"$CAT2\"}")
echo "$P1 $P2 $P3 $P4 $P5"
sleep 2

echo "== Commandes =="
post /api/orders "{\"customerId\":\"$C1\",\"deliveryAddress\":\"\",\"lines\":[{\"productId\":\"$P1\",\"quantity\":1,\"discount\":5},{\"productId\":\"$P2\",\"quantity\":2,\"discount\":0}]}"; echo
post /api/orders "{\"customerId\":\"$C2\",\"lines\":[{\"productId\":\"$P3\",\"quantity\":2,\"discount\":10}]}"; echo
post /api/orders "{\"customerId\":\"$C3\",\"lines\":[{\"productId\":\"$P4\",\"quantity\":5,\"discount\":0}]}"; echo
post /api/orders "{\"customerId\":\"$C1\",\"lines\":[{\"productId\":\"$P5\",\"quantity\":1,\"discount\":0}]}"; echo
