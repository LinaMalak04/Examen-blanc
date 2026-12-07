package ma.enset.exam.inventoryservice.query.handlers;

import ma.enset.exam.coreapi.inventory.*;
import ma.enset.exam.inventoryservice.query.dto.CategoryList;
import ma.enset.exam.inventoryservice.query.dto.ProductList;
import ma.enset.exam.inventoryservice.query.entities.Category;
import ma.enset.exam.inventoryservice.query.entities.Product;
import ma.enset.exam.inventoryservice.query.repositories.CategoryRepository;
import ma.enset.exam.inventoryservice.query.repositories.ProductRepository;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Consumer;

@Component
public class InventoryProjection {
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public InventoryProjection(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @EventHandler
    public void on(CategoryCreatedEvent e) {
        categoryRepository.save(new Category(e.id(), e.name(), e.description()));
    }

    @EventHandler
    public void on(ProductCreatedEvent e) {
        Category category = e.categoryId() == null ? null : categoryRepository.findById(e.categoryId()).orElse(null);
        productRepository.save(new Product(e.id(), e.name(), e.price(), e.quantity(), e.state(), category));
    }

    @EventHandler
    public void on(ProductStateChangedEvent e) {
        updateProduct(e.id(), p -> p.setState(e.state()));
    }

    @EventHandler
    public void on(ProductStockAddedEvent e) {
        updateProduct(e.id(), p -> p.setQuantity(e.newQuantity()));
    }

    @EventHandler
    public void on(ProductStockReservedEvent e) {
        updateProduct(e.productId(), p -> p.setQuantity(e.newQuantity()));
    }

    @EventHandler
    public void on(ProductStockReleasedEvent e) {
        updateProduct(e.productId(), p -> p.setQuantity(e.newQuantity()));
    }

    private void updateProduct(String id, Consumer<Product> change) {
        productRepository.findById(id).ifPresent(p -> {
            change.accept(p);
            productRepository.save(p);
        });
    }

    @QueryHandler
    public CategoryList handle(GetAllCategoriesQuery q) {
        return new CategoryList(blank(q.keyword()) ? categoryRepository.findAll() : categoryRepository.findByNameContainingIgnoreCase(q.keyword()));
    }

    @QueryHandler
    public ProductList handle(GetAllProductsQuery q) {
        return new ProductList(blank(q.keyword()) ? productRepository.findAll() : productRepository.findByNameContainingIgnoreCase(q.keyword()));
    }

    @QueryHandler
    public Product handle(GetProductByIdQuery q) {
        return productRepository.findById(q.id())
                .orElseThrow(() -> new IllegalArgumentException("Produit introuvable : " + q.id()));
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
