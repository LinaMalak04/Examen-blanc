package ma.enset.exam.customerservice.query.controllers;

import ma.enset.exam.coreapi.customer.GetAllCustomersQuery;
import ma.enset.exam.coreapi.customer.GetCustomerByIdQuery;
import ma.enset.exam.customerservice.query.dto.CustomerList;
import ma.enset.exam.customerservice.query.entities.Customer;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/customers")
public class CustomerQueryController {
    private final QueryGateway queryGateway;

    public CustomerQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USER')")
    public CompletableFuture<List<Customer>> customers(@RequestParam(defaultValue = "") String keyword) {
        return queryGateway.query(new GetAllCustomersQuery(keyword), ResponseTypes.instanceOf(CustomerList.class))
                .thenApply(CustomerList::items);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER')")
    public CompletableFuture<Customer> customer(@PathVariable String id) {
        return queryGateway.query(new GetCustomerByIdQuery(id), ResponseTypes.instanceOf(Customer.class));
    }
}
