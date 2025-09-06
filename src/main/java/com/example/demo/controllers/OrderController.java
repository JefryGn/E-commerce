package com.example.demo.controllers;

import com.example.demo.dtos.CreateOrderRequest;
import com.example.demo.dtos.OrderDTO;
import com.example.demo.entities.User;
import com.example.demo.services.implementations.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderDTO> createOrder(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody CreateOrderRequest request) {


        try {
            OrderDTO order = orderService.createOrder(userDetails.getUsername(), request);
            return ResponseEntity.ok(order);
        } catch (Exception e) {
            System.out.println("Error creating order: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.badRequest().body(null);
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderDTO> getOrder(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long id) {

        String username = userDetails.getUsername();
        OrderDTO order = orderService.getOrderById(id, username);
        return ResponseEntity.ok(order);
    }

    @GetMapping
    public ResponseEntity<List<OrderDTO>> getUserOrders(
            @AuthenticationPrincipal UserDetails userDetails) {

        String username = userDetails.getUsername();
        List<OrderDTO> orders = orderService.getUserOrders(username);
        return ResponseEntity.ok(orders);
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<OrderDTO>> getOrdersByStatus(
            @AuthenticationPrincipal User user,
            @PathVariable String status) {
        List<OrderDTO> orders = orderService.getOrdersByStatus(status, user);
        return ResponseEntity.ok(orders);
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<OrderDTO> updateOrderStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Long id,
            @RequestParam String status) {
        OrderDTO order = orderService.updateOrderStatus(id, status, user);
        return ResponseEntity.ok(order);
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<OrderDTO> cancelOrder(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        OrderDTO order = orderService.cancelOrder(id, user);
        return ResponseEntity.ok(order);
    }

    @GetMapping("/{id}/total")
    public ResponseEntity<BigDecimal> getOrderTotal(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {
        BigDecimal total = orderService.calculateOrderTotal(id);
        return ResponseEntity.ok(total);
    }
}
