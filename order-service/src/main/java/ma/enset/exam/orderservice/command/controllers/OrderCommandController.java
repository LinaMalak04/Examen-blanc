package ma.enset.exam.orderservice.command.controllers;

import feign.FeignException;
import ma.enset.exam.coreapi.order.ChangeOrderStatusCommand;
import ma.enset.exam.coreapi.order.CreateOrderCommand;
import ma.enset.exam.coreapi.order.OrderLineDTO;
import ma.enset.exam.coreapi.order.OrderStatus;
import ma.enset.exam.orderservice.command.feign.CustomerRestClient;
import ma.enset.exam.orderservice.command.feign.ProductRestClient;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/orders")
public class OrderCommandController {
    private final CommandGateway commandGateway;
    private final EventStore eventStore;
    private final CustomerRestClient customerRestClient;
    private final ProductRestClient productRestClient;

    public OrderCommandController(CommandGateway commandGateway, EventStore eventStore,
                                  CustomerRestClient customerRestClient, ProductRestClient productRestClient) {
        this.commandGateway = commandGateway;
        this.eventStore = eventStore;
        this.customerRestClient = customerRestClient;
        this.productRestClient = productRestClient;
    }

    public record LineRequest(String productId, int quantity, double discount) {}
    public record OrderRequest(String customerId, LocalDate deliveryDate, String deliveryAddress, List<LineRequest> lines) {}
    public record StatusRequest(OrderStatus status, String reason) {}

    /**
     * Le client et les prix sont verifies aupres des autres micro-services (OpenFeign + Eureka),
     * puis la commande est envoyee a l'agregat. La reservation du stock est faite par la Saga.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('USER')")
    public CompletableFuture<String> create(@RequestBody OrderRequest r) {
        CustomerRestClient.Customer customer;
        try {
            customer = customerRestClient.findCustomerById(r.customerId());
        } catch (FeignException e) {
            throw new IllegalArgumentException("Client introuvable : " + r.customerId());
        }
        if (r.lines() == null || r.lines().isEmpty()) throw new IllegalArgumentException("La commande est vide");
        List<OrderLineDTO> lines = r.lines().stream().map(l -> {
            ProductRestClient.Product product;
            try {
                product = productRestClient.findProductById(l.productId());
            } catch (FeignException e) {
                throw new IllegalArgumentException("Produit introuvable : " + l.productId());
            }
            return new OrderLineDTO(null, product.id(), l.quantity(), product.price(), l.discount());
        }).toList();
        String address = r.deliveryAddress() == null || r.deliveryAddress().isBlank() ? customer.address() : r.deliveryAddress();
        LocalDate deliveryDate = r.deliveryDate() != null ? r.deliveryDate() : LocalDate.now().plusDays(3);
        return commandGateway.send(new CreateOrderCommand(UUID.randomUUID().toString(), customer.id(), deliveryDate, address, lines));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAuthority('ADMIN')")
    public CompletableFuture<Void> changeStatus(@PathVariable String id, @RequestBody StatusRequest r) {
        return commandGateway.send(new ChangeOrderStatusCommand(id, r.status(), r.reason()));
    }

    @GetMapping("/{id}/events")
    @PreAuthorize("hasAuthority('ADMIN')")
    public List<Map<String, Object>> events(@PathVariable String id) {
        return eventStore.readEvents(id).asStream()
                .map(e -> Map.of("sequence", e.getSequenceNumber(), "type", e.getPayloadType().getSimpleName(),
                        "timestamp", e.getTimestamp().toString(), "payload", e.getPayload()))
                .toList();
    }
}
