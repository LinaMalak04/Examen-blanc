package ma.enset.exam.coreapi.inventory;

public record ProductStockReservationRejectedEvent(String productId, String orderId, int quantity, String reason) {}
