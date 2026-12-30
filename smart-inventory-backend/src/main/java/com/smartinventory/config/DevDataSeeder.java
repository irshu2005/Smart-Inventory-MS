package com.smartinventory.config;

import com.smartinventory.identity.domain.AppUser;
import com.smartinventory.identity.domain.Role;
import com.smartinventory.identity.repo.AppUserRepository;
import com.smartinventory.identity.security.Argon2Gate;
import com.smartinventory.inventory.domain.ItemReturn;
import com.smartinventory.inventory.domain.ItemReturnLine;
import com.smartinventory.inventory.domain.MovementType;
import com.smartinventory.inventory.domain.ReturnCondition;
import com.smartinventory.inventory.domain.StockLot;
import com.smartinventory.inventory.domain.StockLotAttribute;
import com.smartinventory.inventory.domain.StockMovement;
import com.smartinventory.inventory.domain.Transfer;
import com.smartinventory.inventory.domain.TransferLine;
import com.smartinventory.inventory.domain.TransferLineStatus;
import com.smartinventory.inventory.repo.ItemReturnLineRepository;
import com.smartinventory.inventory.repo.ItemReturnRepository;
import com.smartinventory.inventory.repo.StockLotAttributeRepository;
import com.smartinventory.inventory.repo.StockLotRepository;
import com.smartinventory.inventory.repo.StockMovementRepository;
import com.smartinventory.inventory.repo.TransferLineRepository;
import com.smartinventory.inventory.repo.TransferRepository;
import com.smartinventory.master.domain.BranchOffice;
import com.smartinventory.master.domain.Category;
import com.smartinventory.master.domain.CategoryAttribute;
import com.smartinventory.master.domain.Unit;
import com.smartinventory.master.domain.Vendor;
import com.smartinventory.master.repo.BranchOfficeRepository;
import com.smartinventory.master.repo.CategoryAttributeRepository;
import com.smartinventory.master.repo.CategoryRepository;
import com.smartinventory.master.repo.UnitRepository;
import com.smartinventory.master.repo.VendorRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Dev-only idempotent seed runner. Enabled only when SPRING_PROFILES_ACTIVE=dev
 * AND APP_SEED_ENABLED=true. Never runs in prod.
 */
