package com.smartinventory.reporting.service;

import com.smartinventory.common.exception.ApiException;
import com.smartinventory.inventory.domain.StockLot;
import com.smartinventory.inventory.repo.StockLotRepository;
import com.smartinventory.inventory.service.StockLotFilter;
import com.smartinventory.inventory.service.StockLotSpecifications;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class StockLotExportService {

    private static final int MAX_EXPORT_ROWS = 10_000;
    private static final String[] HEADERS = {
            "ID", "Name", "Category", "Vendor", "Unit", "PO Number", "Purchase Date",
            "Rack No", "Parts Number", "Serial Number", "Rate",
            "Original Qty", "On Hand Qty", "Repair Qty", "Written Off Qty", "Exempt Qty", "Active"
    };

    private final StockLotRepository lots;

    public StockLotExportService(StockLotRepository lots) {
        this.lots = lots;
    }

    public byte[] exportXlsx(
            String name,
            Long categoryId,
            Long vendorId,
            Integer year,
            LocalDate purchaseFrom,
            LocalDate purchaseTo,
            String rackNo,
            Boolean available
    ) {
        if (year != null && (year < 1 || year > 9999)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The request is invalid");
        }
        if (purchaseFrom != null && purchaseTo != null && purchaseFrom.isAfter(purchaseTo)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "The request is invalid");
        }
        StockLotFilter filter = new StockLotFilter(name, categoryId, vendorId, year, purchaseFrom, purchaseTo, rackNo, available);
        List<StockLot> rows = lots.findAll(
                StockLotSpecifications.matching(filter),
                PageRequest.of(0, MAX_EXPORT_ROWS, Sort.by(Sort.Order.desc("purchaseDate"), Sort.Order.desc("id")))
        ).getContent();

        try (SXSSFWorkbook workbook = new SXSSFWorkbook(200);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            workbook.setCompressTempFiles(true);
            Sheet sheet = workbook.createSheet("Stock Lots");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIndex = 1;
            for (StockLot lot : rows) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(lot.getId());
                row.createCell(1).setCellValue(safeText(lot.getName()));
                row.createCell(2).setCellValue(safeText(lot.getCategory().getName()));
                row.createCell(3).setCellValue(safeText(lot.getVendor().getName()));
                row.createCell(4).setCellValue(safeText(lot.getUnit().getName()));
                row.createCell(5).setCellValue(safeText(lot.getPurchaseOrderNo()));
                row.createCell(6).setCellValue(lot.getPurchaseDate().toString());
                row.createCell(7).setCellValue(safeText(lot.getRackNo()));
                row.createCell(8).setCellValue(safeText(lot.getPartsNumber()));
                row.createCell(9).setCellValue(safeText(lot.getSerialNumber()));
                row.createCell(10).setCellValue(lot.getRate().doubleValue());
                row.createCell(11).setCellValue(lot.getOriginalQuantity());
                row.createCell(12).setCellValue(lot.getOnHandQuantity());
                row.createCell(13).setCellValue(lot.getRepairQuantity());
                row.createCell(14).setCellValue(lot.getWrittenOffQuantity());
                row.createCell(15).setCellValue(lot.getExemptQuantity());
                row.createCell(16).setCellValue(lot.isActive() ? "Yes" : "No");
            }

            workbook.write(out);
            workbook.dispose();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to export stock lots", ex);
        }
    }

    // Prevent Excel formula injection (DDE / CSV-style formula payloads)
    static String safeText(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        char first = value.charAt(0);
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return "'" + value;
        }
        return value;
    }
}