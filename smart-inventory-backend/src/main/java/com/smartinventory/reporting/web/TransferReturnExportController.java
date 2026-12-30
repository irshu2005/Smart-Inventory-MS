package com.smartinventory.reporting.web;

import com.smartinventory.inventory.domain.ReturnCondition;
import com.smartinventory.reporting.service.TransferReturnExportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
public class TransferReturnExportController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final TransferReturnExportService exportService;

    public TransferReturnExportController(TransferReturnExportService exportService) {
        this.exportService = exportService;
    }

    @GetMapping("/api/v1/transfers/export")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public ResponseEntity<byte[]> exportTransfers(
            @RequestParam(required = false) String requestNumber,
            @RequestParam(required = false) Long branchOfficeId,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate,
            @RequestParam(required = false) String lotName,
            @RequestParam(required = false) String status
    ) {
        return xlsx(exportService.exportTransfers(requestNumber, branchOfficeId, fromDate, toDate, lotName, status), "transfers.xlsx");
    }

    @GetMapping("/api/v1/returns/export")
    @PreAuthorize("hasAnyRole('ADMIN','STOREKEEPER','AUDITOR')")
    public ResponseEntity<byte[]> exportReturns(
            @RequestParam(required = false) String returnNumber,
            @RequestParam(required = false) Long branchOfficeId,
            @RequestParam(required = false) ReturnCondition condition,
            @RequestParam(required = false) LocalDate fromDate,
            @RequestParam(required = false) LocalDate toDate
    ) {
        return xlsx(exportService.exportReturns(returnNumber, branchOfficeId, condition, fromDate, toDate), "returns.xlsx");
    }

    private static ResponseEntity<byte[]> xlsx(byte[] bytes, String filename) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(XLSX_MEDIA_TYPE);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        headers.setCacheControl("no-store");
        return ResponseEntity.ok().headers(headers).body(bytes);
    }
}
