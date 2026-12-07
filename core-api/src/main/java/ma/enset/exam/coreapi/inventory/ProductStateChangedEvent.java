package ma.enset.exam.coreapi.inventory;

public record ProductStateChangedEvent(String id, ProductState state) {}
