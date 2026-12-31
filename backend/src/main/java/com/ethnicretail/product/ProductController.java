package com.ethnicretail.product;

import com.ethnicretail.common.PageResponse;
import com.ethnicretail.product.ProductDtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/categories")
    public List<CategoryDto> listCategories() {
        return productService.listCategories();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public CategoryDto createCategory(@Valid @RequestBody CategoryRequest request) {
        return productService.createCategory(request);
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public CategoryDto updateCategory(@PathVariable UUID id, @Valid @RequestBody CategoryRequest request) {
        return productService.updateCategory(id, request);
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public ProductDto createProduct(@Valid @RequestBody CreateProductRequest request) {
        return productService.createProduct(request);
    }

    @GetMapping("/products")
    public PageResponse<ProductDto> listProducts(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return productService.listProducts(categoryId, activeOnly, search, page, size);
    }

    @GetMapping("/products/{id}")
    public ProductDto getProduct(@PathVariable UUID id) {
        return productService.getProduct(id);
    }

    @PutMapping("/products/{id}")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public ProductDto updateProduct(@PathVariable UUID id, @Valid @RequestBody UpdateProductRequest request) {
        return productService.updateProduct(id, request);
    }

    @PatchMapping("/products/{id}/status")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public ProductDto toggleProductStatus(@PathVariable UUID id, @RequestBody StatusToggleRequest request) {
        return productService.toggleProductStatus(id, request.active());
    }

    @PostMapping("/products/{id}/variants")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public VariantDto addVariant(@PathVariable UUID id, @Valid @RequestBody CreateVariantRequest request) {
        return productService.addVariant(id, request);
    }

    @PutMapping("/products/{id}/variants/{variantId}")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public VariantDto updateVariant(@PathVariable UUID id, @PathVariable UUID variantId,
                                    @Valid @RequestBody UpdateVariantRequest request) {
        return productService.updateVariant(id, variantId, request);
    }

    @PatchMapping("/products/{id}/variants/{variantId}/status")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public VariantDto toggleVariantStatus(@PathVariable UUID id, @PathVariable UUID variantId,
                                          @RequestBody StatusToggleRequest request) {
        return productService.toggleVariantStatus(id, variantId, request.active());
    }

    @GetMapping("/products/variants/search")
    public List<PosVariantSearchDto> searchVariantsForPos(@RequestParam String q) {
        return productService.searchVariantsForPos(q);
    }
}
