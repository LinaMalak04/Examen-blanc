package ma.enset.exam.orderservice.kafka;

import ma.enset.exam.coreapi.order.OrderCreatedEvent;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Pont Axon -> Kafka : chaque commande creee est publiee dans le topic "orders",
 * consomme par analytics-service (Kafka Streams).
 */
@Component
@ProcessingGroup("kafka-publisher")
public class OrderKafkaPublisher {
    public record OrderMessage(String orderId, String customerId, double total, int items, String orderDate) {}

    private final KafkaTemplate<String, OrderMessage> kafkaTemplate;
    private final String topic;

    public OrderKafkaPublisher(KafkaTemplate<String, OrderMessage> kafkaTemplate,
                               @Value("${kafka.orders.topic:orders}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.topic = topic;
    }

    @EventHandler
    public void on(OrderCreatedEvent e) {
        int items = e.lines().stream().mapToInt(l -> l.quantity()).sum();
        kafkaTemplate.send(topic, e.orderId(), new OrderMessage(e.orderId(), e.customerId(), e.total(), items, e.orderDate().toString()));
    }
}
