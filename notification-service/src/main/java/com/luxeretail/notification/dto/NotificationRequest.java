package com.luxeretail.notification.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.luxeretail.notification.enums.NotificationStatus;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@JsonIgnoreProperties(ignoreUnknown = true)
public record NotificationRequest(

        @NotBlank
        @Email
        @Size(max = 100)
        String recipient,

        @NotBlank
        @Size(max = 150)
        String subject,

        @NotBlank
        @Size(max = 2000)
        String message,

        NotificationStatus status

) {
}
