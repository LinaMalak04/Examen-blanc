package ma.enset.exam.coreapi.customer;

public record CustomerUpdatedEvent(String id, String name, String address, String email, String phone) {}
