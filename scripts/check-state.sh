#!/usr/bin/env bash
# Affiche l'etat du systeme (partie Query) via la gateway.
GW=${GW:-http://localhost:8888}
KC=${KC:-http://localhost:8180}
TOKEN=$(curl -s -X POST "$KC/realms/exam-realm/protocol/openid-connect/token" \
  -d grant_type=password -d client_id=exam-frontend -d username=admin1 -d password=1234 |
  node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>console.log(JSON.parse(s).access_token))')
get() { curl -s "$GW$1" -H "Authorization: Bearer $TOKEN"; }
echo "== Produits (stock et etat) =="
get /api/products | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>JSON.parse(s).forEach(p=>console.log(`${p.name.padEnd(24)} ${String(p.price).padStart(6)} DH  stock=${String(p.quantity).padStart(4)}  ${p.state.padEnd(10)} ${p.category?.name??""}`)))'
echo "== Commandes =="
get /api/orders | node -e 'let s="";process.stdin.on("data",d=>s+=d).on("end",()=>JSON.parse(s).forEach(o=>console.log(`${o.id.slice(0,8)}  ${o.status.padEnd(10)} total=${String(o.total).padStart(8)}  lignes=${o.lines.length}  ${o.statusReason??""}`)))'
