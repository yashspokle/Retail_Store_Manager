package com.ethnicretail.returns;

import com.ethnicretail.common.PageResponse;
import com.ethnicretail.returns.ReturnDtos.CreateReturnRequest;
import com.ethnicretail.returns.ReturnDtos.SalesReturnDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/returns")
public class ReturnController {

    private final ReturnService returnService;

    public ReturnController(ReturnService returnService) {
        this.returnService = returnService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public SalesReturnDto createReturn(@Valid @RequestBody CreateReturnRequest request) {
        return returnService.processReturn(request);
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public PageResponse<SalesReturnDto> listReturns(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return returnService.listReturns(page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public SalesReturnDto getReturn(@PathVariable UUID id) {
        return returnService.getReturn(id);
    }
}
