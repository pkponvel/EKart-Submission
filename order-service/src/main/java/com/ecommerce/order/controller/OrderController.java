package com.ecommerce.order.controller;

import com.ecommerce.order.dto.request.CheckoutRequest;
import com.ecommerce.order.dto.response.OrderResponse;
import com.ecommerce.order.dto.response.OrderSummaryResponse;
import com.ecommerce.order.dto.response.TrackingResponse;
import com.ecommerce.order.service.CheckoutService;
import com.ecommerce.order.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final CheckoutService checkoutService;
    private final OrderService orderService;

    public OrderController(CheckoutService checkoutService, OrderService orderService) {
        this.checkoutService = checkoutService;
        this.orderService = orderService;
    }

    @PostMapping("/checkout")
    public ResponseEntity<OrderResponse> checkout(@RequestHeader("X-User-Id") String userId,
                                                   @Valid @RequestBody CheckoutRequest request) {
        OrderResponse response = checkoutService.checkout(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public ResponseEntity<Page<OrderSummaryResponse>> getOrderHistory(@RequestHeader("X-User-Id") String userId,
                                                                        Pageable pageable) {
        return ResponseEntity.ok(orderService.getOrderHistory(userId, pageable));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(@RequestHeader("X-User-Id") String userId,
                                                   @PathVariable String orderId) {
        return ResponseEntity.ok(orderService.getOrder(userId, orderId));
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(@RequestHeader("X-User-Id") String userId,
                                                      @PathVariable String orderId) {
        return ResponseEntity.ok(orderService.cancelOrder(userId, orderId));
    }

    @GetMapping("/{orderId}/tracking")
    public ResponseEntity<TrackingResponse> getTracking(@RequestHeader("X-User-Id") String userId,
                                                         @PathVariable String orderId) {
        return ResponseEntity.ok(orderService.getTracking(userId, orderId));
    }
}
