package com.titangym.ecommerce.controller;

import com.titangym.ecommerce.dto.OrderDTO.OrderDetailDTO;
import com.titangym.ecommerce.dto.OrderDTO.OrderPageDTO;
import com.titangym.ecommerce.model.UserPrincipal;
import com.titangym.ecommerce.service.OrderService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The caller's orders (signed-in users only; see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public OrderPageDTO list(@AuthenticationPrincipal UserPrincipal principal,
                             @RequestParam(defaultValue = "0") int page,
                             @RequestParam(defaultValue = "10") int size) {
        return orderService.list(principal.getUser().getId(), page, size);
    }

    @GetMapping("/{id}")
    public OrderDetailDTO get(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        return orderService.get(principal.getUser().getId(), id);
    }
}
