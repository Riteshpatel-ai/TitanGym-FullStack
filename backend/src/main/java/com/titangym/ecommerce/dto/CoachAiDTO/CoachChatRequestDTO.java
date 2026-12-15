package com.titangym.ecommerce.dto.CoachAiDTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CoachChatRequestDTO {

    @NotBlank(message = "Message is required")
    @Size(max = 1000, message = "Message must be 1000 characters or fewer")
    private String message;

    public CoachChatRequestDTO() {
    }

    public CoachChatRequestDTO(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
