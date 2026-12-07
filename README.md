# Examen blanc Systèmes Distribués : gestion de commandes en micro-services (CQRS, Event Sourcing)

Système distribué basé sur des micro-services et une architecture pilotée par les événements, qui respecte les
patterns **Event Sourcing** et **CQRS**. Il gère des clients, des produits (avec leurs catégories) et des commandes.

**Stack** : Spring Boot 3.5.6, Spring Cloud 2025.0.0 (Config, Eureka, Gateway, OpenFeign), Axon Framework 4.13.2,
Axon Server, MySQL 8.4, Kafka 7.6 (Confluent) et Kafka Streams, Keycloak 19 (OAuth2 / OIDC), Angular 20, Docker Compose.

| Service | Port | Rôle |
|---|---|---|
| `config-service` | 9999 | Configuration centralisée (Spring Cloud Config, dossier `config-repo/`) |
| `discovery-service` | 8761 | Annuaire Eureka |
| `gateway-service` | 8888 | Point d'entrée unique (Spring Cloud Gateway), routage `lb://`, CORS |
| `customer-service` | 8101 | Clients (commande + query) |
| `inventory-service` | 8102 | Catégories et produits, stock (commande + query) |
| `order-service` | 8103 | Commandes, Saga de réservation du stock, publication Kafka (commande + query) |
| `analytics-service` | 8104 | Real time Data Analytics avec Kafka Streams (fenêtres de 5 s) |
| `frontend` | 4200 | Application Angular |
| Axon Server | 8024 / 8124 | Event Store et bus de commandes, d'événements et de requêtes |
| MySQL | 3307 | Bases de lecture `customers_db`, `inventory_db`, `orders_db` |
| Keycloak | 8180 | Realm `exam-realm` (OAuth2 / OIDC) |
| Kafka | 29092 (réseau Docker) | Topics `orders` et `orders-analytics` |

---

## 1. Architecture technique

```mermaid
flowchart TB
    FE["Frontend Angular :4200"]
    KC["Keycloak :8180<br/>OAuth2 / OIDC"]
    GW["Gateway :8888"]
    subgraph TECH["Services techniques"]
      CFG["Config Service :9999"]
      EU["Eureka :8761"]
    end
    subgraph BUS["Micro-services fonctionnels (partie command | partie query)"]
      CU["customer-service :8101"]
      INV["inventory-service :8102"]
      ORD["order-service :8103<br/>+ Saga"]
    end
    AN["analytics-service :8104<br/>Kafka Streams"]
    AX[("Axon Server<br/>Event Store + bus de messages")]
    DB[("MySQL<br/>customers_db · inventory_db · orders_db")]
    K[["Kafka<br/>orders → orders-analytics"]]

    FE -- "login (code + PKCE)" --> KC
    FE -- "REST + JWT, SSE" --> GW
    GW -- "lb://" --> BUS
    GW --> AN
    TECH -. "configuration, découverte" .- GW
    TECH -. "configuration, découverte" .- BUS
    BUS -- "commandes, événements, requêtes" --> AX
    BUS -- "projections (query)" --> DB
    ORD -- "OpenFeign + JWT" --> CU & INV
    ORD -- "commandes créées" --> K --> AN
    BUS -. "clés publiques JWKS" .-> KC
```

**Principes**
- Chaque micro-service fonctionnel est découpé en deux parties indépendantes, dans deux packages :
  - **`command`** : contrôleur REST qui envoie des commandes, agrégat Axon event-sourcé, Saga. L'état n'est pas
    stocké en base : il est reconstruit à partir des événements conservés dans **Axon Server (Event Store)**.
  - **`query`** : projections (`@EventHandler`) qui maintiennent une base de lecture **MySQL**, et des
    `@QueryHandler` interrogés via le `QueryGateway`.
- Les messages (commandes, événements, requêtes) circulent par **Axon Server**, y compris d'un service à l'autre :
  la Saga d'`order-service` envoie des commandes à `inventory-service` et reçoit ses événements.
