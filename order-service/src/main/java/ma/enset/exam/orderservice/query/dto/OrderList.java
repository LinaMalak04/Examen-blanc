package ma.enset.exam.orderservice.query.dto;

import ma.enset.exam.orderservice.query.entities.Order;

import java.util.List;

/**
 * Reponse d'une requete de liste. Une List<Order> renvoyee directement perd le type de ses elements
 * en passant par Axon Server (serialiseur Jackson) ; enveloppee dans ce record, le type est conserve.
 */
public record OrderList(List<Order> items) {}
