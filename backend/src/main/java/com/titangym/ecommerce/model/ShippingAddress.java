package com.titangym.ecommerce.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Where an order goes. Personal data: never log it; {@link #toString()} is redacted.
 */
@Embeddable
public class ShippingAddress {

    @Column(name = "shipping_name", length = 100)
    private String name;

    @Column(name = "shipping_phone", length = 20)
    private String phone;

    @Column(name = "shipping_address", length = 200)
    private String address;

    @Column(name = "shipping_city", length = 60)
    private String city;

    @Column(name = "shipping_state", length = 60)
    private String state;

    @Column(name = "shipping_postal", length = 10)
    private String postal;

    protected ShippingAddress() {
    }

    public ShippingAddress(String name, String phone, String address, String city, String state, String postal) {
        this.name = name;
        this.phone = phone;
        this.address = address;
        this.city = city;
        this.state = state;
        this.postal = postal;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddress() {
        return address;
    }

    public String getCity() {
        return city;
    }

    public String getState() {
        return state;
    }

    public String getPostal() {
        return postal;
    }

    /** A separate instance for another entity (embeddables must not be shared between entities). */
    public ShippingAddress copy() {
        return new ShippingAddress(name, phone, address, city, state, postal);
    }

    @Override
    public String toString() {
        return "ShippingAddress[redacted]";
    }
}
