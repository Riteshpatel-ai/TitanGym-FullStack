package com.titangym.ecommerce.dto.AuthDTO;

import java.time.Instant;
import java.util.UUID;

/** One signed-in device as shown to its owner. */
public record SessionResponse(UUID id, String device, Instant createdAt, Instant lastUsedAt, boolean current) {
}
