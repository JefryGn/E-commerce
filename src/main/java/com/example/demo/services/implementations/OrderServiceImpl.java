package com.example.demo.services.implementations;

import com.example.demo.dtos.CreateOrderRequest;
import com.example.demo.dtos.OrderDTO;
import com.example.demo.dtos.OrderItemRequest;
import com.example.demo.entities.Order;
import com.example.demo.entities.OrderItem;
import com.example.demo.entities.Product;
import com.example.demo.entities.User;
import com.example.demo.repositories.OrderRepository;
import com.example.demo.repositories.ProductRepository;
import com.example.demo.repositories.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public OrderDTO createOrder(String username, CreateOrderRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + username));

        Order order = new Order();
        order.setUser(user); // Usar el usuario managed
        order.setShippingAddress(request.getShippingAddress());
        order.setStatus(Order.Status.PENDING);

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (OrderItemRequest itemRequest : request.getItems()) {
            Product product = productRepository.findById(itemRequest.getProductId())
                    .orElseThrow(() -> new EntityNotFoundException("Product not found with id: " + itemRequest.getProductId()));

            if (product.getStockQuantity() < itemRequest.getQuantity()) {
                throw new IllegalArgumentException("Insufficient stock for product: " + product.getName());
            }

            OrderItem orderItem = new OrderItem();
            orderItem.setProduct(product);
            orderItem.setQuantity(itemRequest.getQuantity());
            orderItem.setPriceAtPurchase(product.getPrice());

            order.addOrderItem(orderItem);
            totalAmount = totalAmount.add(orderItem.getSubtotal());

            // Reduce stock
            product.setStockQuantity(product.getStockQuantity() - itemRequest.getQuantity());
            productRepository.save(product);
        }

        order.setTotalAmount(totalAmount);
        Order savedOrder = orderRepository.save(order);

        return OrderDTO.fromEntity(savedOrder);
    }

    @Override
    public OrderDTO getOrderById(Long orderId, String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + username));

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with id: " + orderId));

        // Verificar permisos...
        if (!order.getUser().getId().equals(user.getId()) && !user.getRoles().stream()
                .anyMatch(role -> role.getName().name().equals("ROLE_ADMIN"))) {
            throw new SecurityException("Access denied");
        }

        return OrderDTO.fromEntity(order);
    }

    @Override
    public List<OrderDTO> getUserOrders(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + username));

        List<Order> orders = orderRepository.findByUser(user);
        return orders.stream()
                .map(OrderDTO::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public OrderDTO updateOrderStatus(Long orderId, String status, User user) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with id: " + orderId));

        // Check if user is admin
        if (!user.getRoles().stream().anyMatch(role -> role.getName().name().equals("ROLE_ADMIN"))) {
            throw new SecurityException("Only administrators can update order status");
        }

        // Validar que el status sea uno de los permitidos
        if (!isValidStatus(status)) {
            throw new IllegalArgumentException("Invalid order status: " + status);
        }

        order.setStatus(status);
        Order updatedOrder = orderRepository.save(order);

        return OrderDTO.fromEntity(updatedOrder);
    }

    @Override
    @Transactional
    public void processPaymentSuccess(String paymentIntentId) {
        Order order = orderRepository.findByPaymentIntentId(paymentIntentId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with payment intent ID: " + paymentIntentId));

        order.setStatus(Order.Status.PROCESSING);
        orderRepository.save(order);
    }

    @Override
    @Transactional
    public void processPaymentFailure(String paymentIntentId) {
        Order order = orderRepository.findByPaymentIntentId(paymentIntentId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with payment intent ID: " + paymentIntentId));

        // Restore product stock
        for (OrderItem item : order.getOrderItems()) {
            Product product = item.getProduct();
            product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
            productRepository.save(product);
        }

        order.setStatus(Order.Status.PAYMENT_FAILED);
        orderRepository.save(order);
    }

    @Override
    public Order getOrderEntityById(Long orderId, User user) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with id: " + orderId));

        // Check if the order belongs to the user or if user is admin
        if (!order.getUser().getId().equals(user.getId()) && !user.getRoles().stream()
                .anyMatch(role -> role.getName().name().equals("ROLE_ADMIN"))) {
            throw new SecurityException("Access denied");
        }

        return order;
    }

    @Override
    public Order findByPaymentSessionId(String sessionId) {
        return orderRepository.findByPaymentSessionId(sessionId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with session ID: " + sessionId));
    }

    @Override
    public Order saveOrder(Order order) {
        return orderRepository.save(order);
    }

    @Override
    public Order findByPaymentIntentId(String paymentIntentId) {
        return orderRepository.findByPaymentIntentId(paymentIntentId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with payment intent ID: " + paymentIntentId));
    }

    // Método auxiliar para validar el status
    private boolean isValidStatus(String status) {
        return status.equals(Order.Status.PENDING) ||
                status.equals(Order.Status.PROCESSING) ||
                status.equals(Order.Status.SHIPPED) ||
                status.equals(Order.Status.DELIVERED) ||
                status.equals(Order.Status.CANCELLED) ||
                status.equals(Order.Status.PAYMENT_FAILED);
    }

    // Métodos adicionales para funcionalidades extra
    public List<OrderDTO> getOrdersByStatus(String status, User user) {
        // Check if user is admin
        if (!user.getRoles().stream().anyMatch(role -> role.getName().name().equals("ROLE_ADMIN"))) {
            throw new SecurityException("Only administrators can filter orders by status");
        }

        if (!isValidStatus(status)) {
            throw new IllegalArgumentException("Invalid order status: " + status);
        }

        List<Order> orders = orderRepository.findByStatus(status);
        return orders.stream()
                .map(OrderDTO::fromEntity)
                .collect(Collectors.toList());
    }

    @Transactional
    public OrderDTO cancelOrder(Long orderId, User user) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with id: " + orderId));

        // Check if the order belongs to the user or if user is admin
        if (!order.getUser().getId().equals(user.getId()) && !user.getRoles().stream()
                .anyMatch(role -> role.getName().name().equals("ROLE_ADMIN"))) {
            throw new SecurityException("Access denied");
        }

        // Solo se pueden cancelar órdenes en estado PENDING o PROCESSING
        if (!order.getStatus().equals(Order.Status.PENDING) &&
                !order.getStatus().equals(Order.Status.PROCESSING)) {
            throw new IllegalStateException("Order cannot be cancelled in its current status: " + order.getStatus());
        }

        // Restore product stock
        for (OrderItem item : order.getOrderItems()) {
            Product product = item.getProduct();
            product.setStockQuantity(product.getStockQuantity() + item.getQuantity());
            productRepository.save(product);
        }

        order.setStatus(Order.Status.CANCELLED);
        Order cancelledOrder = orderRepository.save(order);

        return OrderDTO.fromEntity(cancelledOrder);
    }

    public BigDecimal calculateOrderTotal(Long orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new EntityNotFoundException("Order not found with id: " + orderId));

        return order.getTotalAmount();
    }
}
