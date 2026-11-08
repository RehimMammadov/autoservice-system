package com.autoservice.reception.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClientRequest(

        @NotBlank
        @Size(max = 100)
        String fullName,

        @NotBlank
        @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "must contain 7-15 digits, optionally starting with +")
        String phone,

        @Email
        @Size(max = 100)
        String email
) {
}
