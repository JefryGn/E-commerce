package com.example.demo.controllers;


import com.example.demo.entities.Cart;
import com.example.demo.entities.CartItem;
import com.example.demo.entities.Product;
import com.example.demo.entities.User;
import com.example.demo.repositories.CartRepository;
import com.example.demo.repositories.ProductRepository;
import com.example.demo.repositories.UserRepository;
import com.example.demo.services.implementations.UserDetailsImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/cart")
public class CartController {


    @Autowired
    private CartRepository cartRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private UserRepository userRepository;

    // GET USER CART
    @GetMapping
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    @Transactional
    public ResponseEntity<Cart> getCart(Authentication authentication) {
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        Optional<Cart> cart = cartRepository.findByUserId(userDetails.getId());
        return cart.map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // ADD ITEM TO CART
    @PostMapping("/items/{productId}")
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    public ResponseEntity<Cart> addItemToCart(
            @PathVariable Long productId,
            @RequestParam(defaultValue = "1") Integer quantity,
            Authentication authentication) {

        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        Optional<Product> product = productRepository.findById(productId);

        if (product.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        // ✅ BUSCAR carrito existente PRIMERO
        Optional<Cart> cartOpt = cartRepository.findByUserId(userDetails.getId());
        Cart cart;

        if (cartOpt.isPresent()) {
            cart = cartOpt.get();  // Usar carrito existente
        } else {
            // Crear nuevo carrito SOLO si no existe
            User user = userRepository.findById(userDetails.getId())
                    .orElseThrow(() -> new RuntimeException("User not found"));
            cart = new Cart(user);
            cart = cartRepository.save(cart);  // Guardar primero el carrito
        }

        // Lógica para agregar/actualizar item
        CartItem existingItem = cart.findItemByProduct(product.get());
        if (existingItem != null) {
            existingItem.setQuantity(existingItem.getQuantity() + quantity);
        } else {
            CartItem newItem = new CartItem(cart, product.get(), quantity);
            cart.addItem(newItem);
        }

        // ✅ Guardar los cambios
        Cart updatedCart = cartRepository.save(cart);
        return ResponseEntity.ok(updatedCart);
    }

    // UPDATE ITEM QUANTITY
    @PutMapping("/items/{productId}")
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    public ResponseEntity<Cart> updateItemQuantity(
            @PathVariable Long productId,
            @RequestParam Integer quantity,
            Authentication authentication) {

        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        Optional<Cart> cartOpt = cartRepository.findByUserId(userDetails.getId());
        Optional<Product> product = productRepository.findById(productId);

        if (cartOpt.isEmpty() || product.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Cart cart = cartOpt.get();
        CartItem item = cart.findItemByProduct(product.get());

        if (item != null) {
            if (quantity <= 0) {
                cart.removeItem(item);
            } else {
                item.setQuantity(quantity);
            }
            Cart updatedCart = cartRepository.save(cart);
            return ResponseEntity.ok(updatedCart);
        }

        return ResponseEntity.notFound().build();
    }

    // REMOVE ITEM FROM CART
    @DeleteMapping("/items/{productId}")
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    public ResponseEntity<Cart> removeItemFromCart(
            @PathVariable Long productId,
            Authentication authentication) {

        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        Optional<Cart> cartOpt = cartRepository.findByUserId(userDetails.getId());
        Optional<Product> product = productRepository.findById(productId);

        if (cartOpt.isEmpty() || product.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        Cart cart = cartOpt.get();
        CartItem item = cart.findItemByProduct(product.get());

        if (item != null) {
            cart.removeItem(item);
            Cart updatedCart = cartRepository.save(cart);
            return ResponseEntity.ok(updatedCart);
        }

        return ResponseEntity.notFound().build();
    }

    // CLEAR CART
    @DeleteMapping
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    public ResponseEntity<?> clearCart(Authentication authentication) {
        UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
        Optional<Cart> cartOpt = cartRepository.findByUserId(userDetails.getId());

        if (cartOpt.isPresent()) {
            Cart cart = cartOpt.get();
            cart.getItems().clear();
            cartRepository.save(cart);
            return ResponseEntity.ok().build();
        }

        return ResponseEntity.notFound().build();
    }
}
