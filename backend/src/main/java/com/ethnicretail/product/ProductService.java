package com.ethnicretail.product;

import com.ethnicretail.audit.AuditService;
import com.ethnicretail.barcode.Barcode;
import com.ethnicretail.barcode.BarcodeDtos.BarcodeDto;
import com.ethnicretail.barcode.BarcodeDtos.CreateBarcodeRequest;
import com.ethnicretail.barcode.BarcodeRepository;
import com.ethnicretail.barcode.BarcodeService;
import com.ethnicretail.common.ApiException;
import com.ethnicretail.common.MoneyUtil;
import com.ethnicretail.common.PageResponse;
import com.ethnicretail.inventory.Inventory;
import com.ethnicretail.inventory.InventoryRepository;
import com.ethnicretail.inventory.InventoryService;
import com.ethnicretail.product.ProductDtos.*;
import com.ethnicretail.security.SecurityUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProductService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryService inventoryService;
    private final BarcodeRepository barcodeRepository;
    private final BarcodeService barcodeService;
    private final AuditService auditService;

    public ProductService(CategoryRepository categoryRepository,
                          ProductRepository productRepository,
                          ProductVariantRepository variantRepository,
                          InventoryRepository inventoryRepository,
                          InventoryService inventoryService,
                          BarcodeRepository barcodeRepository,
                          BarcodeService barcodeService,
                          AuditService auditService) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.inventoryRepository = inventoryRepository;
        this.inventoryService = inventoryService;
        this.barcodeRepository = barcodeRepository;
        this.barcodeService = barcodeService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> listCategories() {
        return categoryRepository.findByStoreIdOrderByDisplayOrderAscNameAsc(SecurityUtils.currentStoreId())
                .stream()
                .map(CategoryDto::from)
                .toList();
    }

    @Transactional
    public CategoryDto createCategory(CategoryRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        String name = request.name().trim();
        if (categoryRepository.findByStoreIdAndNameIgnoreCase(storeId, name).isPresent()) {
            throw ApiException.conflict("Category already exists: " + name);
        }
        OffsetDateTime now = OffsetDateTime.now();
        Category category = new Category();
        category.setId(UUID.randomUUID());
        category.setStoreId(storeId);
        category.setName(name);
        category.setDescription(request.description());
        category.setDisplayOrder(request.displayOrder());
        category.setActive(request.active());
        category.setCreatedAt(now);
        category.setUpdatedAt(now);
        return CategoryDto.from(categoryRepository.save(category));
    }

    @Transactional
    public CategoryDto updateCategory(UUID id, CategoryRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        Category category = categoryRepository.findById(id)
                .filter(c -> c.getStoreId().equals(storeId))
                .orElseThrow(() -> ApiException.notFound("Category not found"));
        category.setName(request.name().trim());
        category.setDescription(request.description());
        category.setDisplayOrder(request.displayOrder());
        category.setActive(request.active());
        category.setUpdatedAt(OffsetDateTime.now());
        return CategoryDto.from(categoryRepository.save(category));
    }

    @Transactional
    public ProductDto createProduct(CreateProductRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        Category category = categoryRepository.findById(request.categoryId())
                .filter(c -> c.getStoreId().equals(storeId))
                .orElseThrow(() -> ApiException.notFound("Category not found"));

        OffsetDateTime now = OffsetDateTime.now();
        Product product = new Product();
        product.setId(UUID.randomUUID());
        product.setStoreId(storeId);
        product.setCategoryId(category.getId());
        product.setName(request.name().trim());
        product.setBrand(request.brand());
        product.setDescription(request.description());
        product.setFabric(request.fabric());
        product.setHsnCode(request.hsnCode());
        product.setImageUrl(request.imageUrl());
        product.setActive(request.active());
        product.setCreatedAt(now);
        product.setUpdatedAt(now);

        Product saved = productRepository.save(product);

        if (request.variants() != null) {
            for (CreateVariantRequest vReq : request.variants()) {
                addVariantInternal(saved, vReq);
            }
        }

        auditService.log("PRODUCT_CREATED", "PRODUCT", saved.getId().toString(), null, saved.getName());
        return getProduct(saved.getId());
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductDto> listProducts(UUID categoryId, boolean activeOnly, String search, int page, int size) {
        UUID storeId = SecurityUtils.currentStoreId();
        String q = (search == null || search.isBlank()) ? null : search.trim();
        Page<Product> productPage = productRepository.searchProducts(
                storeId, categoryId, activeOnly, q, PageRequest.of(page, Math.min(size, 100))
        );
        List<ProductDto> enriched = enrichProducts(storeId, productPage.getContent());
        Map<UUID, ProductDto> map = enriched.stream().collect(Collectors.toMap(ProductDto::id, Function.identity()));
        return PageResponse.from(productPage.map(p -> map.get(p.getId())));
    }

    @Transactional(readOnly = true)
    public ProductDto getProduct(UUID id) {
        UUID storeId = SecurityUtils.currentStoreId();
        Product product = productRepository.findByIdAndStoreId(id, storeId)
                .filter(p -> p.getDeletedAt() == null)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        return enrichProducts(storeId, List.of(product)).get(0);
    }

    @Transactional
    public ProductDto updateProduct(UUID id, UpdateProductRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        Product product = productRepository.findByIdAndStoreId(id, storeId)
                .filter(p -> p.getDeletedAt() == null)
                .orElseThrow(() -> ApiException.notFound("Product not found"));

        categoryRepository.findById(request.categoryId())
                .filter(c -> c.getStoreId().equals(storeId))
                .orElseThrow(() -> ApiException.notFound("Category not found"));

        Map<String, Object> oldVals = Map.of("name", product.getName(), "active", product.isActive(), "hsnCode", String.valueOf(product.getHsnCode()));

        product.setCategoryId(request.categoryId());
        product.setName(request.name().trim());
        product.setBrand(request.brand());
        product.setDescription(request.description());
        product.setFabric(request.fabric());
        product.setHsnCode(request.hsnCode());
        product.setImageUrl(request.imageUrl());
        product.setActive(request.active());
        product.setUpdatedAt(OffsetDateTime.now());
        productRepository.save(product);

        auditService.log("PRODUCT_UPDATED", "PRODUCT", product.getId().toString(), oldVals,
                Map.of("name", product.getName(), "active", product.isActive(), "hsnCode", String.valueOf(product.getHsnCode())));
        return getProduct(product.getId());
    }

    @Transactional
    public ProductDto toggleProductStatus(UUID id, boolean active) {
        UUID storeId = SecurityUtils.currentStoreId();
        Product product = productRepository.findByIdAndStoreId(id, storeId)
                .filter(p -> p.getDeletedAt() == null)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        boolean old = product.isActive();
        product.setActive(active);
        product.setUpdatedAt(OffsetDateTime.now());
        productRepository.save(product);
        auditService.log("PRODUCT_STATUS_CHANGED", "PRODUCT", id.toString(), "active=" + old, "active=" + active);
        return getProduct(id);
    }

    @Transactional
    public VariantDto addVariant(UUID productId, CreateVariantRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        Product product = productRepository.findByIdAndStoreId(productId, storeId)
                .filter(p -> p.getDeletedAt() == null)
                .orElseThrow(() -> ApiException.notFound("Product not found"));
        ProductVariant saved = addVariantInternal(product, request);
        return getProduct(productId).variants().stream()
                .filter(v -> v.id().equals(saved.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public VariantDto updateVariant(UUID productId, UUID variantId, UpdateVariantRequest request) {
        UUID storeId = SecurityUtils.currentStoreId();
        ProductVariant variant = variantRepository.findByIdAndStoreId(variantId, storeId)
                .filter(v -> v.getProductId().equals(productId) && v.getDeletedAt() == null)
                .orElseThrow(() -> ApiException.notFound("Product variant not found"));

        String newSku = request.sku().trim().toUpperCase();
        if (!variant.getSku().equalsIgnoreCase(newSku)
                && variantRepository.existsByStoreIdAndSkuIgnoreCase(storeId, newSku)) {
            throw ApiException.conflict("SKU_EXISTS", "SKU already exists: " + newSku);
        }

        var oldPurchase = variant.getPurchasePrice();
        var oldSelling = variant.getSellingPrice();

        variant.setSku(newSku);
        variant.setColour(request.colour());
        variant.setSize(request.size());
        variant.setDesignCode(request.designCode());
        variant.setPurchasePrice(MoneyUtil.scale(request.purchasePrice()));
        variant.setSellingPrice(MoneyUtil.scale(request.sellingPrice()));
        variant.setGstRate(request.taxExempt() ? java.math.BigDecimal.ZERO : MoneyUtil.scale(request.gstRate()));
        variant.setTaxExempt(request.taxExempt());
        variant.setActive(request.active());
        variant.setUpdatedAt(OffsetDateTime.now());
        ProductVariant saved = variantRepository.save(variant);

        if (oldSelling.compareTo(saved.getSellingPrice()) != 0 || oldPurchase.compareTo(saved.getPurchasePrice()) != 0) {
            auditService.log("PRODUCT_PRICE_CHANGED", "PRODUCT_VARIANT", saved.getId().toString(),
                    Map.of("sku", saved.getSku(), "purchasePrice", oldPurchase, "sellingPrice", oldSelling),
                    Map.of("sku", saved.getSku(), "purchasePrice", saved.getPurchasePrice(), "sellingPrice", saved.getSellingPrice()));
        }

        return getProduct(productId).variants().stream()
                .filter(v -> v.id().equals(saved.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public VariantDto toggleVariantStatus(UUID productId, UUID variantId, boolean active) {
        UUID storeId = SecurityUtils.currentStoreId();
        ProductVariant variant = variantRepository.findByIdAndStoreId(variantId, storeId)
                .filter(v -> v.getProductId().equals(productId) && v.getDeletedAt() == null)
                .orElseThrow(() -> ApiException.notFound("Product variant not found"));
        boolean old = variant.isActive();
        variant.setActive(active);
        variant.setUpdatedAt(OffsetDateTime.now());
        variantRepository.save(variant);
        auditService.log("VARIANT_STATUS_CHANGED", "PRODUCT_VARIANT", variantId.toString(), "active=" + old, "active=" + active);
        return getProduct(productId).variants().stream()
                .filter(v -> v.id().equals(variantId))
                .findFirst()
                .orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<PosVariantSearchDto> searchVariantsForPos(String query) {
        if (query == null || query.trim().isEmpty()) {
            return List.of();
        }
        UUID storeId = SecurityUtils.currentStoreId();
        List<ProductVariant> variants = variantRepository.searchActiveVariantsForPos(storeId, query.trim(), PageRequest.of(0, 20));
        if (variants.isEmpty()) {
            return List.of();
        }
        Set<UUID> productIds = variants.stream().map(ProductVariant::getProductId).collect(Collectors.toSet());
        Map<UUID, Product> productMap = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        List<UUID> variantIds = variants.stream().map(ProductVariant::getId).toList();
        Map<UUID, Inventory> invMap = inventoryRepository.findByStoreIdAndVariantIdIn(storeId, variantIds).stream()
                .collect(Collectors.toMap(Inventory::getVariantId, Function.identity()));
        Map<UUID, List<Barcode>> barcodeMap = barcodeRepository.findByVariantIdInAndActiveTrue(variantIds).stream()
                .collect(Collectors.groupingBy(Barcode::getVariantId));

        return variants.stream().map(v -> {
            Product p = productMap.get(v.getProductId());
            Inventory inv = invMap.get(v.getId());
            List<Barcode> bList = barcodeMap.getOrDefault(v.getId(), List.of());
            String primaryBc = bList.stream()
                    .filter(Barcode::isPrimary)
                    .map(Barcode::getBarcodeValue)
                    .findFirst()
                    .orElse(bList.isEmpty() ? null : bList.get(0).getBarcodeValue());
            return new PosVariantSearchDto(
                    v.getId(),
                    v.getProductId(),
                    p != null ? p.getName() : "",
                    p != null ? p.getBrand() : null,
                    p != null ? p.getFabric() : null,
                    p != null ? p.getHsnCode() : null,
                    v.getSku(),
                    v.getColour(),
                    v.getSize(),
                    v.getDesignCode(),
                    v.getSellingPrice(),
                    v.getGstRate(),
                    v.isTaxExempt(),
                    inv != null ? inv.getQuantityOnHand() : 0,
                    primaryBc
            );
        }).toList();
    }

    private ProductVariant addVariantInternal(Product product, CreateVariantRequest request) {
        UUID storeId = product.getStoreId();
        String sku = request.sku().trim().toUpperCase();
        if (variantRepository.existsByStoreIdAndSkuIgnoreCase(storeId, sku)) {
            throw ApiException.conflict("SKU_EXISTS", "SKU already exists: " + sku);
        }

        OffsetDateTime now = OffsetDateTime.now();
        ProductVariant variant = new ProductVariant();
        variant.setId(UUID.randomUUID());
        variant.setStoreId(storeId);
        variant.setProductId(product.getId());
        variant.setSku(sku);
        variant.setColour(request.colour());
        variant.setSize(request.size());
        variant.setDesignCode(request.designCode());
        variant.setPurchasePrice(MoneyUtil.scale(request.purchasePrice()));
        variant.setSellingPrice(MoneyUtil.scale(request.sellingPrice()));
        variant.setGstRate(request.taxExempt() ? java.math.BigDecimal.ZERO : MoneyUtil.scale(request.gstRate()));
        variant.setTaxExempt(request.taxExempt());
        variant.setActive(true);
        variant.setCreatedAt(now);
        variant.setUpdatedAt(now);

        ProductVariant saved = variantRepository.save(variant);
        int threshold = request.lowStockThreshold() != null ? request.lowStockThreshold() : 5;
        inventoryService.initializeInventory(storeId, saved.getId(), request.initialStock(), threshold, SecurityUtils.currentUserId());

        if (request.initialBarcode() != null && !request.initialBarcode().isBlank()) {
            Barcode.BarcodeType type = request.initialBarcodeType() != null
                    ? request.initialBarcodeType()
                    : Barcode.BarcodeType.CODE_128;
            barcodeService.createBarcode(new CreateBarcodeRequest(saved.getId(), request.initialBarcode().trim(), type, true));
        }

        return saved;
    }

    private List<ProductDto> enrichProducts(UUID storeId, List<Product> products) {
        if (products.isEmpty()) {
            return List.of();
        }
        Map<UUID, Category> catMap = categoryRepository.findByStoreIdOrderByDisplayOrderAscNameAsc(storeId).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));

        List<UUID> productIds = products.stream().map(Product::getId).toList();
        List<ProductVariant> allVariants = variantRepository.findByProductIdInAndDeletedAtIsNull(productIds);
        List<UUID> variantIds = allVariants.stream().map(ProductVariant::getId).toList();

        Map<UUID, Inventory> invMap = variantIds.isEmpty() ? Map.of() :
                inventoryRepository.findByStoreIdAndVariantIdIn(storeId, variantIds).stream()
                        .collect(Collectors.toMap(Inventory::getVariantId, Function.identity()));
        Map<UUID, List<Barcode>> barcodeMap = variantIds.isEmpty() ? Map.of() :
                barcodeRepository.findByVariantIdInAndActiveTrue(variantIds).stream()
                        .collect(Collectors.groupingBy(Barcode::getVariantId));

        Map<UUID, List<VariantDto>> variantsByProduct = allVariants.stream()
                .sorted(Comparator.comparing(ProductVariant::getCreatedAt))
                .map(v -> {
                    Inventory inv = invMap.get(v.getId());
                    List<BarcodeDto> bDtos = barcodeMap.getOrDefault(v.getId(), List.of()).stream()
                            .map(BarcodeDto::from).toList();
                    return new VariantDto(
                            v.getId(), v.getProductId(), v.getSku(), v.getColour(), v.getSize(),
                            v.getDesignCode(), v.getPurchasePrice(), v.getSellingPrice(), v.getGstRate(),
                            v.isTaxExempt(), v.isActive(),
                            inv != null ? inv.getQuantityOnHand() : 0,
                            inv != null ? inv.getLowStockThreshold() : 5,
                            bDtos
                    );
                })
                .collect(Collectors.groupingBy(VariantDto::productId));

        return products.stream().map(p -> {
            Category cat = catMap.get(p.getCategoryId());
            return new ProductDto(
                    p.getId(),
                    p.getCategoryId(),
                    cat != null ? cat.getName() : "",
                    p.getName(),
                    p.getBrand(),
                    p.getDescription(),
                    p.getFabric(),
                    p.getHsnCode(),
                    p.getImageUrl(),
                    p.isActive(),
                    p.getCreatedAt(),
                    p.getUpdatedAt(),
                    variantsByProduct.getOrDefault(p.getId(), List.of())
            );
        }).toList();
    }
}
