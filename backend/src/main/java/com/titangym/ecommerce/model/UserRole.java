package com.titangym.ecommerce.model;

/**
 * What a user may do. Product writes need {@link #ADMIN}; everyone else is a {@link #USER}.
 */
public enum UserRole {
    USER,
    ADMIN
}
