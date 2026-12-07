package ma.enset.exam.orderservice.command.aggregates;

import ma.enset.exam.coreapi.order.*;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.axonframework.modelling.command.AggregateLifecycle.apply;

/** Commande event-sourcee : creation avec ses lignes puis cycle de vie du statut. */
@Aggregate
public class OrderAggregate {
    @AggregateIdentifier
    private String orderId;
    private OrderStatus status;

    protected OrderAggregate() {
    }

    @CommandHandler
    public OrderAggregate(CreateOrderCommand cmd) {
        if (cmd.customerId() == null) throw new IllegalArgumentException("Le client est obligatoire");
        if (cmd.lines() == null || cmd.lines().isEmpty()) throw new IllegalArgumentException("Une commande doit contenir au moins une ligne");
        if (cmd.deliveryDate() != null && cmd.deliveryDate().isBefore(LocalDate.now()))
            throw new IllegalArgumentException("La date de livraison est deja passee");
        for (OrderLineDTO line : cmd.lines()) {
            if (line.quantity() <= 0) throw new IllegalArgumentException("Quantite invalide pour le produit " + line.productId());
            if (line.discount() < 0 || line.discount() > 100) throw new IllegalArgumentException("La remise doit etre entre 0 et 100 %");
        }
        List<OrderLineDTO> lines = cmd.lines().stream()
                .map(l -> new OrderLineDTO(UUID.randomUUID().toString(), l.productId(), l.quantity(), l.unitPrice(), l.discount()))
                .toList();
        double total = Math.round(lines.stream().mapToDouble(OrderLineDTO::amount).sum() * 100) / 100.0;
        apply(new OrderCreatedEvent(cmd.orderId(), cmd.customerId(), Instant.now(), cmd.deliveryDate(),
                cmd.deliveryAddress(), OrderStatus.CREATED, lines, total));
    }

    @CommandHandler
    public void handle(ChangeOrderStatusCommand cmd) {
        if (!status.canMoveTo(cmd.status()))
            throw new IllegalStateException("Transition impossible : " + status + " -> " + cmd.status());
        apply(new OrderStatusChangedEvent(orderId, status, cmd.status(), cmd.reason()));
    }

    @EventSourcingHandler
    public void on(OrderCreatedEvent e) {
        this.orderId = e.orderId();
        this.status = e.status();
    }

    @EventSourcingHandler
    public void on(OrderStatusChangedEvent e) {
        this.status = e.status();
    }
}
