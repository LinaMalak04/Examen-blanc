package ma.enset.exam.customerservice.query.handlers;

import ma.enset.exam.coreapi.customer.CustomerCreatedEvent;
import ma.enset.exam.coreapi.customer.CustomerUpdatedEvent;
import ma.enset.exam.coreapi.customer.GetAllCustomersQuery;
import ma.enset.exam.coreapi.customer.GetCustomerByIdQuery;
import ma.enset.exam.customerservice.query.dto.CustomerList;
import ma.enset.exam.customerservice.query.entities.Customer;
import ma.enset.exam.customerservice.query.repositories.CustomerRepository;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;

/** Projection : les evenements mettent a jour la base de lecture, les requetes la consultent. */
@Component
public class CustomerProjection {
    private final CustomerRepository customerRepository;

    public CustomerProjection(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @EventHandler
    public void on(CustomerCreatedEvent e) {
        customerRepository.save(new Customer(e.id(), e.name(), e.address(), e.email(), e.phone()));
    }

    @EventHandler
    public void on(CustomerUpdatedEvent e) {
        customerRepository.save(new Customer(e.id(), e.name(), e.address(), e.email(), e.phone()));
    }

    @QueryHandler
    public CustomerList handle(GetAllCustomersQuery query) {
        return new CustomerList(query.keyword() == null || query.keyword().isBlank()
                ? customerRepository.findAll()
                : customerRepository.findByNameContainingIgnoreCase(query.keyword()));
    }

    @QueryHandler
    public Customer handle(GetCustomerByIdQuery query) {
        return customerRepository.findById(query.id())
                .orElseThrow(() -> new IllegalArgumentException("Client introuvable : " + query.id()));
    }
}
