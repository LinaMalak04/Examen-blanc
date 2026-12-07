package ma.enset.exam.coreapi.inventory;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record ReleaseProductStockCommand(@TargetAggregateIdentifier String productId, String orderId, int quantity) {}
