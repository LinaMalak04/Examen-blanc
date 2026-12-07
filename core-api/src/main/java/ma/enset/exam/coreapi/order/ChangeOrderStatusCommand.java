package ma.enset.exam.coreapi.order;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record ChangeOrderStatusCommand(@TargetAggregateIdentifier String orderId, OrderStatus status, String reason) {}
