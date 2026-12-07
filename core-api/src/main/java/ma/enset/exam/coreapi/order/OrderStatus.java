package ma.enset.exam.coreapi.order;

import java.util.Map;
import java.util.Set;

/** Statut d'une commande : Creee, Activee, Abandonnee, En preparation, Expediee, Livree. */
public enum OrderStatus {
    CREATED, ACTIVATED, ABANDONED, PREPARATION, SHIPPED, DELIVERED;

    private static final Map<OrderStatus, Set<OrderStatus>> TRANSITIONS = Map.of(
            CREATED, Set.of(ACTIVATED, ABANDONED),
            ACTIVATED, Set.of(PREPARATION, ABANDONED),
            PREPARATION, Set.of(SHIPPED, ABANDONED),
            SHIPPED, Set.of(DELIVERED),
            DELIVERED, Set.of(),
            ABANDONED, Set.of()
    );

    public boolean canMoveTo(OrderStatus next) {
        return TRANSITIONS.get(this).contains(next);
    }
}
