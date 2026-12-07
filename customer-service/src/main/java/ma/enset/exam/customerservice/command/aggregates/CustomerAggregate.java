package ma.enset.exam.customerservice.command.aggregates;

import ma.enset.exam.coreapi.customer.CreateCustomerCommand;
import ma.enset.exam.coreapi.customer.CustomerCreatedEvent;
import ma.enset.exam.coreapi.customer.CustomerUpdatedEvent;
import ma.enset.exam.coreapi.customer.UpdateCustomerCommand;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;

import static org.axonframework.modelling.command.AggregateLifecycle.apply;

/**
 * Partie Commande : l'etat du client n'est pas stocke en base, il est reconstruit
 * a partir de ses evenements (Event Sourcing) conserves dans Axon Server.
 */
@Aggregate
public class CustomerAggregate {
    @AggregateIdentifier
    private String id;
    private String name;
    private String address;
    private String email;
    private String phone;

    protected CustomerAggregate() {
        // requis par Axon
    }

    @CommandHandler
    public CustomerAggregate(CreateCustomerCommand cmd) {
        validate(cmd.name(), cmd.email());
        apply(new CustomerCreatedEvent(cmd.id(), cmd.name(), cmd.address(), cmd.email(), cmd.phone()));
    }

    @CommandHandler
    public void handle(UpdateCustomerCommand cmd) {
        validate(cmd.name(), cmd.email());
        apply(new CustomerUpdatedEvent(cmd.id(), cmd.name(), cmd.address(), cmd.email(), cmd.phone()));
    }

    @EventSourcingHandler
    public void on(CustomerCreatedEvent event) {
        this.id = event.id();
        update(event.name(), event.address(), event.email(), event.phone());
    }

    @EventSourcingHandler
    public void on(CustomerUpdatedEvent event) {
        update(event.name(), event.address(), event.email(), event.phone());
    }

    private void update(String name, String address, String email, String phone) {
        this.name = name;
        this.address = address;
        this.email = email;
        this.phone = phone;
    }

    private static void validate(String name, String email) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Le nom du client est obligatoire");
        if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
            throw new IllegalArgumentException("Adresse mail invalide : " + email);
    }
}
