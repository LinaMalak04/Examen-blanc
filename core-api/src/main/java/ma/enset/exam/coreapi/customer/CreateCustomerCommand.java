package ma.enset.exam.coreapi.customer;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

public record CreateCustomerCommand(@TargetAggregateIdentifier String id, String name, String address, String email, String phone) {}
