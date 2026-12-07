package ma.enset.exam.coreapi.inventory;

public record ProductStockReleasedEvent(String productId, String orderId, int quantity, int newQuantity) {}
