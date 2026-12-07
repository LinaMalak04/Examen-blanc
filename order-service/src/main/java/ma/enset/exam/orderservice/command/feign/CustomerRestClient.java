package ma.enset.exam.orderservice.command.feign;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "CUSTOMER-SERVICE")
public interface CustomerRestClient {
    record Customer(String id, String name, String address, String email, String phone) {}

    @GetMapping("/api/customers/{id}")
    Customer findCustomerById(@PathVariable String id);
}