- Les classes partagées (commandes, événements, requêtes, énumérations) sont dans le module **`core-api`**.
- `order-service` publie chaque commande créée dans **Kafka**, que lit **analytics-service** (Kafka Streams).
- Tous les accès passent par la **gateway** et sont protégés par **Keycloak** : chaque service vérifie le JWT
  (signature, émetteur, expiration) et les rôles `USER` / `ADMIN`.

**Flux d'une commande** (Saga, transaction distribuée) :
```mermaid
sequenceDiagram
    participant FE as Frontend
    participant OC as order-service (command)
    participant AX as Axon Server
    participant PA as ProductAggregate (inventory)
    participant SG as OrderStockSaga
    FE->>OC: POST /api/orders (JWT)
    OC->>OC: OpenFeign : client existe ? prix des produits ?
    OC->>AX: CreateOrderCommand
    AX-->>SG: OrderCreatedEvent (début de la Saga)
    loop pour chaque produit
      SG->>AX: ReserveProductStockCommand
      AX->>PA: réservation
      PA-->>SG: ProductStockReservedEvent ou ProductStockReservationRejectedEvent
    end
    alt tout est réservé
      SG->>AX: ChangeOrderStatusCommand(ACTIVATED)
    else au moins un refus
      SG->>AX: ReleaseProductStockCommand (compensation des lignes réservées)
      SG->>AX: ChangeOrderStatusCommand(ABANDONED, motif)
    end
```

## 2. Diagramme de classes global

```mermaid
classDiagram
    direction LR
    class Customer {
      String id
      String name
      String address
      String email
      String phone
    }
    class Category {
      String id
      String name
      String description
    }
    class Product {
      String id
      String name
      double price
      int quantity
      ProductState state
    }
    class ProductState {
      <<enumeration>>
      DISPONIBLE
      RUPTURE
      PRODUCTION
      ABANDON
    }
    class Order {
      String id
      Instant orderDate
      LocalDate deliveryDate
      String deliveryAddress
      OrderStatus status
      String statusReason
      double total
    }
    class OrderLine {
      String id
      String productId
      int quantity
      double unitPrice
      double discount
      double amount
    }
    class OrderStatus {
      <<enumeration>>
      CREATED
      ACTIVATED
      ABANDONED
      PREPARATION
      SHIPPED
      DELIVERED
    }
    Category "1" <-- "*" Product : category
    Product --> ProductState
    Order "1" *-- "1..*" OrderLine : lines
    Order --> OrderStatus
    Order "*" --> "1" Customer : customerId
    OrderLine "*" --> "1" Product : productId

    class CustomerAggregate {
      <<Aggregate>>
      +CustomerAggregate(CreateCustomerCommand)
      +handle(UpdateCustomerCommand)
    }
    class ProductAggregate {
      <<Aggregate>>
      +ProductAggregate(CreateProductCommand)
      +handle(ChangeProductStateCommand)
      +handle(AddProductStockCommand)
      +handle(ReserveProductStockCommand)
      +handle(ReleaseProductStockCommand)
    }
    class OrderAggregate {
      <<Aggregate>>
      +OrderAggregate(CreateOrderCommand)
      +handle(ChangeOrderStatusCommand)
    }
    class OrderStockSaga {
      <<Saga>>
      Set pendingProducts
      Map reserved
      String refusal
    }
    OrderStockSaga ..> OrderAggregate : ChangeOrderStatusCommand
    OrderStockSaga ..> ProductAggregate : Reserve / ReleaseProductStockCommand
```

Les entités `Customer`, `Category`, `Product`, `Order`, `OrderLine` sont celles de la partie **Query** (JPA / MySQL).
Entre micro-services, les liens sont faits par identifiant (`customerId`, `productId`) : chaque service a sa propre base.

