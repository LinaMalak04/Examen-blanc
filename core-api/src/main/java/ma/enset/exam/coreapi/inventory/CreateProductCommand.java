package ma.enset.exam.coreapi.inventory;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record CreateProductCommand(@TargetAggregateIdentifier String id, String name, double price, int quantity, ProductState state, String categoryId) {}
