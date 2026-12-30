package com.smartinventory.reporting.service;

import com.smartinventory.inventory.domain.StockLot;
import com.smartinventory.inventory.domain.TransferLineStatus;
import com.smartinventory.inventory.repo.ItemReturnRepository;
import com.smartinventory.inventory.repo.StockLotRepository;
import com.smartinventory.inventory.repo.TransferLineRepository;
import com.smartinventory.inventory.repo.TransferRepository;
import com.smartinventory.inventory.service.StockMovementService;
import com.smartinventory.master.repo.BranchOfficeRepository;
import com.smartinventory.master.repo.CategoryRepository;
import com.smartinventory.master.repo.VendorRepository;
import com.smartinventory.reporting.web.DashboardResponse;
import com.smartinventory.reporting.web.LowStockItemResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private final StockLotRepository lots;
    private final CategoryRepository categories;
    private final VendorRepository vendors;
    private final BranchOfficeRepository branchOffices;
    private final TransferRepository transfers;
    private final TransferLineRepository transferLines;
    private final ItemReturnRepository returns;
    private final StockMovementService movementService;

    public ReportService(
            StockLotRepository lots,
            CategoryRepository categories,
            VendorRepository vendors,
            BranchOfficeRepository branchOffices,
            TransferRepository transfers,
            TransferLineRepository transferLines,
            ItemReturnRepository returns,
            StockMovementService movementService
    ) {
        this.lots = lots;
        this.categories = categories;
        this.vendors = vendors;
        this.branchOffices = branchOffices;
        this.transfers = transfers;
        this.transferLines = transferLines;
        this.returns = returns;
        this.movementService = movementService;
    }

    public DashboardResponse dashboard() {
        List<StockLot> allLots = lots.findAll();
        long totalLots = allLots.size();
        long activeLots = 0;
        long totalOnHand = 0;
        long totalRepair = 0;
        long totalWrittenOff = 0;
        long totalExempt = 0;
        BigDecimal totalValue = BigDecimal.ZERO;

        for (StockLot lot : allLots) {
            if (lot.isActive()) {
                activeLots++;
                totalOnHand += lot.getOnHandQuantity();
                totalRepair += lot.getRepairQuantity();
                totalWrittenOff += lot.getWrittenOffQuantity();
                totalExempt += lot.getExemptQuantity();
                totalValue = totalValue.add(lot.getRate().multiply(BigDecimal.valueOf(lot.getOnHandQuantity())));
            }
        }

        List<LowStockItemResponse> lowStock = allLots.stream()
                .filter(StockLot::isActive)
                .filter(lot -> {
                    int threshold = lot.getReorderLevel() != null
                            ? lot.getReorderLevel()
                            : lot.getCategory().getLowStockThreshold();
                    return threshold > 0 && lot.getOnHandQuantity() <= threshold;
                })
                .sorted(Comparator.comparingInt(StockLot::getOnHandQuantity).thenComparingLong(StockLot::getId))
                .limit(20)
                .map(lot -> {
                    int threshold = lot.getReorderLevel() != null
                            ? lot.getReorderLevel()
                            : lot.getCategory().getLowStockThreshold();
                    return new LowStockItemResponse(
                            lot.getId(),
                            lot.getName(),
                            lot.getCategory().getName(),
                            lot.getUnit().getName(),
                            lot.getOnHandQuantity(),
                            threshold
                    );
                })
                .toList();

        long activeCategories = categories.findAll().stream().filter(c -> c.isActive()).count();
        long activeVendors = vendors.findAll().stream().filter(v -> v.isActive()).count();
        long activeBranches = branchOffices.findAll().stream().filter(b -> b.isActive()).count();
        long openLines = transferLines.count((root, query, cb) -> cb.and(
                cb.equal(root.get("status"), TransferLineStatus.OPEN),
                cb.greaterThan(root.get("outstandingQuantity"), 0)
        ));

        return new DashboardResponse(
                totalLots,
                activeLots,
                totalOnHand,
                totalRepair,
                totalWrittenOff,
                totalExempt,
                totalValue,
                activeCategories,
                activeVendors,
                activeBranches,
                openLines,
                transfers.count(),
                returns.count(),
                lowStock,
                movementService.recent(10)
        );
    }
}