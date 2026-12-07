package ma.enset.exam.coreapi.inventory;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record ChangeProductStateCommand(@TargetAggregateIdentifier String id, ProductState state) {}
