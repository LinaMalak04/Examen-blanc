package ma.enset.exam.inventoryservice.query.controllers;

import ma.enset.exam.coreapi.inventory.GetAllCategoriesQuery;
import ma.enset.exam.coreapi.inventory.GetAllProductsQuery;
import ma.enset.exam.coreapi.inventory.GetProductByIdQuery;
import ma.enset.exam.inventoryservice.query.dto.CategoryList;
import ma.enset.exam.inventoryservice.query.dto.ProductList;
import ma.enset.exam.inventoryservice.query.entities.Category;
import ma.enset.exam.inventoryservice.query.entities.Product;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api")
public class InventoryQueryController {
    private final QueryGateway queryGateway;

    public InventoryQueryController(QueryGateway queryGateway) {
        this.queryGateway = queryGateway;
    }

    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('USER')")
    public CompletableFuture<List<Category>> categories(@RequestParam(defaultValue = "") String keyword) {
        return queryGateway.query(new GetAllCategoriesQuery(keyword), ResponseTypes.instanceOf(CategoryList.class))
                .thenApply(CategoryList::items);
    }

    @GetMapping("/products")
    @PreAuthorize("hasAuthority('USER')")
    public CompletableFuture<List<Product>> products(@RequestParam(defaultValue = "") String keyword) {
        return queryGateway.query(new GetAllProductsQuery(keyword), ResponseTypes.instanceOf(ProductList.class))
                .thenApply(ProductList::items);
    }

    @GetMapping("/products/{id}")
    @PreAuthorize("hasAuthority('USER')")
    public CompletableFuture<Product> product(@PathVariable String id) {
        return queryGateway.query(new GetProductByIdQuery(id), ResponseTypes.instanceOf(Product.class));
    }
}
