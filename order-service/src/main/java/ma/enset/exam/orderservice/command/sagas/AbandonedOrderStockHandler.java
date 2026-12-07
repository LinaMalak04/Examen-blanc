package ma.enset.exam.orderservice.command.sagas;

import ma.enset.exam.coreapi.inventory.ReleaseProductStockCommand;
import ma.enset.exam.coreapi.order.OrderStatus;
import ma.enset.exam.coreapi.order.OrderStatusChangedEvent;
import ma.enset.exam.orderservice.query.repositories.OrderRepository;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;

/**
 * Une commande deja activee (stock reserve) puis abandonnee par l'administrateur
 * rend son stock : une commande ReleaseProductStock est envoyee pour chaque ligne.
 */
@Component
@ProcessingGroup("stock-compensation")
public class AbandonedOrderStockHandler {
    private final CommandGateway commandGateway;
    private final OrderRepository orderRepository;

    public AbandonedOrderStockHandler(CommandGateway commandGateway, OrderRepository orderRepository) {
        this.commandGateway = commandGateway;
        this.orderRepository = orderRepository;
    }

    @EventHandler
    public void on(OrderStatusChangedEvent e) {
        boolean stockWasReserved = e.oldStatus() == OrderStatus.ACTIVATED || e.oldStatus() == OrderStatus.PREPARATION;
        if (e.status() != OrderStatus.ABANDONED || !stockWasReserved) return;
        orderRepository.findById(e.orderId()).ifPresent(order -> order.getLines().forEach(line ->
                commandGateway.send(new ReleaseProductStockCommand(line.getProductId(), order.getId(), line.getQuantity()))));
    }
}
