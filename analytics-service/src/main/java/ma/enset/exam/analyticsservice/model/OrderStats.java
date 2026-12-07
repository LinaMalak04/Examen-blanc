package ma.enset.exam.analyticsservice.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Agregat d'une fenetre : nombre de commandes et montant total. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderStats {
    private long count;
    private double total;

    public OrderStats add(OrderMessage order) {
        this.count++;
        this.total = Math.round((this.total + order.total()) * 100) / 100.0;
        return this;
    }
}
