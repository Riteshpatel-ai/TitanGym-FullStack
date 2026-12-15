package com.titangym.ecommerce.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;

/**
 * One line of a Stripe Checkout Session as it was charged, stored as JSON in {@code pending_checkout.items_json}.
 */
public record PendingLine(Long cartLineId, Long productId, String name, long unitPricePaise, int quantity,
                          String imageUrl) {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final TypeReference<List<PendingLine>> LIST = new TypeReference<>() {
    };

    public static String toJson(List<PendingLine> lines) {
        try {
            return JSON.writeValueAsString(lines);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not write checkout lines", e);
        }
    }

    public static List<PendingLine> fromJson(String json) {
        try {
            return JSON.readValue(json, LIST);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not read checkout lines", e);
        }
    }
}
