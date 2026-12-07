package ma.enset.exam.customerservice.query.dto;

import ma.enset.exam.customerservice.query.entities.Customer;

import java.util.List;

/**
 * Reponse d'une requete de liste. Une List<Customer> renvoyee directement perd le type de ses elements
 * en passant par Axon Server (serialiseur Jackson) ; enveloppee dans ce record, le type est conserve.
 */
public record CustomerList(List<Customer> items) {}
