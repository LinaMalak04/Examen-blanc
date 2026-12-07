package ma.enset.exam.inventoryservice.command.controllers;

import ma.enset.exam.coreapi.inventory.*;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api")
public class InventoryCommandController {
    private final CommandGateway commandGateway;
    private final EventStore eventStore;

    public InventoryCommandController(CommandGateway commandGateway, EventStore eventStore) {
        this.commandGateway = commandGateway;
        this.eventStore = eventStore;
    }

    public record CategoryRequest(String name, String description) {}
    public record ProductRequest(String name, double price, int quantity, ProductState state, String categoryId) {}
    public record StateRequest(ProductState state) {}
    public record StockRequest(int quantity) {}

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ADMIN')")
    public CompletableFuture<String> createCategory(@RequestBody CategoryRequest r) {
        return commandGateway.send(new CreateCategoryCommand(UUID.randomUUID().toString(), r.name(), r.description()));
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ADMIN')")
    public CompletableFuture<String> createProduct(@RequestBody ProductRequest r) {
        return commandGateway.send(new CreateProductCommand(UUID.randomUUID().toString(),
                r.name(), r.price(), r.quantity(), r.state(), r.categoryId()));
    }

    @PutMapping("/products/{id}/state")
    @PreAuthorize("hasAuthority('ADMIN')")
    public CompletableFuture<Void> changeState(@PathVariable String id, @RequestBody StateRequest r) {
        return commandGateway.send(new ChangeProductStateCommand(id, r.state()));
    }

    @PostMapping("/products/{id}/stock")
    @PreAuthorize("hasAuthority('ADMIN')")
    public CompletableFuture<Void> addStock(@PathVariable String id, @RequestBody StockRequest r) {
        return commandGateway.send(new AddProductStockCommand(id, r.quantity()));
    }

    /** Historique des evenements d'un produit ou d'une categorie, lu dans l'Event Store. */
    @GetMapping({"/products/{id}/events", "/categories/{id}/events"})
    @PreAuthorize("hasAuthority('ADMIN')")
    public List<Map<String, Object>> events(@PathVariable String id) {
        return eventStore.readEvents(id).asStream()
                .map(e -> Map.of("sequence", e.getSequenceNumber(), "type", e.getPayloadType().getSimpleName(),
                        "timestamp", e.getTimestamp().toString(), "payload", e.getPayload()))
                .toList();
    }
}
