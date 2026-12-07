package ma.enset.exam.coreapi.inventory;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record AddProductStockCommand(@TargetAggregateIdentifier String id, int quantity) {}
