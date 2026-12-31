package com.ethnicretail.customer;

import com.ethnicretail.common.PageResponse;
import com.ethnicretail.customer.CustomerDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerDto create(@Valid @RequestBody CreateCustomerRequest request) {
        return customerService.createCustomer(request);
    }

    @GetMapping
    public PageResponse<CustomerDto> list(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size
    ) {
        return customerService.listCustomers(search, page, size);
    }

    @GetMapping("/{id}")
    public CustomerDto get(@PathVariable UUID id) {
        return customerService.getCustomer(id);
    }

    @GetMapping("/by-mobile/{mobile}")
    public CustomerDto getByMobile(@PathVariable String mobile) {
        return customerService.getByMobile(mobile);
    }

    @PutMapping("/{id}")
    public CustomerDto update(@PathVariable UUID id, @Valid @RequestBody UpdateCustomerRequest request) {
        return customerService.updateCustomer(id, request);
    }

    @GetMapping("/{id}/tickets")
    public List<ServiceTicketDto> listTickets(@PathVariable UUID id) {
        return customerService.listTickets(id);
    }

    @PostMapping("/{id}/tickets")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceTicketDto createTicket(@PathVariable UUID id, @Valid @RequestBody CreateTicketRequest request) {
        return customerService.createTicket(id, request);
    }

    @PutMapping("/tickets/{ticketId}")
    public ServiceTicketDto updateTicket(@PathVariable UUID ticketId, @Valid @RequestBody UpdateTicketRequest request) {
        return customerService.updateTicket(ticketId, request);
    }
}
