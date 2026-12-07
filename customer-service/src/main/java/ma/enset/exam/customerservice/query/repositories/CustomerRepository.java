package ma.enset.exam.customerservice.query.repositories;

import ma.enset.exam.customerservice.query.entities.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CustomerRepository extends JpaRepository<Customer, String> {
    List<Customer> findByNameContainingIgnoreCase(String keyword);
}
