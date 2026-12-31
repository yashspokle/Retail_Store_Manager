package com.ethnicretail.config;

import com.ethnicretail.auth.User;
import com.ethnicretail.auth.UserRepository;
import com.ethnicretail.barcode.Barcode;
import com.ethnicretail.barcode.BarcodeRepository;
import com.ethnicretail.inventory.Inventory;
import com.ethnicretail.inventory.InventoryMovement;
import com.ethnicretail.inventory.InventoryMovementRepository;
import com.ethnicretail.inventory.InventoryRepository;
import com.ethnicretail.loyalty.LoyaltyRule;
import com.ethnicretail.loyalty.LoyaltyRuleRepository;
import com.ethnicretail.product.*;
import com.ethnicretail.security.UserRole;
import com.ethnicretail.store.Store;
import com.ethnicretail.store.StoreRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Development-only sample data seeder. Strictly isolated to the 'dev' Spring profile.
 * Never active in production deployments.
 */
@Component
@Profile("dev")
@Order(2)
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final StoreRepository storeRepository;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryMovementRepository movementRepository;
    private final BarcodeRepository barcodeRepository;
    private final LoyaltyRuleRepository loyaltyRuleRepository;
    private final PasswordEncoder passwordEncoder;

    public DevDataSeeder(StoreRepository storeRepository,
                         UserRepository userRepository,
                         CategoryRepository categoryRepository,
                         ProductRepository productRepository,
                         ProductVariantRepository variantRepository,
                         InventoryRepository inventoryRepository,
                         InventoryMovementRepository movementRepository,
                         BarcodeRepository barcodeRepository,
                         LoyaltyRuleRepository loyaltyRuleRepository,
                         PasswordEncoder passwordEncoder) {
        this.storeRepository = storeRepository;
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.inventoryRepository = inventoryRepository;
        this.movementRepository = movementRepository;
        this.barcodeRepository = barcodeRepository;
        this.loyaltyRuleRepository = loyaltyRuleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        Store store = storeRepository.findFirstByActiveTrueOrderByCreatedAtAsc().orElse(null);
        if (store == null) return;
        UUID storeId = store.getId();
        OffsetDateTime now = OffsetDateTime.now();

        if (userRepository.findByUsernameIgnoreCase("manager").isEmpty()) {
            createUser(storeId, "manager", "Ananya Deshmukh (Manager)", "manager@dev.local", "Manager@123", UserRole.MANAGER, now);
        }
        if (userRepository.findByUsernameIgnoreCase("cashier").isEmpty()) {
            createUser(storeId, "cashier", "Rohan Kulkarni (Cashier)", "cashier@dev.local", "Cashier@123", UserRole.CASHIER, now);
        }

        if (loyaltyRuleRepository.findByStoreIdOrderByMinCompletedVisitsAscPriorityDesc(storeId).isEmpty()) {
            seedRule(storeId, "2nd Visit Welcome (Placeholder)", 1, 1, "10.00", 1, now);
            seedRule(storeId, "3rd Visit Classic (Placeholder)", 2, 2, "15.00", 2, now);
            seedRule(storeId, "4th Visit Gold (Placeholder)", 3, 3, "20.00", 3, now);
            seedRule(storeId, "5th+ Visit Royal Patron (Placeholder)", 4, null, "25.00", 4, now);
        }

        if (productRepository.count() == 0) {
            List<Category> cats = categoryRepository.findByStoreIdOrderByDisplayOrderAscNameAsc(storeId);
            UUID sareesId = findCat(cats, "Sarees");
            UUID kurtisId = findCat(cats, "Kurtis");
            UUID lehengasId = findCat(cats, "Lehengas");
            UUID mensId = findCat(cats, "Men's Ethnic Wear");

            Product saree = createProduct(storeId, sareesId, "Banarasi Katan Silk Saree", "Varanasi Weaves",
                    "Pure Katan silk with antique zari paisley border", "Katan Silk", "5007", now);
            createVariant(storeId, saree.getId(), "BSS-RED", "Crimson Maroon", "Free Size", "ZARI-101",
                    "1650.00", "2500.00", "5.00", 8, "0890123450001", Barcode.BarcodeType.EAN_13, now);
            createVariant(storeId, saree.getId(), "BSS-BLU", "Peacock Teal", "Free Size", "ZARI-102",
                    "1650.00", "2500.00", "5.00", 5, "0890123450002", Barcode.BarcodeType.EAN_13, now);
            createVariant(storeId, saree.getId(), "BSS-GRN", "Emerald Green", "Free Size", "ZARI-103",
                    "1650.00", "2500.00", "5.00", 3, "0890123450003", Barcode.BarcodeType.EAN_13, now);

            Product kurti = createProduct(storeId, kurtisId, "Lucknowi Chikankari Anarkali Kurti", "Awadh Crafts",
                    "Hand-embroidered floral paisley motifs on georgette", "Georgette", "6204", now);
            createVariant(storeId, kurti.getId(), "LCA-IVR-M", "Ivory Gold", "M", "CHK-201",
                    "950.00", "1699.00", "12.00", 12, "8901234500101", Barcode.BarcodeType.EAN_13, now);
            createVariant(storeId, kurti.getId(), "LCA-COR-L", "Coral Rose", "L", "CHK-202",
                    "950.00", "1699.00", "12.00", 4, "8901234500102", Barcode.BarcodeType.EAN_13, now);

            Product lehenga = createProduct(storeId, lehengasId, "Bridal Zardozi Velvet Lehenga", "Rajwadi Couture",
                    "Heavy zardozi & gotta patti bridal ensemble with double dupatta", "Micro Velvet", "6204", now);
            createVariant(storeId, lehenga.getId(), "BZL-MAR-M", "Deep Maroon", "M", "BRD-901",
                    "11000.00", "18500.00", "12.00", 2, "BZL901MAR", Barcode.BarcodeType.CODE_128, now);

            Product kurta = createProduct(storeId, mensId, "Chanderi Jacquard Kurta Set", "Nawab Looms",
                    "Festive silk-blend kurta with churidar", "Chanderi Silk", "6205", now);
            createVariant(storeId, kurta.getId(), "CJK-GLD-40", "Antique Gold", "40", "NWB-301",
                    "1400.00", "2299.00", "12.00", 9, "12345670", Barcode.BarcodeType.EAN_8, now);

            log.info("Seeded dev sample ethnic catalog, barcodes, and loyalty rules.");
        }
    }

    private void createUser(UUID storeId, String username, String fullName, String email,
                            String rawPassword, UserRole role, OffsetDateTime now) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setStoreId(storeId);
        u.setUsername(username);
        u.setFullName(fullName);
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode(rawPassword));
        u.setRole(role);
        u.setActive(true);
        u.setCreatedAt(now);
        u.setUpdatedAt(now);
        userRepository.save(u);
    }

    private void seedRule(UUID storeId, String name, int minV, Integer maxV, String pct, int priority, OffsetDateTime now) {
        LoyaltyRule r = new LoyaltyRule();
        r.setId(UUID.randomUUID());
        r.setStoreId(storeId);
        r.setName(name);
        r.setMinCompletedVisits(minV);
        r.setMaxCompletedVisits(maxV);
        r.setDiscountPercentage(new BigDecimal(pct));
        r.setActive(true);
        r.setPriority(priority);
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        loyaltyRuleRepository.save(r);
    }

    private UUID findCat(List<Category> cats, String name) {
        return cats.stream().filter(c -> c.getName().equalsIgnoreCase(name))
                .map(Category::getId).findFirst().orElse(cats.get(0).getId());
    }

    private Product createProduct(UUID storeId, UUID catId, String name, String brand,
                                  String desc, String fabric, String hsn, OffsetDateTime now) {
        Product p = new Product();
        p.setId(UUID.randomUUID());
        p.setStoreId(storeId);
        p.setCategoryId(catId);
        p.setName(name);
        p.setBrand(brand);
        p.setDescription(desc);
        p.setFabric(fabric);
        p.setHsnCode(hsn);
        p.setActive(true);
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        return productRepository.save(p);
    }

    private void createVariant(UUID storeId, UUID productId, String sku, String colour, String size,
                               String designCode, String purchase, String selling, String gst,
                               int stock, String barcodeVal, Barcode.BarcodeType bType, OffsetDateTime now) {
        ProductVariant v = new ProductVariant();
        v.setId(UUID.randomUUID());
        v.setStoreId(storeId);
        v.setProductId(productId);
        v.setSku(sku);
        v.setColour(colour);
        v.setSize(size);
        v.setDesignCode(designCode);
        v.setPurchasePrice(new BigDecimal(purchase));
        v.setSellingPrice(new BigDecimal(selling));
        v.setGstRate(new BigDecimal(gst));
        v.setTaxExempt(false);
        v.setActive(true);
        v.setCreatedAt(now);
        v.setUpdatedAt(now);
        variantRepository.save(v);

        Inventory inv = new Inventory();
        inv.setId(UUID.randomUUID());
        inv.setStoreId(storeId);
        inv.setVariantId(v.getId());
        inv.setQuantityOnHand(stock);
        inv.setLowStockThreshold(5);
        inv.setUpdatedAt(now);
        inventoryRepository.save(inv);

        InventoryMovement m = new InventoryMovement();
        m.setId(UUID.randomUUID());
        m.setStoreId(storeId);
        m.setVariantId(v.getId());
        m.setMovementType(InventoryMovement.MovementType.PURCHASE);
        m.setQuantityDelta(stock);
        m.setBalanceAfter(stock);
        m.setReferenceType("DEV_SEED");
        m.setReferenceId(v.getId());
        m.setReason("Development initial stock");
        m.setCreatedAt(now);
        movementRepository.save(m);

        Barcode b = new Barcode();
        b.setId(UUID.randomUUID());
        b.setStoreId(storeId);
        b.setVariantId(v.getId());
        b.setBarcodeValue(barcodeVal);
        b.setBarcodeType(bType);
        b.setPrimary(true);
        b.setActive(true);
        b.setCreatedAt(now);
        barcodeRepository.save(b);
    }
}