| Commandes (`core-api`) | Événements |
|---|---|
| `CreateCustomerCommand`, `UpdateCustomerCommand` | `CustomerCreatedEvent`, `CustomerUpdatedEvent` |
| `CreateCategoryCommand` | `CategoryCreatedEvent` |
| `CreateProductCommand`, `ChangeProductStateCommand`, `AddProductStockCommand` | `ProductCreatedEvent`, `ProductStateChangedEvent`, `ProductStockAddedEvent` |
| `ReserveProductStockCommand`, `ReleaseProductStockCommand` | `ProductStockReservedEvent`, `ProductStockReservationRejectedEvent`, `ProductStockReleasedEvent` |
| `CreateOrderCommand`, `ChangeOrderStatusCommand` | `OrderCreatedEvent`, `OrderStatusChangedEvent` |

## 3. Axon Server et Kafka
Dans [`docker-compose.yml`](docker-compose.yml) : `axoniq/axonserver` (mode standalone, contexte `default`,
console http://localhost:8024), `confluentinc/cp-zookeeper` + `confluentinc/cp-kafka` 7.6.1, `mysql:8.4`.

![Axon Server](docs/captures/02-axon-server-dashboard.png)

> L'image `axoniq/axonserver:latest` démarre en mode « non enregistré » (essai de 12 h). Pour un usage plus long,
> il suffit d'enregistrer gratuitement le serveur sur platform.axoniq.io comme l'indique sa console.

## 4. customer-service
- `command/aggregates/CustomerAggregate` : validations (nom obligatoire, format de l'email), événements `CustomerCreated/Updated`.
- `query/handlers/CustomerProjection` : met à jour la table `customer`, répond à `GetAllCustomersQuery` (recherche par nom) et `GetCustomerByIdQuery`.
- API : `GET /api/customers[?keyword=]`, `GET /api/customers/{id}` (USER) ; `POST`, `PUT /api/customers/{id}` (ADMIN) ;
  `GET /api/customers/{id}/events` (ADMIN) : historique lu dans l'Event Store.

## 5. inventory-service
- `CategoryAggregate`, `ProductAggregate`. Règles du stock dans l'agrégat produit :
  réservation uniquement si le produit est `DISPONIBLE` et en quantité suffisante (sinon `ProductStockReservationRejectedEvent`
  avec le motif), passage en `RUPTURE` quand le stock tombe à 0, retour à `DISPONIBLE` après réapprovisionnement ou libération.
- API : `GET /api/categories`, `GET /api/products`, `GET /api/products/{id}` (USER) ; `POST /api/categories`, `POST /api/products`,
  `PUT /api/products/{id}/state`, `POST /api/products/{id}/stock` (ADMIN) ; `GET /api/products/{id}/events`.

## 6. order-service
- `OrderAggregate` : création (au moins une ligne, quantités > 0, remise entre 0 et 100 %, date de livraison future,
  total calculé avec les remises) et cycle de vie contrôlé :
  `CREATED → ACTIVATED | ABANDONED`, `ACTIVATED → PREPARATION | ABANDONED`, `PREPARATION → SHIPPED | ABANDONED`, `SHIPPED → DELIVERED`.
- `OrderCommandController` vérifie le client et lit le prix des produits par **OpenFeign** (via Eureka, avec propagation du JWT).
- `OrderStockSaga` : réservation du stock dans inventory-service, puis activation ou abandon avec compensation (voir le diagramme de séquence).
- `AbandonedOrderStockHandler` : si l'administrateur abandonne une commande déjà activée, le stock est rendu.
- `OrderKafkaPublisher` (processing group `kafka-publisher`) : publie chaque commande créée dans le topic Kafka `orders`.
- API : `GET /api/orders`, `GET /api/orders/{id}`, `POST /api/orders` (USER) ; `PUT /api/orders/{id}/status`, `GET /api/orders/{id}/events` (ADMIN).

## 7. Services techniques
- **config-service** : Spring Cloud Config en profil `native` ; `config-repo/application.properties` contient la configuration commune
  (Eureka, MySQL, Axon Server, Keycloak, Kafka), avec des variables d'environnement pour Docker (`${MYSQL_HOST:localhost}`…).
- **discovery-service** : Eureka Server.
- **gateway-service** : routes `/api/customers/**`, `/api/categories/**`, `/api/products/**`, `/api/orders/**`, `/api/analytics/**`
  vers `lb://NOM-DU-SERVICE`, et CORS pour le frontend.

![Eureka](docs/captures/01-eureka-services-enregistres.png)

## 8. Real time Data Analytics (Kafka Streams)
`analytics-service/streams/OrdersStreamConfig` :
`orders` → `groupBy` → `windowedBy(TimeWindows.ofSizeWithNoGrace(5 s))` → `aggregate(count, total)` → state store `orders-stats` + topic `orders-analytics`.
`GET /api/analytics/windows?seconds=60` interroge le store (interactive query), `GET /api/analytics/stream` envoie un instantané
par seconde en Server-Sent Events. Résultat réel pendant une simulation de commandes ([sortie](docs/resultats/analytics.txt)) :
```
01:24:30 -> 01:24:35  commandes=9   total=70225 DH
01:24:35 -> 01:24:40  commandes=10  total=118175 DH
01:24:40 -> 01:24:45  commandes=10  total=50010 DH
```
Le flux SSE ne contient que des statistiques agrégées ; il est public car `EventSource` ne peut pas envoyer d'en-tête `Authorization`.

![Analytics](docs/captures/11-analytics-temps-reel.png)

## 9. Frontend Angular
Angular 20, Bootstrap 5, Chart.js, keycloak-angular. Pages : Clients, Produits (et catégories), Commandes (création multi-lignes
avec remise, filtre par statut, pagination, actions de cycle de vie pour l'ADMIN), détail d'une commande avec son historique
d'événements, Analytics temps réel.

| | |
|---|---|
| ![](docs/captures/04-login-keycloak.png) Connexion Keycloak | ![](docs/captures/05-accueil-admin1.png) Accueil (admin1) |
| ![](docs/captures/06-clients-admin1-event-store.png) Clients + Event Store | ![](docs/captures/07-produits-admin1.png) Produits (ADMIN) |
| ![](docs/captures/08-commandes-formulaire-nouvelle-commande.png) Nouvelle commande | ![](docs/captures/09-commandes-admin1.png) Commandes (ADMIN) |
| ![](docs/captures/10-detail-commande-event-store.png) Détail + événements | ![](docs/captures/13-commandes-user1.png) Commandes vues par user1 (USER) |

## 10. Sécurité (OAuth2 / OIDC avec Keycloak)
- Realm [`keycloak/exam-realm.json`](keycloak/exam-realm.json) importé au démarrage : rôles `USER` et `ADMIN`, client public
  `exam-frontend` (Authorization Code + PKCE), utilisateurs `user1 / 1234` (USER) et `admin1 / 1234` (USER + ADMIN).
- Frontend : `provideKeycloak`, `includeBearerTokenInterceptor` (jeton ajouté aux appels vers la gateway), rafraîchissement
  automatique, guard par rôle.
- Micro-services : resource servers OAuth2. `JwtDecoder` sur le JWKS de Keycloak avec vérification de l'émetteur,
  `JwtAuthConverter` (rôles `realm_access.roles` → authorities), `@PreAuthorize` sur chaque endpoint.

Résultats ([`scripts/test-scenarios.sh`](scripts/test-scenarios.sh), exécuté sur le déploiement Docker,
[sortie complète](docs/resultats/test-scenarios-docker.txt)) :
```
GET /api/products sans jeton                          -> HTTP 401
GET /api/products avec user1 (USER)                   -> HTTP 200
POST /api/customers avec user1 (USER) : reserve ADMIN -> HTTP 403
POST /api/customers avec un email invalide (ADMIN)    -> HTTP 400  {"error":"Adresse mail invalide : pas-un-email"}
Stock imprimante avant : 3 (DISPONIBLE)
Statut apres la Saga : ACTIVATED / total=3240 / Stock reserve
Stock imprimante apres : 0 (RUPTURE)
user1 essaie de passer la commande en PREPARATION     -> HTTP 403
Transition interdite ACTIVATED -> DELIVERED           -> HTTP 400  {"error":"Transition impossible : ACTIVATED -> DELIVERED"}
PREPARATION -> ABANDONED (le stock doit etre rendu)   -> HTTP 200
Stock imprimante apres abandon : 3 (DISPONIBLE)
  #0 OrderCreatedEvent -> CREATED
  #1 OrderStatusChangedEvent -> ACTIVATED
  #2 OrderStatusChangedEvent -> PREPARATION
  #3 OrderStatusChangedEvent -> ABANDONED
```
Commandes refusées par la Saga lors du chargement des données ([`scripts/seed-data.sh`](scripts/seed-data.sh)) :
```
ABANDONED  Le produit Tablette Lenovo n'est pas disponible (PRODUCTION)
ABANDONED  Stock insuffisant pour Imprimante Canon : 3 disponible(s), 5 demande(s)
ACTIVATED  Stock reserve
```

## 11. Déploiement avec Docker Compose
[`docker-compose.yml`](docker-compose.yml) démarre les 14 conteneurs : MySQL, Axon Server, Zookeeper, Kafka, Keycloak (avec import du realm),
config, discovery, gateway, les 4 micro-services et le frontend (build Angular puis nginx). Chaque service Spring a son `Dockerfile`
(`eclipse-temurin:21-jre`), les dépendances de démarrage utilisent des `healthcheck`.

```bash
mvn -DskipTests package          # construit les jars
docker compose up -d --build     # construit les images et démarre tout
bash scripts/seed-data.sh        # données de démonstration (après ~1 min, le temps que tout soit enregistré dans Eureka)
bash scripts/simulate-orders.sh 60   # commandes aléatoires pour l'analytics
```
```
NAME                     IMAGE                              STATUS
exam-analytics-service   examen-blanc-analytics-service     Up 3 minutes
exam-axonserver          axoniq/axonserver:latest           Up 34 minutes
exam-config-service      examen-blanc-config-service        Up 3 minutes (healthy)
exam-customer-service    examen-blanc-customer-service      Up 3 minutes
exam-discovery-service   examen-blanc-discovery-service     Up 3 minutes (healthy)
exam-frontend            examen-blanc-frontend              Up 3 minutes
exam-gateway-service     examen-blanc-gateway-service       Up 3 minutes
exam-inventory-service   examen-blanc-inventory-service     Up 3 minutes
exam-kafka               confluentinc/cp-kafka:7.6.1        Up 3 minutes
exam-keycloak            quay.io/keycloak/keycloak:19.0.3   Up 3 minutes
exam-mysql               mysql:8.4                          Up 34 minutes (healthy)
exam-order-service       examen-blanc-order-service         Up 3 minutes
exam-zookeeper           confluentinc/cp-zookeeper:7.6.1    Up 3 minutes
```
Puis http://localhost:4200 (`admin1 / 1234` ou `user1 / 1234`).

---

## Difficultés rencontrées
- **Guava** : `netflix-infix` (dépendance d'Eureka) apporte guava 14, incompatible avec gRPC utilisé par le connecteur
  Axon Server (`NoSuchMethodError Preconditions.checkArgument`). Version 33 imposée dans le `dependencyManagement` du POM parent.
- **Requêtes Axon renvoyant une liste** : avec le sérialiseur Jackson, une `List<Product>` traverse Axon Server comme une `ArrayList`
  de maps (« not convertible to a List of the expected response type »). Les query handlers renvoient un record enveloppe
  (`ProductList(List<Product> items)`) dont le type générique est conservé.
- **Requêtes sans champ** : Jackson refuse de sérialiser un record vide ; les requêtes « tout lister » portent un mot-clé de recherche.
- **Saga et refus** : les refus de réservation sont publiés comme événements (`ProductStockReservationRejectedEvent`) plutôt que
  levés comme exceptions, pour que la Saga reçoive toutes les réponses et puisse compenser de façon déterministe.
