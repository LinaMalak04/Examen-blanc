package ma.enset.exam.coreapi.order;

public record OrderLineDTO(String id, String productId, int quantity, double unitPrice, double discount) {
    /** Montant de la ligne apres remise (remise en pourcentage). */
    public double amount() {
        return quantity * unitPrice * (1 - discount / 100.0);
    }
}
