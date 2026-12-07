package ma.enset.exam.orderservice.query.entities;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import ma.enset.exam.coreapi.order.OrderStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
@Data
@NoArgsConstructor
public class Order {
    @Id
    private String id;
    private String customerId;
    private Instant orderDate;
    private LocalDate deliveryDate;
    private String deliveryAddress;
    @Enumerated(EnumType.STRING)
    private OrderStatus status;
    private String statusReason;
    private double total;
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private List<OrderLine> lines = new ArrayList<>();
}
