package com.example.crackershop.repository;

import com.example.crackershop.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByCategoryIgnoreCase(String category);
    List<Product> findByNameContainingIgnoreCase(String name);

    @Query("SELECT DISTINCT p.manufacturer FROM Product p WHERE p.manufacturer IS NOT NULL")
    List<String> findDistinctManufacturers();

    List<Product> findByManufacturer(String manufacturer);

    List<Product> findByManufacturerIgnoreCase(String manufacturer);
    List<Product> findByCategoryIgnoreCaseAndManufacturerIgnoreCase(String category, String manufacturer);
}
