package ma.enset.exam.coreapi.order;

import org.axonframework.modelling.command.TargetAggregateIdentifier;
import java.time.LocalDate;
import java.util.List;

public record CreateOrderCommand(@TargetAggregateIdentifier String orderId, String customerId, LocalDate deliveryDate, String deliveryAddress, List<OrderLineDTO> lines) {}
