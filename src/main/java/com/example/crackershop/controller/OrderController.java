package com.example.crackershop.controller;

import com.example.crackershop.entity.OrderEntity;
import com.example.crackershop.service.OrderService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@CrossOrigin(origins = "*")
public class OrderController {

    @Autowired
    private OrderService service;

    @PostMapping
    public ResponseEntity<OrderEntity> placeOrder(@RequestBody OrderEntity orderReq) {
        OrderEntity saved = service.placeOrder(orderReq);
        return ResponseEntity.ok(saved); // includes items + totalPrice
    }

    @GetMapping
    public List<OrderEntity> getOrders() {
        return service.getAllOrders();
    }

    // PDF Invoice
    @GetMapping("/{id}/invoice")
    public void downloadInvoice(@PathVariable Long id, HttpServletResponse response) throws Exception {
        service.generateInvoice(id, response);
    }

    // Excel Export
    @GetMapping("/excel")
    public void exportOrdersExcel(HttpServletResponse response) throws Exception {
        service.exportOrdersExcel(response);
    }

    @PutMapping("/{id}/confirm")
    public ResponseEntity<?> confirmOrder(@PathVariable Long id) {
        service.confirmOrder(id);
        return ResponseEntity.ok("Order confirmed");
    }

}
