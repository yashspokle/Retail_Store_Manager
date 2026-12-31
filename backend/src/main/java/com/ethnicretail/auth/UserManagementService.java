package com.ethnicretail.auth;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.auth.UserDtos.*;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.security.SecurityUtils;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class UserManagementService {

    private final UserRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserManagementService(UserRepository userRepository,
                                 UserSessionRepository sessionRepository,
                                 PasswordEncoder passwordEncoder,
                                 AuditService auditService) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<EmployeeDto> listEmployees() {
        UUID storeId = SecurityUtils.currentStoreId();
        return userRepository.findByStoreIdOrderByCreatedAtAsc(storeId)
                .stream()
                .map(EmployeeDto::from)
                .toList();
    }

    @Transactional
    public EmployeeDto createEmployee(CreateEmployeeRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        String username = request.username().trim().toLowerCase();
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw ApiException.conflict("USERNAME_EXISTS", "Username already exists: " + username);
        }

        OffsetDateTime now = OffsetDateTime.now();
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setStoreId(storeId);
        user.setUsername(username);
        user.setFullName(request.fullName().trim());
        user.setEmail(request.email());
        user.setPhone(request.phone());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setActive(true);
        user.setCreatedAt(now);
        user.setUpdatedAt(now);

        User saved = userRepository.save(user);
        EmployeeDto dto = EmployeeDto.from(saved);
        auditService.log("EMPLOYEE_CREATED", "USER", saved.getId().toString(), null, dto);
        return dto;
    }

    @Transactional
    public EmployeeDto updateEmployee(UUID id, UpdateEmployeeRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        User user = userRepository.findById(id)
                .filter(u -> u.getStoreId().equals(storeId))
                .orElseThrow(() -> ApiException.notFound("Employee not found"));

        EmployeeDto oldDto = EmployeeDto.from(user);
        user.setFullName(request.fullName().trim());
        user.setEmail(request.email());
        user.setPhone(request.phone());
        user.setRole(request.role());
        if (request.newPassword() != null && !request.newPassword().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        }
        user.setUpdatedAt(OffsetDateTime.now());

        User saved = userRepository.save(user);
        EmployeeDto newDto = EmployeeDto.from(saved);
        auditService.log("EMPLOYEE_UPDATED", "USER", saved.getId().toString(), oldDto, newDto);
        return newDto;
    }

    @Transactional
    public EmployeeDto updateStatus(UUID id, boolean active) {
        UUID storeId = SecurityUtils.currentStoreId();
        if (!active && SecurityUtils.currentUserId().equals(id)) {
            throw ApiException.badRequest("You cannot deactivate your own active account.");
        }
        User user = userRepository.findById(id)
                .filter(u -> u.getStoreId().equals(storeId))
                .orElseThrow(() -> ApiException.notFound("Employee not found"));

        boolean oldActive = user.isActive();
        user.setActive(active);
        user.setUpdatedAt(OffsetDateTime.now());
        User saved = userRepository.save(user);

        if (!active) {
            OffsetDateTime now = OffsetDateTime.now();
            sessionRepository.findByUserIdAndRevokedFalse(saved.getId()).forEach(s -> {
                s.setRevoked(true);
                s.setRevokedAt(now);
                sessionRepository.save(s);
            });
        }

        auditService.log("EMPLOYEE_STATUS_CHANGED", "USER", saved.getId().toString(),
                "active=" + oldActive, "active=" + active);
        return EmployeeDto.from(saved);
    }
}
