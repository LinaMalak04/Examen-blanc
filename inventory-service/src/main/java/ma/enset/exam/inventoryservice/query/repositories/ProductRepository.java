package ma.enset.exam.inventoryservice.query.repositories;

import ma.enset.exam.inventoryservice.query.entities.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, String> {
    List<Product> findByNameContainingIgnoreCase(String keyword);
}
