package com.example.demo.services.implementations;

import com.example.demo.dtos.CreateOrderRequest;
import com.example.demo.dtos.OrderDTO;
import com.example.demo.entities.Order;
import com.example.demo.entities.User;

import java.math.BigDecimal;
import java.util.List;

public interface OrderService {

    OrderDTO createOrder(String username, CreateOrderRequest request);
    OrderDTO getOrderById(Long orderId, String username);
    List<OrderDTO> getUserOrders(String username);
    OrderDTO updateOrderStatus(Long orderId, String status, User user);
    void processPaymentSuccess(String paymentIntentId);
    void processPaymentFailure(String paymentIntentId);
    Order getOrderEntityById(Long orderId, User user);
    Order findByPaymentSessionId(String sessionId);
    Order saveOrder(Order order);
    Order findByPaymentIntentId(String paymentIntentId);
    List<OrderDTO> getOrdersByStatus(String status, User user);
    OrderDTO cancelOrder(Long orderId, User user);
    BigDecimal calculateOrderTotal(Long orderId);
}
