package ma.enset.exam.inventoryservice.command.aggregates;

import ma.enset.exam.coreapi.inventory.CategoryCreatedEvent;
import ma.enset.exam.coreapi.inventory.CreateCategoryCommand;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;

import static org.axonframework.modelling.command.AggregateLifecycle.apply;

@Aggregate
public class CategoryAggregate {
    @AggregateIdentifier
    private String id;
    private String name;

    protected CategoryAggregate() {
    }

    @CommandHandler
    public CategoryAggregate(CreateCategoryCommand cmd) {
        if (cmd.name() == null || cmd.name().isBlank())
            throw new IllegalArgumentException("Le nom de la categorie est obligatoire");
        apply(new CategoryCreatedEvent(cmd.id(), cmd.name(), cmd.description()));
    }

    @EventSourcingHandler
    public void on(CategoryCreatedEvent event) {
        this.id = event.id();
        this.name = event.name();
    }
}
