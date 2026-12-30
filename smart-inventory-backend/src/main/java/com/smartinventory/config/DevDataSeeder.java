package com.smartinventory.config;

import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.domain.Role;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.identity.security.Argon2Gate;
import com.smartinventory.identity.service.UserManagementService;
import com.smartinventory.identity.web.CreateUserRequest;
import com.smartinventory.inventory.domain.ReturnCondition;
import com.smartinventory.inventory.repo.StockLotRepository;
import com.smartinventory.inventory.service.ItemReturnService;
import com.smartinventory.inventory.service.StockLotService;
import com.smartinventory.inventory.service.TransferService;
import com.smartinventory.inventory.web.AttributeValueRequest;
import com.smartinventory.inventory.web.ItemReturnLineRequest;
import com.smartinventory.inventory.web.ItemReturnRequest;
import com.smartinventory.inventory.web.StockLotRequest;
import com.smartinventory.inventory.web.TransferLineRequest;
import com.smartinventory.inventory.web.TransferLineResponse;
import com.smartinventory.inventory.web.TransferRequest;
import com.smartinventory.inventory.web.TransferResponse;
import com.smartinventory.master.repo.CategoryRepository;
import com.smartinventory.master.service.BranchOfficeService;
import com.smartinventory.master.service.CategoryService;
import com.smartinventory.master.service.UnitService;
import com.smartinventory.master.service.VendorService;
import com.smartinventory.master.web.BranchOfficeRequest;
import com.smartinventory.master.web.CategoryRequest;
import com.smartinventory.master.web.UnitRequest;
import com.smartinventory.master.web.VendorRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dev-only idempotent seed runner. Enabled only when SPRING_PROFILES_ACTIVE=dev
 * AND APP_SEED_ENABLED=true. Never runs in prod (prod also forces app.seed-enabled=false).
 *
 * Business data is created through the real application services, so every seeded row
 * obeys the same validation, movement, and audit rules as an API call.
 */
