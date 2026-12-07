package ma.enset.exam.coreapi.inventory;

public record ProductCreatedEvent(String id, String name, double price, int quantity, ProductState state, String categoryId) {}
