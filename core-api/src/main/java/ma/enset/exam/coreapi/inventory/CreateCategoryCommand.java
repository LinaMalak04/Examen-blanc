package ma.enset.exam.coreapi.inventory;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record CreateCategoryCommand(@TargetAggregateIdentifier String id, String name, String description) {}
