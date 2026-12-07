package ma.enset.exam.orderservice.query.controllers;

import ma.enset.exam.coreapi.order.GetAllOrdersQuery;
import ma.enset.exam.coreapi.order.GetOrderByIdQuery;
import ma.enset.exam.orderservice.query.dto.OrderList;
import ma.enset.exam.orderservice.query.entities.Order;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/orders")
public class OrderQueryController {
    private final QueryGateway queryGateway;

    public OrderQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USER')")
    public CompletableFuture<List<Order>> orders(@RequestParam(defaultValue = "") String customerId) {
        return queryGateway.query(new GetAllOrdersQuery(customerId), ResponseTypes.instanceOf(OrderList.class))
                .thenApply(OrderList::items);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER')")
    public CompletableFuture<Order> order(@PathVariable String id) {
        return queryGateway.query(new GetOrderByIdQuery(id), ResponseTypes.instanceOf(Order.class));
    }
}
