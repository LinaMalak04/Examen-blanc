package ma.enset.exam.orderservice.command.sagas;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;
import ma.enset.exam.coreapi.inventory.ProductStockReservationRejectedEvent;
import ma.enset.exam.coreapi.inventory.ProductStockReservedEvent;
import ma.enset.exam.coreapi.inventory.ReleaseProductStockCommand;
import ma.enset.exam.coreapi.inventory.ReserveProductStockCommand;
import ma.enset.exam.coreapi.order.*;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.modelling.saga.SagaEventHandler;
import org.axonframework.modelling.saga.SagaLifecycle;
import org.axonframework.modelling.saga.StartSaga;
import org.axonframework.spring.stereotype.Saga;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Saga de reservation du stock (transaction distribuee entre order-service et inventory-service).
 * OrderCreated -> une reservation par produit -> toutes acceptees : ACTIVATED
 *                                              -> au moins un refus : liberation des reservations faites + ABANDONED
 */
@Saga
@Getter
@Setter
public class OrderStockSaga {
    @Autowired
    @JsonIgnore
    private transient CommandGateway commandGateway;

    private String orderId;
    private Set<String> pendingProducts = new HashSet<>();
    private Map<String, Integer> reserved = new HashMap<>();
    private String refusal;

    @StartSaga
    @SagaEventHandler(associationProperty = "orderId")
    public void on(OrderCreatedEvent event) {
        this.orderId = event.orderId();
        Map<String, Integer> quantities = new HashMap<>();
        event.lines().forEach(l -> quantities.merge(l.productId(), l.quantity(), Integer::sum));
        pendingProducts.addAll(quantities.keySet());
        quantities.forEach((productId, quantity) ->
                commandGateway.send(new ReserveProductStockCommand(productId, orderId, quantity))
                        .exceptionally(ex -> {
                            // produit inexistant ou service indisponible : on abandonne la commande
                            commandGateway.send(new ChangeOrderStatusCommand(orderId, OrderStatus.ABANDONED,
                                    "Reservation impossible pour le produit " + productId));
                            return null;
                        }));
    }

    @SagaEventHandler(associationProperty = "orderId")
    public void on(ProductStockReservedEvent event) {
        reserved.put(event.productId(), event.quantity());
        pendingProducts.remove(event.productId());
        checkCompletion();
    }

    @SagaEventHandler(associationProperty = "orderId")
    public void on(ProductStockReservationRejectedEvent event) {
        refusal = event.reason();
        pendingProducts.remove(event.productId());
        checkCompletion();
    }

    @SagaEventHandler(associationProperty = "orderId")
    public void on(OrderStatusChangedEvent event) {
        if (event.status() == OrderStatus.ABANDONED) {
            releaseReservedStock();
            SagaLifecycle.end();
        } else if (event.status() == OrderStatus.ACTIVATED) {
            SagaLifecycle.end();
        }
    }

    private void checkCompletion() {
        if (!pendingProducts.isEmpty()) return;
        if (refusal == null) {
            commandGateway.send(new ChangeOrderStatusCommand(orderId, OrderStatus.ACTIVATED, "Stock reserve"));
        } else {
            commandGateway.send(new ChangeOrderStatusCommand(orderId, OrderStatus.ABANDONED, refusal));
        }
    }

    private void releaseReservedStock() {
        reserved.forEach((productId, quantity) ->
                commandGateway.send(new ReleaseProductStockCommand(productId, orderId, quantity)));
        reserved.clear();
    }
}
