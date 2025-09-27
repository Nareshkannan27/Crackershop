package com.example.crackershop.controller;

import com.example.crackershop.entity.Product;
import com.example.crackershop.service.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/products")
@CrossOrigin(origins = "*")
public class ProductController {

    @Autowired
    private ProductService service;

    @GetMapping
    public List<Product> getByCategory(@RequestParam(required = false) String category) {
        return service.getByCategory(category);
    }

    @GetMapping("/byManufacturer")
    public List<Product> getByManufacturer(@RequestParam String manufacturer) {
        return service.getByManufacturer(manufacturer);
    }

    @PostMapping
    public Product addProduct(@RequestBody Product product) {
        return service.save(product);
    }

    @PostMapping("/upload")
    public ResponseEntity<Product> uploadProduct(
            @RequestParam String name,
            @RequestParam(required = false) String description,
            @RequestParam double retailPrice,
            @RequestParam double wholesalePrice,
            @RequestParam int wholesaleMinQty,
            @RequestParam int discountPercent,
            @RequestParam String category,
            @RequestParam int stock,
            @RequestParam("image") MultipartFile imageFile
    ) throws IOException {

        Product saved = service.saveProductWithImage(
                name, description, retailPrice, wholesalePrice,
                wholesaleMinQty, discountPercent, category, stock, imageFile
        );
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteProduct(@PathVariable Long id) {
        boolean deleted = service.deleteProduct(id);
        if (deleted) {
            return ResponseEntity.ok("Product deleted successfully");
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Product not found");
        }
    }

    @PutMapping("/{id}/outofstock")
    public ResponseEntity<String> markOutOfStock(@PathVariable Long id) {
        boolean updated = service.markOutOfStock(id);
        if (updated) {
            return ResponseEntity.ok("Product marked as Out of Stock");
        } else {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Product not found");
        }
    }

    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> updateProduct(
            @PathVariable Long id,
            @RequestParam String name,
            @RequestParam(required = false) String description,
            @RequestParam double retailPrice,
            @RequestParam double wholesalePrice,
            @RequestParam int wholesaleMinQty,
            @RequestParam int discountPercent,
            @RequestParam String category,
            @RequestParam int stock,
            @RequestParam String manufacturer,
            @RequestPart(required = false) MultipartFile image) {  // <-- better to use @RequestPart here

        try {
            service.updateProduct(id, name, description, retailPrice, wholesalePrice,
                    wholesaleMinQty, discountPercent, category, stock, manufacturer, image);
            return ResponseEntity.ok("Product updated successfully");
        } catch (Exception e) {
            e.printStackTrace(); // log actual error
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Failed to update product: " + e.getMessage());
        }
    }

    @GetMapping("/search")
    public ResponseEntity<List<Product>> searchProducts(@RequestParam String name) {
        return ResponseEntity.ok(service.searchProducts(name));
    }

    @GetMapping("/manufacturers")
    public List<String> getManufacturers() {
        return service.getAllManufacturers();
    }

}
