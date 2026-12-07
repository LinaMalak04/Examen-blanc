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

## Services techniques (point 7)
- **config-service** : Spring Cloud Config en profil `native` ; `config-repo/application.properties` contient la configuration commune
  (Eureka, MySQL, Axon Server, Keycloak, Kafka), avec des variables d'environnement pour Docker (`${MYSQL_HOST:localhost}`…).
- **discovery-service** : Eureka Server.
- **gateway-service** : routes `/api/customers/**`, `/api/categories/**`, `/api/products/**`, `/api/orders/**`, `/api/analytics/**`
  vers `lb://NOM-DU-SERVICE`, et CORS pour le frontend.

