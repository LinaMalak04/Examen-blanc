package ma.enset.exam.inventoryservice.command.aggregates;

import ma.enset.exam.coreapi.inventory.*;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;

import static org.axonframework.modelling.command.AggregateLifecycle.apply;

/**
 * Produit event-sourced. Les regles de gestion du stock sont ici :
 * on ne reserve que si le produit est DISPONIBLE et en quantite suffisante,
 * un stock a 0 passe le produit en RUPTURE, un reapprovisionnement le remet DISPONIBLE.
 */
@Aggregate
public class ProductAggregate {
    @AggregateIdentifier
    private String id;
    private String name;
    private double price;
    private int quantity;
    private ProductState state;

    protected ProductAggregate() {
    }

    @CommandHandler
    public ProductAggregate(CreateProductCommand cmd) {
        if (cmd.name() == null || cmd.name().isBlank()) throw new IllegalArgumentException("Le nom du produit est obligatoire");
        if (cmd.price() <= 0) throw new IllegalArgumentException("Le prix doit etre positif");
        if (cmd.quantity() < 0) throw new IllegalArgumentException("La quantite ne peut pas etre negative");
        ProductState state = cmd.state() != null ? cmd.state() : ProductState.DISPONIBLE;
        if (cmd.quantity() == 0 && state == ProductState.DISPONIBLE) state = ProductState.RUPTURE;
        apply(new ProductCreatedEvent(cmd.id(), cmd.name(), cmd.price(), cmd.quantity(), state, cmd.categoryId()));
    }

    @CommandHandler
    public void handle(ChangeProductStateCommand cmd) {
        if (cmd.state() == state) return;
        if (cmd.state() == ProductState.DISPONIBLE && quantity == 0)
            throw new IllegalStateException("Impossible de rendre disponible un produit sans stock");
        apply(new ProductStateChangedEvent(id, cmd.state()));
    }

    @CommandHandler
    public void handle(AddProductStockCommand cmd) {
        if (cmd.quantity() <= 0) throw new IllegalArgumentException("La quantite ajoutee doit etre positive");
        apply(new ProductStockAddedEvent(id, cmd.quantity(), quantity + cmd.quantity()));
        if (state == ProductState.RUPTURE) apply(new ProductStateChangedEvent(id, ProductState.DISPONIBLE));
    }

    /** Reservation demandee par la Saga des commandes : un refus est publie comme evenement. */
    @CommandHandler
    public void handle(ReserveProductStockCommand cmd) {
        String refusal = null;
        if (state != ProductState.DISPONIBLE)
            refusal = "Le produit " + name + " n'est pas disponible (" + state + ")";
        else if (cmd.quantity() <= 0)
            refusal = "Quantite invalide pour " + name;
        else if (cmd.quantity() > quantity)
            refusal = "Stock insuffisant pour " + name + " : " + quantity + " disponible(s), " + cmd.quantity() + " demande(s)";
        if (refusal != null) {
            apply(new ProductStockReservationRejectedEvent(id, cmd.orderId(), cmd.quantity(), refusal));
            return;
        }
        int newQuantity = quantity - cmd.quantity();
        apply(new ProductStockReservedEvent(id, cmd.orderId(), cmd.quantity(), newQuantity));
        if (newQuantity == 0) apply(new ProductStateChangedEvent(id, ProductState.RUPTURE));
    }

    @CommandHandler
    public void handle(ReleaseProductStockCommand cmd) {
        apply(new ProductStockReleasedEvent(id, cmd.orderId(), cmd.quantity(), quantity + cmd.quantity()));
        if (state == ProductState.RUPTURE) apply(new ProductStateChangedEvent(id, ProductState.DISPONIBLE));
    }

    @EventSourcingHandler
    public void on(ProductCreatedEvent e) {
        this.id = e.id();
        this.name = e.name();
        this.price = e.price();
        this.quantity = e.quantity();
        this.state = e.state();
    }

    @EventSourcingHandler
    public void on(ProductStateChangedEvent e) {
        this.state = e.state();
    }

    @EventSourcingHandler
    public void on(ProductStockAddedEvent e) {
        this.quantity = e.newQuantity();
    }

    @EventSourcingHandler
    public void on(ProductStockReservedEvent e) {
        this.quantity = e.newQuantity();
    }

    @EventSourcingHandler
    public void on(ProductStockReleasedEvent e) {
        this.quantity = e.newQuantity();
    }
}
