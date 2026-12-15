package com.titangym.ecommerce.dto.OrderDTO;

/** Shipping address of an order. Personal data: shown only to the order's owner, never logged. */
public record ShippingDTO(String name, String phone, String address, String city, String state, String postal) {

    @Override
    public String toString() {
        return "ShippingDTO[redacted]";
    }
}
