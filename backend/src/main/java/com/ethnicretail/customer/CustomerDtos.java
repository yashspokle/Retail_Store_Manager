package com.ethnicretail.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class CustomerDtos {

    private CustomerDtos() {}

    public record CustomerDto(
            UUID id,
            String name,
            String mobileNumber,
            String email,
            String address,
            OffsetDateTime registrationDate,
            int completedVisits,
            BigDecimal totalAmountSpent,
            BigDecimal totalDiscountAvailed,
            OffsetDateTime lastVisitDate,
            String tierLabel,
            boolean active
    ) {}

    public record CreateCustomerRequest(
            @NotBlank @Size(max = 150) String name,
            @NotBlank @Pattern(regexp = "^[0-9+\\-\\s]{7,20}$", message = "Invalid mobile number format") String mobileNumber,
            @Email @Size(max = 150) String email,
            String address
    ) {}

    public record UpdateCustomerRequest(
            @NotBlank @Size(max = 150) String name,
            @NotBlank @Pattern(regexp = "^[0-9+\\-\\s]{7,20}$", message = "Invalid mobile number format") String mobileNumber,
            @Email @Size(max = 150) String email,
            String address,
            boolean active
    ) {}

    public record ServiceTicketDto(
            UUID id,
            UUID customerId,
            UUID saleId,
            String ticketNumber,
            String subject,
            String description,
            CustomerServiceTicket.TicketStatus status,
            CustomerServiceTicket.TicketPriority priority,
            String resolutionNotes,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
        public static ServiceTicketDto from(CustomerServiceTicket t) {
            return new ServiceTicketDto(
                    t.getId(), t.getCustomerId(), t.getSaleId(), t.getTicketNumber(),
                    t.getSubject(), t.getDescription(), t.getStatus(), t.getPriority(),
                    t.getResolutionNotes(), t.getCreatedAt(), t.getUpdatedAt()
            );
        }
    }

    public record CreateTicketRequest(
            UUID saleId,
            @NotBlank @Size(max = 200) String subject,
            @NotBlank String description,
            CustomerServiceTicket.TicketPriority priority
    ) {}

    public record UpdateTicketRequest(
            CustomerServiceTicket.TicketStatus status,
            CustomerServiceTicket.TicketPriority priority,
            String resolutionNotes
    ) {}
}
