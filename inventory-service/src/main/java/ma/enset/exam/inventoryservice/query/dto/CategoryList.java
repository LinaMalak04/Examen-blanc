package ma.enset.exam.inventoryservice.query.dto;

import ma.enset.exam.inventoryservice.query.entities.Category;

import java.util.List;

/**
 * Reponse d'une requete de liste. Une List<Category> renvoyee directement perd le type de ses elements
 * en passant par Axon Server (serialiseur Jackson) ; enveloppee dans ce record, le type est conserve.
 */
public record CategoryList(List<Category> items) {}
