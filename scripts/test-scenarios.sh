#!/usr/bin/env bash
# Scenarios de test de bout en bout (via la gateway) : securite, CQRS / Event Sourcing, Saga, cycle de vie.
GW=${GW:-http://localhost:8888}
KC=${KC:-http://localhost:8180}
token() { curl -s -X POST "$KC/realms/exam-realm/protocol/openid-connect/token" -d grant_type=password \
  -d client_id=exam-frontend -d username=$1 -d password=1234 | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).access_token))'; }
ADMIN=$(token admin1); USER=$(token user1)
call() { # call LIBELLE METHODE URL TOKEN [BODY]
  local auth=(); [ -n "$4" ] && auth=(-H "Authorization: Bearer $4")
  local out; out=$(curl -s -w "\n%{http_code}" -X "$2" "${auth[@]}" -H "Content-Type: application/json" ${5:+-d "$5"} "$GW$3")
  printf "%-62s -> HTTP %s  %s\n" "$1" "${out##*$'\n'}" "$(echo "${out%$'\n'*}" | cut -c1-120)"
}
pick() { node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>{const a=JSON.parse(s);const f=new Function("a","return "+process.argv[1]);console.log(f(a))})' "$1"; }

echo "===== 1. Securite (Keycloak + gateway + resource servers) ====="
call "GET /api/products sans jeton" GET /api/products ""
call "GET /api/products avec user1 (USER)" GET /api/products "$USER"
call "POST /api/customers avec user1 (USER) : reserve ADMIN" POST /api/customers "$USER" '{"name":"Test","email":"t@t.ma"}'
call "POST /api/customers avec un email invalide (ADMIN)" POST /api/customers "$ADMIN" '{"name":"Test","email":"pas-un-email"}'

PRODUCTS=$(curl -s "$GW/api/products" -H "Authorization: Bearer $ADMIN")
CUSTOMERS=$(curl -s "$GW/api/customers" -H "Authorization: Bearer $ADMIN")
HP=$(echo "$PRODUCTS" | pick 'a.find(p=>p.name.startsWith("Ordinateur")).id')
PRINTER=$(echo "$PRODUCTS" | pick 'a.find(p=>p.name.startsWith("Imprimante")).id')
C1=$(echo "$CUSTOMERS" | pick 'a[0].id')

echo
echo "===== 2. Commande par user1 + Saga (reservation du stock) ====="
stock() { curl -s "$GW/api/products/$1" -H "Authorization: Bearer $ADMIN" | pick 'a.quantity+" ("+a.state+")"'; }
echo "Stock imprimante avant : $(stock $PRINTER)"
ORDER=$(curl -s -X POST "$GW/api/orders" -H "Authorization: Bearer $USER" -H "Content-Type: application/json" \
  -d "{\"customerId\":\"$C1\",\"lines\":[{\"productId\":\"$PRINTER\",\"quantity\":3,\"discount\":10}]}" | tr -d '"')
echo "Commande creee par user1 : $ORDER"
sleep 3
echo "Statut apres la Saga : $(curl -s "$GW/api/orders/$ORDER" -H "Authorization: Bearer $USER" | pick 'a.status+" / total="+a.total+" / "+a.statusReason')"
echo "Stock imprimante apres : $(stock $PRINTER)"

echo
echo "===== 3. Cycle de vie de la commande (ADMIN) ====="
call "user1 essaie de passer la commande en PREPARATION" PUT /api/orders/$ORDER/status "$USER" '{"status":"PREPARATION"}'
call "Transition interdite ACTIVATED -> DELIVERED" PUT /api/orders/$ORDER/status "$ADMIN" '{"status":"DELIVERED"}'
call "ACTIVATED -> PREPARATION" PUT /api/orders/$ORDER/status "$ADMIN" '{"status":"PREPARATION"}'
call "PREPARATION -> ABANDONED (le stock doit etre rendu)" PUT /api/orders/$ORDER/status "$ADMIN" '{"status":"ABANDONED","reason":"Annulee par le client"}'
sleep 3
echo "Stock imprimante apres abandon : $(stock $PRINTER)"

echo
echo "===== 4. Event Sourcing : evenements de la commande et du produit dans Axon Server ====="
curl -s "$GW/api/orders/$ORDER/events" -H "Authorization: Bearer $ADMIN" | pick 'a.map(e=>"  #"+e.sequence+" "+e.type+(e.payload.status?" -> "+e.payload.status:"")).join("\n")'
echo "Produit imprimante :"
curl -s "$GW/api/products/$PRINTER/events" -H "Authorization: Bearer $ADMIN" | pick 'a.map(e=>"  #"+e.sequence+" "+e.type+(e.payload.newQuantity!==undefined?" (stock="+e.payload.newQuantity+")":"")+(e.payload.state?" -> "+e.payload.state:"")).join("\n")'

echo
echo "===== 5. Livraison complete d'une commande ====="
O2=$(curl -s -X POST "$GW/api/orders" -H "Authorization: Bearer $USER" -H "Content-Type: application/json" \
  -d "{\"customerId\":\"$C1\",\"lines\":[{\"productId\":\"$HP\",\"quantity\":1,\"discount\":0}]}" | tr -d '"')
sleep 3
for s in PREPARATION SHIPPED DELIVERED; do call "Commande ${O2:0:8} -> $s" PUT /api/orders/$O2/status "$ADMIN" "{\"status\":\"$s\"}"; done
sleep 2
echo "Statut final : $(curl -s "$GW/api/orders/$O2" -H "Authorization: Bearer $ADMIN" | pick 'a.status')"
