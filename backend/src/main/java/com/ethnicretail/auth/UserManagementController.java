package com.ethnicretail.auth;

import com.ethnicretail.auth.UserDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('OWNER')")
public class UserManagementController {

    private final UserManagementService userManagementService;

    public UserManagementController(UserManagementService userManagementService) {
        this.userManagementService = userManagementService;
    }

    @GetMapping
    public List<EmployeeDto> list() {
        return userManagementService.listEmployees();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmployeeDto create(@Valid @RequestBody CreateEmployeeRequest request) {
        return userManagementService.createEmployee(request);
    }

    @PutMapping("/{id}")
    public EmployeeDto update(@PathVariable UUID id, @Valid @RequestBody UpdateEmployeeRequest request) {
        return userManagementService.updateEmployee(id, request);
    }

    @PatchMapping("/{id}/status")
    public EmployeeDto updateStatus(@PathVariable UUID id, @Valid @RequestBody UpdateStatusRequest request) {
        return userManagementService.updateStatus(id, request.active());
    }
}
