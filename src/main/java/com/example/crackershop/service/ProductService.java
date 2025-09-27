package com.example.crackershop.service;

import com.example.crackershop.entity.Product;
import com.example.crackershop.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Optional;


import java.io.File;

@Service
public class ProductService {

    @Autowired
    private ProductRepository repo;

    @Value("${app.upload.root}")
    private String uploadRoot;

    // Service
    public List<Product> getByCategory(String category) {
        return isBlank(category) ? repo.findAll() : repo.findByCategoryIgnoreCase(category);
    }

    public List<Product> getByManufacturer(String manufacturer) {
        return isBlank(manufacturer) ? repo.findAll() : repo.findByManufacturerIgnoreCase(manufacturer);
    }

    private boolean isBlank(String str) {
        return (str == null || str.trim().isEmpty());
    }


    public List<String> getAllManufacturers() {
        return repo.findDistinctManufacturers();
    }

    private String slugify(String input) {
        return input.toLowerCase()
                .replaceAll("[^a-z0-9]+", "-")   // replace spaces & special chars with "-"
                .replaceAll("(^-|-$)", "");     // remove leading/trailing "-"
    }


    // Calculate discounted price for cart/checkout
    public double getDiscountedPrice(Product p, int quantity) {
        double basePrice = (quantity >= p.getWholesaleMinQty())
                ? p.getWholesalePrice()
                : p.getRetailPrice();
        double discount = basePrice * p.getDiscountPercent() / 100.0;
        return basePrice - discount;
    }

    public Product save(Product p){
        return repo.save(p);
    }

    public Product saveProductWithImage(String name,
                                        String description,
                                        double retailPrice,
                                        double wholesalePrice,
                                        int wholesaleMinQty,
                                        int discountPercent,
                                        String category,
                                        int stock,
                                        MultipartFile imageFile) throws IOException {

        String uploadDir = System.getProperty("user.dir") + "/uploads/images/";
        Files.createDirectories(Paths.get(uploadDir));

        // Original filename
        String originalName = imageFile.getOriginalFilename();
        String fileName = originalName;

        Path filePath = Paths.get(uploadDir, fileName);

        // If file already exists → append unique suffix
        int count = 1;
        while (Files.exists(filePath)) {
            String baseName = originalName.substring(0, originalName.lastIndexOf("."));
            String extension = originalName.substring(originalName.lastIndexOf("."));
            fileName = baseName + "_" + count + extension;
            filePath = Paths.get(uploadDir, fileName);
            count++;
        }

        // Save file
        Files.copy(imageFile.getInputStream(), filePath);

        Product product = new Product();
        product.setName(name);
        product.setDescription(description);
        product.setRetailPrice(retailPrice);
        product.setWholesalePrice(wholesalePrice);
        product.setWholesaleMinQty(wholesaleMinQty);
        product.setDiscountPercent(discountPercent);
        product.setCategory(category);
        product.setStock(stock);
        product.setImageUrl("/uploads/images/" + fileName);

        return repo.save(product);
    }



    public boolean deleteProduct(Long id) {
        if (repo.existsById(id)) {
            repo.deleteById(id);
            return true;
        }
        return false;
    }

    public boolean markOutOfStock(Long id) {
        Optional<Product> productOpt = repo.findById(id);
        if (productOpt.isPresent()) {
            Product product = productOpt.get();
            product.setStock(0); // ✅ mark stock as 0
            repo.save(product);
            return true;
        }
        return false;
    }
    public void updateProduct(Long id,
                              String name,
                              String description,
                              double retailPrice,
                              double wholesalePrice,
                              int wholesaleMinQty,
                              int discountPercent,
                              String category,
                              int stock,
                              String manufacturer,
                              MultipartFile image) throws IOException {

        Product product = repo.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        // update fields
        product.setName(name);
        product.setDescription(description);
        product.setRetailPrice(retailPrice);
        product.setWholesalePrice(wholesalePrice);
        product.setWholesaleMinQty(wholesaleMinQty);
        product.setDiscountPercent(discountPercent);
        product.setCategory(category);
        product.setStock(stock);
        product.setManufacturer(manufacturer);

        if (image != null && !image.isEmpty()) {
            Path uploadDir = Paths.get(System.getProperty("user.dir"), "uploads", "images");
            Files.createDirectories(uploadDir);

            // ✅ Delete old image if it exists and was in /uploads/images/
            if (product.getImageUrl() != null && product.getImageUrl().startsWith("/uploads/images/")) {
                String oldFileName = product.getImageUrl().replace("/uploads/images/", "");
                Path oldFilePath = uploadDir.resolve(oldFileName);
                Files.deleteIfExists(oldFilePath);
            }

            // Original filename
            String originalName = image.getOriginalFilename();
            String fileName = originalName;

            Path filePath = uploadDir.resolve(fileName);

            // If file already exists → append unique suffix
            int count = 1;
            while (Files.exists(filePath)) {
                String baseName = originalName.substring(0, originalName.lastIndexOf("."));
                String extension = originalName.substring(originalName.lastIndexOf("."));
                fileName = baseName + "_" + count + extension;
                filePath = uploadDir.resolve(fileName);
                count++;
            }

            // Save new file
            image.transferTo(filePath.toFile());

            product.setImageUrl("/uploads/images/" + fileName);
        }

        repo.save(product);
    }

    public List<Product> searchProducts(String name) {
        return repo.findByNameContainingIgnoreCase(name);
    }

}
