package ma.enset.exam.coreapi.order;

import java.time.LocalDate;
import java.time.Instant;
import java.util.List;

public record OrderCreatedEvent(String orderId, String customerId, Instant orderDate, LocalDate deliveryDate, String deliveryAddress, OrderStatus status, List<OrderLineDTO> lines, double total) {}
