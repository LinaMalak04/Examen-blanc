package ma.enset.exam.orderservice.query.handlers;

import ma.enset.exam.coreapi.order.*;
import ma.enset.exam.orderservice.query.dto.OrderList;
import ma.enset.exam.orderservice.query.entities.Order;
import ma.enset.exam.orderservice.query.entities.OrderLine;
import ma.enset.exam.orderservice.query.repositories.OrderRepository;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class OrderProjection {
    private final OrderRepository orderRepository;

    public OrderProjection(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @EventHandler
    public void on(OrderCreatedEvent e) {
        Order order = new Order();
        order.setId(e.orderId());
        order.setCustomerId(e.customerId());
        order.setOrderDate(e.orderDate());
        order.setDeliveryDate(e.deliveryDate());
        order.setDeliveryAddress(e.deliveryAddress());
        order.setStatus(e.status());
        order.setTotal(e.total());
        for (OrderLineDTO l : e.lines()) {
            OrderLine line = new OrderLine();
            line.setId(l.id());
            line.setProductId(l.productId());
            line.setQuantity(l.quantity());
            line.setUnitPrice(l.unitPrice());
            line.setDiscount(l.discount());
            line.setAmount(Math.round(l.amount() * 100) / 100.0);
            line.setOrder(order);
            order.getLines().add(line);
        }
        orderRepository.save(order);
    }

    @EventHandler
    public void on(OrderStatusChangedEvent e) {
        orderRepository.findById(e.orderId()).ifPresent(order -> {
            order.setStatus(e.status());
            order.setStatusReason(e.reason());
            orderRepository.save(order);
        });
    }

    @QueryHandler
    public OrderList handle(GetAllOrdersQuery q) {
        return new OrderList(q.customerId() == null || q.customerId().isBlank()
                ? orderRepository.findAllByOrderByOrderDateDesc()
                : orderRepository.findByCustomerIdOrderByOrderDateDesc(q.customerId()));
    }

    @QueryHandler
    public Order handle(GetOrderByIdQuery q) {
        return orderRepository.findById(q.orderId())
                .orElseThrow(() -> new IllegalArgumentException("Commande introuvable : " + q.orderId()));
    }
}