@Component
@Profile("dev")
@ConditionalOnProperty(name = "app.seed-enabled", havingValue = "true")
@Order(100)
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    public static final String ADMIN_USERNAME = "admin";
    public static final String STOREKEEPER_USERNAME = "storekeeper";
    public static final String AUDITOR_USERNAME = "auditor";

    private final AppUserRepository users;
    private final Argon2PasswordEncoder encoder;
    private final Argon2Gate argon2Gate;
    private final UserManagementService userManagement;
    private final CategoryService categoryService;
    private final VendorService vendorService;
    private final BranchOfficeService branchOfficeService;
    private final UnitService unitService;
    private final StockLotService stockLotService;
    private final TransferService transferService;
    private final ItemReturnService returnService;
    private final CategoryRepository categories;
    private final StockLotRepository lots;

    public DevDataSeeder(
            AppUserRepository users,
            Argon2PasswordEncoder encoder,
            Argon2Gate argon2Gate,
            UserManagementService userManagement,
            CategoryService categoryService,
            VendorService vendorService,
            BranchOfficeService branchOfficeService,
            UnitService unitService,
            StockLotService stockLotService,
            TransferService transferService,
            ItemReturnService returnService,
            CategoryRepository categories,
            StockLotRepository lots
    ) {
        this.users = users;
        this.encoder = encoder;
        this.argon2Gate = argon2Gate;
        this.userManagement = userManagement;
        this.categoryService = categoryService;
        this.vendorService = vendorService;
        this.branchOfficeService = branchOfficeService;
        this.unitService = unitService;
        this.stockLotService = stockLotService;
        this.transferService = transferService;
        this.returnService = returnService;
        this.categories = categories;
        this.lots = lots;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        HttpServletRequest http = seedRequest();
        AppUser admin = ensureUser(ADMIN_USERNAME, "AdminPass12345!", Role.ADMIN);
        authenticateAs(admin);
        try {
            ensureManagedUser(STOREKEEPER_USERNAME, "StorePass12345!", Role.STOREKEEPER, http);
            ensureManagedUser(AUDITOR_USERNAME, "AuditPass12345!", Role.AUDITOR, http);

            if (categories.count() > 0 || lots.count() > 0) {
                log.info("dev seed skipped business data because records already exist");
                return;
            }
            seedBusinessData(http);
            log.info("dev seed data created through application services");
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void seedBusinessData(HttpServletRequest http) {
        // Categories: returnable and non-returnable, each with ordered attribute labels.
        Map<String, Long> cat = new LinkedHashMap<>();
        Map<String, List<String>> catLabels = new LinkedHashMap<>();
        addCategory(cat, catLabels, http, "Laptops", true, 3, List.of("Brand", "Model", "RAM", "Storage"));
        addCategory(cat, catLabels, http, "Office Chairs", true, 5, List.of("Brand", "Color"));
        addCategory(cat, catLabels, http, "Printers", true, 2, List.of("Brand", "Type"));
        addCategory(cat, catLabels, http, "Projectors", true, 1, List.of("Brand", "Lumens"));
        addCategory(cat, catLabels, http, "Printer Paper", false, 10, List.of("Size", "GSM"));
        addCategory(cat, catLabels, http, "Toner Cartridges", false, 4, List.of("Brand", "Color"));
        addCategory(cat, catLabels, http, "Stationery", false, 20, List.of("Item Type"));

        List<Long> vendor = new ArrayList<>();
        String[][] vendorRows = {
                {"Himalayan Tech Traders", "Putalisadak, Kathmandu", "01-4221100"},
                {"Kathmandu Office Supplies", "New Road, Kathmandu", "01-4234455"},
                {"Everest IT Distributors", "Durbar Marg, Kathmandu", "01-4245566"},
                {"Annapurna Furniture House", "Teku, Kathmandu", "01-4256677"},
                {"Bagmati Stationers", "Ason, Kathmandu", "01-4267788"},
                {"Lumbini Electronics", "Butwal", "071-540011"},
                {"Gandaki Computer Hub", "Pokhara", "061-530022"},
                {"Koshi Office Mart", "Biratnagar", "021-530033"},
                {"Sagarmatha Peripherals", "Baneshwor, Kathmandu", "01-4470044"}
        };
        for (String[] row : vendorRows) {
            vendor.add(vendorService.create(new VendorRequest(row[0], row[1], row[2]), http).id());
        }

        List<Long> branch = new ArrayList<>();
        String[][] branchRows = {
                {"Pokhara Branch", "Chipledhunga", "Kaski"},
                {"Biratnagar Branch", "Main Road", "Morang"},
                {"Lalitpur Branch", "Jawalakhel", "Lalitpur"},
                {"Butwal Branch", "Traffic Chowk", "Rupandehi"},
                {"Nepalgunj Branch", "Surkhet Road", "Banke"},
                {"Dharan Branch", "Putali Line", "Sunsari"},
                {"Hetauda Branch", "Main Road", "Makwanpur"}
        };
        for (String[] row : branchRows) {
            branch.add(branchOfficeService.create(new BranchOfficeRequest(row[0], row[1], row[2], null), http).id());
        }

        Map<String, Long> unit = new LinkedHashMap<>();
        for (String name : List.of("Piece", "Ream", "Box", "Set", "Packet")) {
            unit.put(name, unitService.create(new UnitRequest(name), http).id());
        }

        // 42 lots across 2023-2026. Index determines category, quantities, and dates.
        String[] lotNames = {
                "ThinkPad E14", "Dell Latitude 5440", "HP ProBook 450", "Office Chair Mesh", "Office Chair Leather",
                "HP LaserJet Pro", "Epson EcoTank L3250", "Epson Projector EB-X06", "A4 Copy Paper 80 GSM", "HP 88A Toner",
                "Ball Pen Blue", "Lenovo ThinkBook 15", "Acer Aspire 5", "Executive Chair", "Canon LBP2900",
                "BenQ Projector MS560", "A4 Copy Paper 70 GSM", "Canon 337 Toner", "Stapler Medium", "Dell OptiPlex SFF",
                "Visitor Chair", "Brother HL-L2321D", "ViewSonic Projector PA503", "Legal Paper 75 GSM", "Samsung MLT-D111S",
                "Notebook A5", "Asus VivoBook 15", "Conference Chair", "Pantum P2500W", "Sony Projector VPL-DX221",
                "A3 Paper 80 GSM", "Brother TN-2365 Toner", "Marker Pen Set", "MacBook Air M2", "Ergonomic Stool",
                "HP Smart Tank 580", "A4 Color Paper", "HP 12A Toner", "File Folder", "Lenovo IdeaPad Slim 3",
                "Stacking Chair", "Whiteboard Marker"
        };
        String[] lotCategories = {
                "Laptops", "Laptops", "Laptops", "Office Chairs", "Office Chairs",
                "Printers", "Printers", "Projectors", "Printer Paper", "Toner Cartridges",
                "Stationery", "Laptops", "Laptops", "Office Chairs", "Printers",
                "Projectors", "Printer Paper", "Toner Cartridges", "Stationery", "Laptops",
                "Office Chairs", "Printers", "Projectors", "Printer Paper", "Toner Cartridges",
                "Stationery", "Laptops", "Office Chairs", "Printers", "Projectors",
                "Printer Paper", "Toner Cartridges", "Stationery", "Laptops", "Office Chairs",
                "Printers", "Printer Paper", "Toner Cartridges", "Stationery", "Laptops",
                "Office Chairs", "Stationery"
        };
        int[] years = {2023, 2024, 2025, 2026};
        List<Long> lot = new ArrayList<>();
        List<Integer> lotQty = new ArrayList<>();
        for (int i = 0; i < lotNames.length; i++) {
            String categoryName = lotCategories[i];
            int quantity = 6 + (i * 7) % 40;
            String unitName = categoryName.equals("Printer Paper") ? "Ream" : "Piece";
            LocalDate purchaseDate = LocalDate.of(years[i % years.length], 1 + (i % 12), 1 + (i % 27));
            List<AttributeValueRequest> attributes = new ArrayList<>();
            List<String> labels = catLabels.get(categoryName);
            for (int p = 0; p < labels.size(); p++) {
                attributes.add(new AttributeValueRequest(p + 1, labels.get(p) + " " + (char) ('A' + (i % 5))));
            }
            BigDecimal rate = BigDecimal.valueOf(500L + (i * 1370L) % 120000L).setScale(2);
            long id = stockLotService.create(new StockLotRequest(
                    lotNames[i],
                    cat.get(categoryName),
                    vendor.get(i % vendor.size()),
                    unit.get(unitName),
                    String.format("PO-%d-%03d", purchaseDate.getYear(), i + 1),
                    purchaseDate,
                    quantity,
                    rate,
                    attributes,
                    "R-" + (char) ('A' + i % 6) + "-" + (1 + i % 9),
                    "PN-" + (1000 + i),
                    i % 3 == 0 ? "SN-" + (10000 + i) : null
            ), http).id();
            lot.add(id);
            lotQty.add(quantity);
        }

        // 12 transfers to several branches. Lines reference lot indexes.
        // Lots 0..: quantities are large enough for these transfers.
        List<TransferResponse> tr = new ArrayList<>();
        tr.add(transfer(http, "TR-2026-001", branch.get(0), LocalDate.of(2026, 2, 3), line(lot.get(0), 4), line(lot.get(1), 2)));
        tr.add(transfer(http, "TR-2026-002", branch.get(1), LocalDate.of(2026, 2, 14), line(lot.get(3), 3)));
        tr.add(transfer(http, "TR-2026-003", branch.get(2), LocalDate.of(2026, 3, 1), line(lot.get(5), lotQty.get(5))));  // fully transferred -> zero on hand
        tr.add(transfer(http, "TR-2026-004", branch.get(3), LocalDate.of(2026, 3, 12), line(lot.get(2), 3), line(lot.get(11), 2)));
        tr.add(transfer(http, "TR-2026-005", branch.get(4), LocalDate.of(2026, 4, 5), line(lot.get(7), 2)));
        tr.add(transfer(http, "TR-2026-006", branch.get(5), LocalDate.of(2026, 4, 18), line(lot.get(4), 2), line(lot.get(13), 1)));
        tr.add(transfer(http, "TR-2026-007", branch.get(6), LocalDate.of(2026, 5, 2), line(lot.get(8), 5)));   // non-returnable
        tr.add(transfer(http, "TR-2026-008", branch.get(0), LocalDate.of(2026, 5, 20), line(lot.get(12), 2)));
        tr.add(transfer(http, "TR-2026-009", branch.get(1), LocalDate.of(2026, 6, 9), line(lot.get(14), lotQty.get(14)))); // zero on hand
        tr.add(transfer(http, "TR-2026-010", branch.get(2), LocalDate.of(2026, 6, 25), line(lot.get(6), 1), line(lot.get(15), 1)));
        tr.add(transfer(http, "TR-2026-011", branch.get(3), LocalDate.of(2026, 7, 7), line(lot.get(9), 3)));   // non-returnable
        tr.add(transfer(http, "TR-2026-012", branch.get(4), LocalDate.of(2026, 8, 15), line(lot.get(19), 2)));

        // Returns: fully returned and partially returned transfers, all four conditions.
        // TR-001 line 0 (lot 0, qty 4): fully returned as 2 GOOD + 1 NEEDS_REPAIR + 1 UNREPAIRABLE.
        long l0 = lineId(tr.get(0), lot.get(0));
        ret(http, "RT-2026-001", LocalDate.of(2026, 3, 5),
                new ItemReturnLineRequest(l0, 2, ReturnCondition.GOOD),
                new ItemReturnLineRequest(l0, 1, ReturnCondition.NEEDS_REPAIR),
                new ItemReturnLineRequest(l0, 1, ReturnCondition.UNREPAIRABLE));
        // TR-001 line 1 (lot 1, qty 2): partial, 1 EXEMPTION.
        ret(http, "RT-2026-002", LocalDate.of(2026, 3, 9),
                new ItemReturnLineRequest(lineId(tr.get(0), lot.get(1)), 1, ReturnCondition.EXEMPTION));
        // TR-002 (lot 3, qty 3): fully returned GOOD.
        ret(http, "RT-2026-003", LocalDate.of(2026, 3, 20),
                new ItemReturnLineRequest(lineId(tr.get(1), lot.get(3)), 3, ReturnCondition.GOOD));
        // TR-004 line lot 2 (qty 3): partial NEEDS_REPAIR.
        ret(http, "RT-2026-004", LocalDate.of(2026, 4, 1),
                new ItemReturnLineRequest(lineId(tr.get(3), lot.get(2)), 1, ReturnCondition.NEEDS_REPAIR));
        // TR-005 (lot 7, qty 2): fully returned, 1 GOOD + 1 EXEMPTION.
        long l7 = lineId(tr.get(4), lot.get(7));
        ret(http, "RT-2026-005", LocalDate.of(2026, 5, 1),
                new ItemReturnLineRequest(l7, 1, ReturnCondition.GOOD),
                new ItemReturnLineRequest(l7, 1, ReturnCondition.EXEMPTION));
        // TR-006 line lot 4 (qty 2): partial UNREPAIRABLE.
        ret(http, "RT-2026-006", LocalDate.of(2026, 5, 12),
                new ItemReturnLineRequest(lineId(tr.get(5), lot.get(4)), 1, ReturnCondition.UNREPAIRABLE));
        // TR-008 (lot 12, qty 2): fully returned GOOD.
        ret(http, "RT-2026-006B", LocalDate.of(2026, 6, 1),
                new ItemReturnLineRequest(lineId(tr.get(7), lot.get(12)), 2, ReturnCondition.GOOD));
        // TR-010 line lot 6: partial GOOD.
        ret(http, "RT-2026-007", LocalDate.of(2026, 7, 3),
                new ItemReturnLineRequest(lineId(tr.get(9), lot.get(6)), 1, ReturnCondition.GOOD));
    }

    private void addCategory(
            Map<String, Long> ids,
            Map<String, List<String>> labels,
            HttpServletRequest http,
            String name,
            boolean returnable,
            int threshold,
            List<String> attributes
    ) {
        long id = categoryService.create(new CategoryRequest(name, returnable, attributes, threshold), http).id();
        ids.put(name, id);
        labels.put(name, attributes);
    }

    private static TransferLineRequest line(long lotId, int quantity) {
        return new TransferLineRequest(lotId, quantity);
    }

    private TransferResponse transfer(HttpServletRequest http, String requestNumber, long branchId, LocalDate date, TransferLineRequest... lines) {
        return transferService.create(new TransferRequest(requestNumber, branchId, date, List.of(lines)), http);
    }

    private void ret(HttpServletRequest http, String returnNumber, LocalDate date, ItemReturnLineRequest... lines) {
        returnService.create(new ItemReturnRequest(returnNumber, date, List.of(lines)), http);
    }

    private static long lineId(TransferResponse transfer, long lotId) {
        for (TransferLineResponse line : transfer.lines()) {
            if (line.stockLotId() == lotId) {
                return line.id();
            }
        }
        throw new IllegalStateException("seed transfer line not found");
    }

    private AppUser ensureUser(String username, String rawPassword, Role role) {
        return users.findByUsernameIgnoreCase(username).orElseGet(() -> {
            if (!argon2Gate.tryEnter()) {
                throw new IllegalStateException("Argon2 gate unavailable during dev seeding");
            }
            String hash;
            try {
                hash = encoder.encode(rawPassword);
            } finally {
                argon2Gate.exit();
            }
            LocalDateTime now = LocalDateTime.now();
            AppUser user = new AppUser();
            user.setUsername(username);
            user.setPasswordHash(hash);
            user.setRole(role);
            user.setActive(true);
            user.setMustChangePassword(false);
            user.setFailedAttemptCount(0);
            user.setTokenVersion(0);
            user.setCreatedAt(now);
            user.setUpdatedAt(now);
            return users.save(user);
        });
    }

    private void ensureManagedUser(String username, String password, Role role, HttpServletRequest http) {
        if (users.findByUsernameIgnoreCase(username).isEmpty()) {
            userManagement.create(new CreateUserRequest(username, password, role, false), http);
        }
    }

    private static void authenticateAs(AppUser user) {
        Jwt jwt = Jwt.withTokenValue("dev-seed")
                .header("alg", "none")
                .subject(Long.toString(user.getId()))
                .claim("role", user.getRole().name())
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));
    }

    /** Minimal request used only so audit rows can record a client address during seeding. */
    private static HttpServletRequest seedRequest() {
        return (HttpServletRequest) Proxy.newProxyInstance(
                HttpServletRequest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getRemoteAddr":
                            return "127.0.0.1";
                        case "toString":
                            return "DevSeedRequest";
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "equals":
                            return proxy == args[0];
                        default:
                            Class<?> type = method.getReturnType();
                            if (type == boolean.class) {
                                return false;
                            }
                            if (type == int.class) {
                                return 0;
                            }
                            if (type == long.class) {
                                return 0L;
                            }
                            return null;
                    }
                });
    }
}
