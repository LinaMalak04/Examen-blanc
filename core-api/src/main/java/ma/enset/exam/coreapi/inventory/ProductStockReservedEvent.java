package ma.enset.exam.coreapi.inventory;

public record ProductStockReservedEvent(String productId, String orderId, int quantity, int newQuantity) {}
