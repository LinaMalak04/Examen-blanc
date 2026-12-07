package ma.enset.exam.coreapi.inventory;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record ReserveProductStockCommand(@TargetAggregateIdentifier String productId, String orderId, int quantity) {}
