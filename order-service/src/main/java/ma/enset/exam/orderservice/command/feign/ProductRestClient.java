package ma.enset.exam.orderservice.command.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "INVENTORY-SERVICE")
public interface ProductRestClient {
    record Product(String id, String name, double price, int quantity, String state) {}

    @GetMapping("/api/products/{id}")
    Product findProductById(@PathVariable String id);
}
