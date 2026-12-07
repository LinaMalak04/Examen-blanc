package ma.enset.exam.customerservice.command.controllers;

import ma.enset.exam.coreapi.customer.CreateCustomerCommand;
import ma.enset.exam.coreapi.customer.UpdateCustomerCommand;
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
@RequestMapping("/api/customers")
public class CustomerCommandController {
    private final CommandGateway commandGateway;
    private final EventStore eventStore;

    public CustomerCommandController(CommandGateway commandGateway, EventStore eventStore) {
        this.commandGateway = commandGateway;
        this.eventStore = eventStore;
    }

    public record CustomerRequest(String name, String address, String email, String phone) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('ADMIN')")
    public CompletableFuture<String> create(@RequestBody CustomerRequest r) {
        return commandGateway.send(new CreateCustomerCommand(UUID.randomUUID().toString(),
                r.name(), r.address(), r.email(), r.phone()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('ADMIN')")
    public CompletableFuture<Void> update(@PathVariable String id, @RequestBody CustomerRequest r) {
        return commandGateway.send(new UpdateCustomerCommand(id, r.name(), r.address(), r.email(), r.phone()));
    }

    /** Historique des evenements du client, lu dans l'Event Store. */
    @GetMapping("/{id}/events")
    @PreAuthorize("hasAuthority('ADMIN')")
    public List<Map<String, Object>> events(@PathVariable String id) {
        return eventStore.readEvents(id).asStream()
                .map(e -> Map.of("sequence", e.getSequenceNumber(), "type", e.getPayloadType().getSimpleName(),
                        "timestamp", e.getTimestamp().toString(), "payload", e.getPayload()))
                .toList();
    }
}
