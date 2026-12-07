package ma.enset.exam.analyticsservice.model;

/** Message publie par order-service dans le topic "orders". */
public record OrderMessage(String orderId, String customerId, double total, int items, String orderDate) {}
