package com.smartinventory.controller;

import com.smartinventory.dto.request.ItemReturnRequest;
import com.smartinventory.dto.request.TransferRequest;
import com.smartinventory.dto.response.TransferResponse;
import com.smartinventory.service.ItemReturnService;
import com.smartinventory.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Date;
import java.util.List;
import java.util.Map;

@RestController
public class TransferReturnController {

    private final TransferService transferService;
    private final ItemReturnService itemReturnService;

    public TransferReturnController(TransferService transferService, ItemReturnService itemReturnService) {
        this.transferService = transferService;
        this.itemReturnService = itemReturnService;
    }

    @GetMapping("/api/transfers/open")
    public List<TransferResponse> openTransfers(
            @RequestParam(required = false) String itemName,
            @RequestParam(required = false) Integer categoryId,
            @RequestParam(required = false) Integer branchOfficeId,
            @RequestParam(required = false) String requestNumber,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) Date toDate) {
        return transferService.findOpen(itemName, categoryId, branchOfficeId, requestNumber, fromDate, toDate);
    }

    @PostMapping("/api/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    public List<TransferResponse> create(@Valid @RequestBody TransferRequest request) {
        return transferService.saveTransfer(request);
    }

    @PostMapping("/api/returns")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> createReturn(@Valid @RequestBody ItemReturnRequest request) {
        itemReturnService.saveReturnedItem(request);
        return Map.of("message", "Saved successfully");
    }
}
