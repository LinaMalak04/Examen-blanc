package ma.enset.exam.coreapi.inventory;

public record ProductStockAddedEvent(String id, int quantity, int newQuantity) {}