@Component
@Profile("dev")
@ConditionalOnProperty(name = "app.seed-enabled", havingValue = "true")
@Order(100)
public class DevDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final AppUserRepository users;
    private final Argon2PasswordEncoder encoder;
    private final Argon2Gate argon2Gate;
    private final CategoryRepository categories;
    private final CategoryAttributeRepository categoryAttributes;
    private final VendorRepository vendors;
    private final BranchOfficeRepository branchOffices;
    private final UnitRepository units;
    private final StockLotRepository lots;
    private final StockLotAttributeRepository lotAttributes;
    private final StockMovementRepository movements;
    private final TransferRepository transfers;
    private final TransferLineRepository transferLines;
    private final ItemReturnRepository returns;
    private final ItemReturnLineRepository returnLines;

    public DevDataSeeder(
            AppUserRepository users,
            Argon2PasswordEncoder encoder,
            Argon2Gate argon2Gate,
            CategoryRepository categories,
            CategoryAttributeRepository categoryAttributes,
            VendorRepository vendors,
            BranchOfficeRepository branchOffices,
            UnitRepository units,
            StockLotRepository lots,
            StockLotAttributeRepository lotAttributes,
            StockMovementRepository movements,
            TransferRepository transfers,
            TransferLineRepository transferLines,
            ItemReturnRepository returns,
            ItemReturnLineRepository returnLines
    ) {
        this.users = users;
        this.encoder = encoder;
        this.argon2Gate = argon2Gate;
        this.categories = categories;
        this.categoryAttributes = categoryAttributes;
        this.vendors = vendors;
        this.branchOffices = branchOffices;
        this.units = units;
        this.lots = lots;
        this.lotAttributes = lotAttributes;
        this.movements = movements;
        this.transfers = transfers;
        this.transferLines = transferLines;
        this.returns = returns;
        this.returnLines = returnLines;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        LocalDateTime now = LocalDateTime.now();

        AppUser admin = ensureUser("admin", "AdminPass12345!", Role.ADMIN, now);
        AppUser storekeeper = ensureUser("storekeeper", "StorePass12345!", Role.STOREKEEPER, now);
        ensureUser("auditor", "AuditPass12345!", Role.AUDITOR, now);

        if (categories.count() > 0 || lots.count() > 0) {
            log.info("dev seed skipped business data because records already exist");
            return;
        }

        Category laptops = saveCategory("Laptops", true, 3, List.of("Brand", "Model", "RAM", "Storage"), now);
        Category chairs = saveCategory("Office Chairs", true, 5, List.of("Brand", "Color"), now);
        Category paper = saveCategory("Printer Paper", false, 10, List.of("Size", "GSM"), now);

        Vendor techVendor = saveVendor("Himalayan Tech Traders", "Putalisadak, Kathmandu", "01-4221100", now);
        Vendor officeVendor = saveVendor("Kathmandu Office Supplies", "New Road, Kathmandu", "01-4234455", now);

        BranchOffice pokhara = saveBranch("Pokhara Branch", "Chipledhunga", "Kaski", "061-521100", now);
        saveBranch("Biratnagar Branch", "Main Road", "Morang", "021-522200", now);
        saveBranch("Lalitpur Branch", "Jawalakhel", "Lalitpur", "01-5533300", now);

        Unit piece = saveUnit("Piece", now);
        Unit ream = saveUnit("Ream", now);
        saveUnit("Box", now);

        StockLot laptopLot = saveLot(
                laptops, techVendor, piece, "ThinkPad E14 Gen 6", "PO-2026-001",
                LocalDate.of(2026, 1, 15), "A-01", "TP-E14-G6", "SN-TP-2026-01",
                new BigDecimal("115000.00"), 10, List.of("Lenovo", "E14 Gen 6", "16GB", "512GB SSD"),
                storekeeper, now);

        saveLot(
                chairs, officeVendor, piece, "Ergonomic Mesh Chair", "PO-2026-002",
                LocalDate.of(2026, 2, 10), "B-02", "CH-ERG-02", null,
                new BigDecimal("14500.00"), 4, List.of("ErgoPlus", "Black"),
                storekeeper, now);

        saveLot(
                paper, officeVendor, ream, "A4 Copy Paper 80 GSM", "PO-2026-003",
                LocalDate.of(2026, 3, 5), "C-01", "PP-A4-80", null,
                new BigDecimal("650.00"), 25, List.of("A4", "80 GSM"),
                storekeeper, now);

        // Sample transfer: 4 laptops to Pokhara Branch (onHand: 10 -> 6, outstanding: 4)
        Transfer transfer = new Transfer();
        transfer.setRequestNumber("TR-2026-001");
        transfer.setBranchOffice(pokhara);
        transfer.setTransferDate(LocalDate.of(2026, 3, 20));
        transfer.setCreatedBy(storekeeper);
        transfer.setCreatedAt(now);
        transfer.setUpdatedAt(now);
        transfer = transfers.save(transfer);

        laptopLot.setOnHandQuantity(laptopLot.getOnHandQuantity() - 4);
        lots.save(laptopLot);

        TransferLine tl = new TransferLine();
        tl.setTransfer(transfer);
        tl.setStockLot(laptopLot);
        tl.setQuantity(4);
        tl.setRate(laptopLot.getRate());
        tl.setOutstandingQuantity(4);
        tl.setStatus(TransferLineStatus.OPEN);
        tl = transferLines.save(tl);

        saveMovement(laptopLot, MovementType.TRANSFER_OUT, -4, 0, 0, 0, "TRANSFER", transfer.getId(), storekeeper, now,
                "Seed transfer TR-2026-001 to Pokhara Branch");

        // Sample partial return: 1 GOOD (onHand: 6 -> 7) + 1 NEEDS_REPAIR (repair: 0 -> 1); outstanding: 4 -> 2 (still OPEN)
        ItemReturn itemReturn = new ItemReturn();
        itemReturn.setReturnNumber("RT-2026-001");
        itemReturn.setReturnDate(LocalDate.of(2026, 4, 2));
        itemReturn.setCreatedBy(admin);
        itemReturn.setCreatedAt(now);
        itemReturn.setUpdatedAt(now);
        itemReturn = returns.save(itemReturn);

        tl.setOutstandingQuantity(2);
        transferLines.save(tl);

        laptopLot.setOnHandQuantity(laptopLot.getOnHandQuantity() + 1);
        laptopLot.setRepairQuantity(laptopLot.getRepairQuantity() + 1);
        lots.save(laptopLot);

        ItemReturnLine rl1 = new ItemReturnLine();
        rl1.setItemReturn(itemReturn);
        rl1.setTransferLine(tl);
        rl1.setQuantity(1);
        rl1.setCondition(ReturnCondition.GOOD);
        returnLines.save(rl1);
        saveMovement(laptopLot, MovementType.RETURN_GOOD, 1, 0, 0, 0, "ITEM_RETURN", itemReturn.getId(), admin, now,
                "Seed return RT-2026-001 (GOOD)");

        ItemReturnLine rl2 = new ItemReturnLine();
        rl2.setItemReturn(itemReturn);
        rl2.setTransferLine(tl);
        rl2.setQuantity(1);
        rl2.setCondition(ReturnCondition.NEEDS_REPAIR);
        returnLines.save(rl2);
        saveMovement(laptopLot, MovementType.RETURN_REPAIR, 0, 1, 0, 0, "ITEM_RETURN", itemReturn.getId(), admin, now,
                "Seed return RT-2026-001 (NEEDS_REPAIR)");

        log.info("dev seed data created (users, masters, stock lots, sample transfer and return)");
    }

    private AppUser ensureUser(String username, String rawPassword, Role role, LocalDateTime now) {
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
            AppUser u = new AppUser();
            u.setUsername(username);
            u.setPasswordHash(hash);
            u.setRole(role);
            u.setActive(true);
            u.setMustChangePassword(false);
            u.setFailedAttemptCount(0);
            u.setTokenVersion(0);
            u.setCreatedAt(now);
            u.setUpdatedAt(now);
            return users.save(u);
        });
    }

    private Category saveCategory(String name, boolean returnable, int threshold, List<String> attrs, LocalDateTime now) {
        Category c = new Category();
        c.setName(name);
        c.setReturnable(returnable);
        c.setLowStockThreshold(threshold);
        c.setActive(true);
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        c = categories.save(c);
        for (int i = 0; i < attrs.size(); i++) {
            CategoryAttribute ca = new CategoryAttribute();
            ca.setCategory(c);
            ca.setPosition(i + 1);
            ca.setLabel(attrs.get(i));
            categoryAttributes.save(ca);
        }
        return c;
    }

    private Vendor saveVendor(String name, String address, String phone, LocalDateTime now) {
        Vendor v = new Vendor();
        v.setName(name);
        v.setAddress(address);
        v.setPhone(phone);
        v.setActive(true);
        v.setCreatedAt(now);
        v.setUpdatedAt(now);
        return vendors.save(v);
    }

    private BranchOffice saveBranch(String name, String address, String district, String phone, LocalDateTime now) {
        BranchOffice b = new BranchOffice();
        b.setName(name);
        b.setAddress(address);
        b.setDistrict(district);
        b.setPhone(phone);
        b.setActive(true);
        b.setCreatedAt(now);
        b.setUpdatedAt(now);
        return branchOffices.save(b);
    }

    private Unit saveUnit(String name, LocalDateTime now) {
        Unit u = new Unit();
        u.setName(name);
        u.setActive(true);
        u.setCreatedAt(now);
        u.setUpdatedAt(now);
        return units.save(u);
    }

    private StockLot saveLot(
            Category category, Vendor vendor, Unit unit,
            String name, String poNo, LocalDate date, String rack, String partsNo, String serialNo,
            BigDecimal rate, int qty, List<String> attrValues, AppUser actor, LocalDateTime now
    ) {
        StockLot lot = new StockLot();
        lot.setCategory(category);
        lot.setVendor(vendor);
        lot.setUnit(unit);
        lot.setName(name);
        lot.setPurchaseOrderNo(poNo);
        lot.setPurchaseDate(date);
        lot.setRackNo(rack);
        lot.setPartsNumber(partsNo);
        lot.setSerialNumber(serialNo);
        lot.setRate(rate);
        lot.setOriginalQuantity(qty);
        lot.setOnHandQuantity(qty);
        lot.setRepairQuantity(0);
        lot.setWrittenOffQuantity(0);
        lot.setExemptQuantity(0);
        lot.setActive(true);
        lot.setCreatedAt(now);
        lot.setUpdatedAt(now);
        lot = lots.save(lot);
        for (int i = 0; i < attrValues.size(); i++) {
            StockLotAttribute sla = new StockLotAttribute();
            sla.setStockLot(lot);
            sla.setPosition(i + 1);
            sla.setAttributeValue(attrValues.get(i));
            lotAttributes.save(sla);
        }
        saveMovement(lot, MovementType.RECEIPT, qty, 0, 0, 0, "STOCK_LOT", lot.getId(), actor, now, "Initial receipt " + poNo);
        return lot;
    }

    private void saveMovement(
            StockLot lot, MovementType type, int qtyDelta, int repairDelta, int writtenOffDelta, int exemptDelta,
            String docType, Long docId, AppUser actor, LocalDateTime now, String note
    ) {
        StockMovement m = new StockMovement();
        m.setStockLot(lot);
        m.setMovementType(type);
        m.setQuantityDelta(qtyDelta);
        m.setRepairDelta(repairDelta);
        m.setWrittenOffDelta(writtenOffDelta);
        m.setExemptDelta(exemptDelta);
        m.setDocumentType(docType);
        m.setDocumentId(docId);
        m.setCreatedBy(actor);
        m.setCreatedAt(now);
        m.setNote(note);
        movements.save(m);
    }
}