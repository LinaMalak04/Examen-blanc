package ma.enset.exam.inventoryservice.query.dto;

import ma.enset.exam.inventoryservice.query.entities.Product;

import java.util.List;

/**
 * Reponse d'une requete de liste. Une List<Product> renvoyee directement perd le type de ses elements
 * en passant par Axon Server (serialiseur Jackson) ; enveloppee dans ce record, le type est conserve.
 */
public record ProductList(List<Product> items) {}
