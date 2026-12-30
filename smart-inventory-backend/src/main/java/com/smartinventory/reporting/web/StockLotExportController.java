package com.smartinventory.reporting.web;

import com.smartinventory.reporting.service.StockLotExportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/stock-lots")
public class StockLotExportController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final StockLotExportService exportService;

    public StockLotExportController(StockLotExportService exportService) {
        this.exportService = exportService;
    }

    @GetMapping("/export")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long vendorId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) LocalDate purchaseFrom,
            @RequestParam(required = false) LocalDate purchaseTo,
            @RequestParam(required = false) String rackNo,
            @RequestParam(required = false) Boolean available
    ) {
        byte[] bytes = exportService.exportXlsx(name, categoryId, vendorId, year, purchaseFrom, purchaseTo, rackNo, available);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(XLSX_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment().filename("stock-lots.xlsx").build());
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}