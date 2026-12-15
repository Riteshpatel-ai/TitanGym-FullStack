package com.titangym.ecommerce.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Answers a signed-in user who lacks the role for an endpoint with 403 and a JSON error.
 */
public class JsonAccessDeniedHandler implements AccessDeniedHandler {

    public static final String ADMINS_ONLY_PRODUCTS = "Only admins can change products.";
    public static final String FORBIDDEN = "You are not allowed to do that.";

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        String message = request.getRequestURI().startsWith("/api/v1/products") ? ADMINS_ONLY_PRODUCTS : FORBIDDEN;
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
