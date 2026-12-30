package com.smartinventory.reporting.service;

import com.smartinventory.inventory.domain.ItemReturnLine;
import com.smartinventory.inventory.domain.ReturnCondition;
import com.smartinventory.inventory.domain.StockLot;
import com.smartinventory.inventory.domain.TransferLine;
import com.smartinventory.inventory.service.ItemReturnService;
import com.smartinventory.inventory.service.TransferService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class TransferReturnExportService {

    private static final String[] TRANSFER_HEADERS = {
            "Transfer ID", "Request Number", "Transfer Date", "Branch Office", "Created By",
            "Line ID", "Stock Lot ID", "Item Name", "Category", "Unit",
            "Quantity", "Rate", "Outstanding Quantity", "Line Status"
    };

    private static final String[] RETURN_HEADERS = {
            "Return ID", "Return Number", "Return Date", "Created By",
            "Transfer Line ID", "Request Number", "Branch Office", "Stock Lot ID", "Item Name", "Category", "Unit",
            "Quantity", "Condition"
    };

    private final TransferService transfers;
    private final ItemReturnService returns;

    public TransferReturnExportService(TransferService transfers, ItemReturnService returns) {
        this.transfers = transfers;
        this.returns = returns;
    }

    public byte[] exportTransfers(
            String requestNumber,
            Long branchOfficeId,
            LocalDate fromDate,
            LocalDate toDate,
            String lotName,
            String status
    ) {
        List<TransferLine> lines = transfers.findLinesForExport(requestNumber, branchOfficeId, fromDate, toDate, lotName, status);
        List<Object[]> rows = new ArrayList<>();
        for (TransferLine line : lines) {
            StockLot lot = line.getStockLot();
            rows.add(new Object[]{
                    line.getTransfer().getId(),
                    line.getTransfer().getRequestNumber(),
                    line.getTransfer().getTransferDate().toString(),
                    line.getTransfer().getBranchOffice().getName(),
                    line.getTransfer().getCreatedBy().getUsername(),
                    line.getId(),
                    lot.getId(),
                    lot.getName(),
                    lot.getCategory().getName(),
                    lot.getUnit().getName(),
                    line.getQuantity(),
                    line.getRate(),
                    line.getOutstandingQuantity(),
                    line.getOutstandingQuantity() > 0 ? "OPEN" : "FULLY_RETURNED"
            });
        }
        return SpreadsheetWriter.write("Transfers", TRANSFER_HEADERS, rows);
    }

    public byte[] exportReturns(
            String returnNumber,
            Long branchOfficeId,
            ReturnCondition condition,
            LocalDate fromDate,
            LocalDate toDate
    ) {
        List<ItemReturnLine> lines = returns.findLinesForExport(returnNumber, branchOfficeId, condition, fromDate, toDate);
        List<Object[]> rows = new ArrayList<>();
        for (ItemReturnLine line : lines) {
            TransferLine tl = line.getTransferLine();
            StockLot lot = tl.getStockLot();
            rows.add(new Object[]{
                    line.getItemReturn().getId(),
                    line.getItemReturn().getReturnNumber(),
                    line.getItemReturn().getReturnDate().toString(),
                    line.getItemReturn().getCreatedBy().getUsername(),
                    tl.getId(),
                    tl.getTransfer().getRequestNumber(),
                    tl.getTransfer().getBranchOffice().getName(),
                    lot.getId(),
                    lot.getName(),
                    lot.getCategory().getName(),
                    lot.getUnit().getName(),
                    line.getQuantity(),
                    line.getCondition().name()
            });
        }
        return SpreadsheetWriter.write("Returns", RETURN_HEADERS, rows);
    }
}
