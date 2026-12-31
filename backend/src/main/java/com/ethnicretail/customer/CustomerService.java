package com.ethnicretail.customer;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.common.MoneyUtil;
import com.ethnicretail.common.PageResponse;
import com.ethnicretail.customer.CustomerDtos.*;
import com.ethnicretail.security.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final CustomerLoyaltyRepository loyaltyRepository;
    private final CustomerServiceTicketRepository ticketRepository;
    private final AuditService auditService;

    public CustomerService(CustomerRepository customerRepository,
                           CustomerLoyaltyRepository loyaltyRepository,
                           CustomerServiceTicketRepository ticketRepository,
                           AuditService auditService) {
        this.customerRepository = customerRepository;
        this.loyaltyRepository = loyaltyRepository;
        this.ticketRepository = ticketRepository;
        this.auditService = auditService;
    }

    @Transactional
    public CustomerDto createCustomer(CreateCustomerRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        String mobile = normalizeMobile(request.mobileNumber());
        if (customerRepository.existsByStoreIdAndMobileNumber(storeId, mobile)) {
            throw ApiException.conflict("MOBILE_EXISTS", "A customer with mobile number " + mobile + " already exists.");
        }

        OffsetDateTime now = OffsetDateTime.now();
        Customer customer = new Customer();
        customer.setId(UUID.randomUUID());
        customer.setStoreId(storeId);
        customer.setName(request.name().trim());
        customer.setMobileNumber(mobile);
        customer.setEmail(request.email());
        customer.setAddress(request.address());
        customer.setRegistrationDate(now);
        customer.setActive(true);
        customer.setCreatedAt(now);
        customer.setUpdatedAt(now);
        Customer saved = customerRepository.save(customer);

        CustomerLoyalty loyalty = new CustomerLoyalty();
        loyalty.setId(UUID.randomUUID());
        loyalty.setStoreId(storeId);
        loyalty.setCustomerId(saved.getId());
        loyalty.setCompletedVisits(0);
        loyalty.setTotalAmountSpent(MoneyUtil.ZERO);
        loyalty.setTotalDiscountAvailed(MoneyUtil.ZERO);
        loyalty.setTierLabel("New Guest");
        loyalty.setUpdatedAt(now);
        CustomerLoyalty savedLoyalty = loyaltyRepository.save(loyalty);

        auditService.log("CUSTOMER_CREATED", "CUSTOMER", saved.getId().toString(), null, saved.getMobileNumber());
        return toDto(saved, savedLoyalty);
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerDto> listCustomers(String search, int page, int size) {
        UUID storeId = SecurityUtils.currentStoreId();
        String q = (search == null || search.isBlank()) ? null : search.trim();
        Page<Customer> customers = customerRepository.searchCustomers(storeId, q, PageRequest.of(page, Math.min(size, 100)));
        List<UUID> ids = customers.getContent().stream().map(Customer::getId).toList();
        Map<UUID, CustomerLoyalty> loyaltyMap = ids.isEmpty() ? Map.of() :
                loyaltyRepository.findByCustomerIdIn(ids).stream()
                        .collect(Collectors.toMap(CustomerLoyalty::getCustomerId, Function.identity()));

        return PageResponse.from(customers.map(c -> toDto(c, loyaltyMap.get(c.getId()))));
    }

    @Transactional(readOnly = true)
    public CustomerDto getCustomer(UUID id) {
        UUID storeId = SecurityUtils.currentStoreId();
        Customer customer = customerRepository.findByIdAndStoreId(id, storeId)
                .orElseThrow(() -> ApiException.notFound("Customer not found"));
        CustomerLoyalty loyalty = loyaltyRepository.findByCustomerId(customer.getId()).orElse(null);
        return toDto(customer, loyalty);
    }

    @Transactional(readOnly = true)
    public CustomerDto getByMobile(String mobileNumber) {
        UUID storeId = SecurityUtils.currentStoreId();
        String mobile = normalizeMobile(mobileNumber);
        Customer customer = customerRepository.findByStoreIdAndMobileNumber(storeId, mobile)
                .orElseThrow(() -> ApiException.notFound("Customer not found for mobile: " + mobile));
        CustomerLoyalty loyalty = loyaltyRepository.findByCustomerId(customer.getId()).orElse(null);
        return toDto(customer, loyalty);
    }

    @Transactional
    public CustomerDto updateCustomer(UUID id, UpdateCustomerRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        Customer customer = customerRepository.findByIdAndStoreId(id, storeId)
                .orElseThrow(() -> ApiException.notFound("Customer not found"));

        String newMobile = normalizeMobile(request.mobileNumber());
        if (!customer.getMobileNumber().equals(newMobile)
                && customerRepository.existsByStoreIdAndMobileNumber(storeId, newMobile)) {
            throw ApiException.conflict("MOBILE_EXISTS", "Another customer already uses mobile " + newMobile);
        }

        customer.setName(request.name().trim());
        customer.setMobileNumber(newMobile);
        customer.setEmail(request.email());
        customer.setAddress(request.address());
        customer.setActive(request.active());
        customer.setUpdatedAt(OffsetDateTime.now());
        Customer saved = customerRepository.save(customer);
        CustomerLoyalty loyalty = loyaltyRepository.findByCustomerId(saved.getId()).orElse(null);
        return toDto(saved, loyalty);
    }

    @Transactional
    public void recordCompletedSaleVisit(UUID storeId, UUID customerId, BigDecimal amountSpent,
                                         BigDecimal discountAvailed, OffsetDateTime visitDate) {
        if (customerId == null) return;
        CustomerLoyalty loyalty = loyaltyRepository.findByCustomerId(customerId)
                .orElseGet(() -> {
                    CustomerLoyalty cl = new CustomerLoyalty();
                    cl.setId(UUID.randomUUID());
                    cl.setStoreId(storeId);
                    cl.setCustomerId(customerId);
                    cl.setCompletedVisits(0);
                    cl.setTotalAmountSpent(MoneyUtil.ZERO);
                    cl.setTotalDiscountAvailed(MoneyUtil.ZERO);
                    return cl;
                });

        int visits = loyalty.getCompletedVisits() + 1;
        loyalty.setCompletedVisits(visits);
        loyalty.setTotalAmountSpent(MoneyUtil.scale(loyalty.getTotalAmountSpent().add(amountSpent)));
        loyalty.setTotalDiscountAvailed(MoneyUtil.scale(loyalty.getTotalDiscountAvailed().add(discountAvailed)));
        loyalty.setLastVisitDate(visitDate);
        loyalty.setTierLabel(deriveTierLabel(visits));
        loyalty.setUpdatedAt(OffsetDateTime.now());
        loyaltyRepository.save(loyalty);
    }

    @Transactional(readOnly = true)
    public List<ServiceTicketDto> listTickets(UUID customerId) {
        UUID storeId = SecurityUtils.currentStoreId();
        return ticketRepository.findByStoreIdAndCustomerIdOrderByCreatedAtDesc(storeId, customerId)
                .stream()
                .map(ServiceTicketDto::from)
                .toList();
    }

    @Transactional
    public ServiceTicketDto createTicket(UUID customerId, CreateTicketRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        customerRepository.findByIdAndStoreId(customerId, storeId)
                .orElseThrow(() -> ApiException.notFound("Customer not found"));

        OffsetDateTime now = OffsetDateTime.now();
        CustomerServiceTicket ticket = new CustomerServiceTicket();
        ticket.setId(UUID.randomUUID());
        ticket.setStoreId(storeId);
        ticket.setCustomerId(customerId);
        ticket.setSaleId(request.saleId());
        ticket.setTicketNumber("TKT-" + Long.toString(Math.abs(UUID.randomUUID().getMostSignificantBits()), 36).toUpperCase().substring(0, 7));
        ticket.setSubject(request.subject().trim());
        ticket.setDescription(request.description().trim());
        ticket.setStatus(CustomerServiceTicket.TicketStatus.OPEN);
        ticket.setPriority(request.priority() != null ? request.priority() : CustomerServiceTicket.TicketPriority.MEDIUM);
        ticket.setCreatedBy(SecurityUtils.currentUserId());
        ticket.setCreatedAt(now);
        ticket.setUpdatedAt(now);

        return ServiceTicketDto.from(ticketRepository.save(ticket));
    }

    @Transactional
    public ServiceTicketDto updateTicket(UUID ticketId, UpdateTicketRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        CustomerServiceTicket ticket = ticketRepository.findById(ticketId)
                .filter(t -> t.getStoreId().equals(storeId))
                .orElseThrow(() -> ApiException.notFound("Service ticket not found"));

        if (request.status() != null) ticket.setStatus(request.status());
        if (request.priority() != null) ticket.setPriority(request.priority());
        if (request.resolutionNotes() != null) ticket.setResolutionNotes(request.resolutionNotes());
        ticket.setUpdatedAt(OffsetDateTime.now());
        return ServiceTicketDto.from(ticketRepository.save(ticket));
    }

    private String deriveTierLabel(int visits) {
        if (visits >= 5) return "Royal Patron";
        if (visits >= 3) return "Gold Member";
        if (visits >= 1) return "Returning Patron";
        return "New Guest";
    }

    private String normalizeMobile(String raw) {
        return raw == null ? "" : raw.replaceAll("[\\s\\-]", "").trim();
    }

    private CustomerDto toDto(Customer c, CustomerLoyalty l) {
        return new CustomerDto(
                c.getId(),
                c.getName(),
                c.getMobileNumber(),
                c.getEmail(),
                c.getAddress(),
                c.getRegistrationDate(),
                l != null ? l.getCompletedVisits() : 0,
                l != null ? l.getTotalAmountSpent() : MoneyUtil.ZERO,
                l != null ? l.getTotalDiscountAvailed() : MoneyUtil.ZERO,
                l != null ? l.getLastVisitDate() : null,
                l != null ? l.getTierLabel() : "New Guest",
                c.isActive()
        );
    }
}
