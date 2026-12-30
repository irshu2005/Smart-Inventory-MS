package com.smartinventory.reporting.web;

import com.smartinventory.inventory.web.StockMovementResponse;

import java.math.BigDecimal;
import java.util.List;

public record DashboardResponse(
        long totalStockLots,
        long activeStockLots,
        long totalOnHandQuantity,
        long totalRepairQuantity,
        long totalWrittenOffQuantity,
        long totalExemptQuantity,
        BigDecimal totalOnHandValue,
        long activeCategories,
        long activeVendors,
        long activeBranchOffices,
        long openTransferLines,
        long totalTransfers,
        long totalReturns,
        List<LowStockItemResponse> lowStockItems,
        List<StockMovementResponse> recentMovements
) {
}