package ma.enset.exam.coreapi.order;

public record OrderStatusChangedEvent(String orderId, OrderStatus oldStatus, OrderStatus status, String reason) {}
