package com.smartinventory.service;

import com.smartinventory.dto.request.TransferRequest;
import com.smartinventory.dto.response.Mappers;
import com.smartinventory.dto.response.TransferResponse;
import com.smartinventory.entity.BranchOffice;
import com.smartinventory.entity.Category;
import com.smartinventory.entity.Item;
import com.smartinventory.entity.Transfer;
import com.smartinventory.exception.ApiException;
import com.smartinventory.repository.TransferRepository;
import com.smartinventory.util.ValidationSupport;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class TransferService {

    private final TransferRepository transferRepository;
    private final ItemService itemService;
    private final BranchOfficeService branchOfficeService;

    public TransferService(TransferRepository transferRepository,
                           ItemService itemService,
                           BranchOfficeService branchOfficeService) {
        this.transferRepository = transferRepository;
        this.itemService = itemService;
        this.branchOfficeService = branchOfficeService;
    }

    public List<TransferResponse> findOpen(String itemName, Integer categoryId, Integer branchOfficeId,
                                           String requestNumber, Date fromDate, Date toDate) {
        return transferRepository.findOpenReturnable(
                        ValidationSupport.blankToNull(itemName),
                        categoryId == null || categoryId <= 0 ? null : categoryId,
                        branchOfficeId == null || branchOfficeId <= 0 ? null : branchOfficeId,
                        ValidationSupport.blankToNull(requestNumber),
                        fromDate,
                        toDate,
                        Category.TYPE_RETURNABLE)
                .stream()
                .map(Mappers::toTransfer)
                .toList();
    }

    @Transactional
    public List<TransferResponse> saveTransfer(TransferRequest request) {
        BranchOffice office = branchOfficeService.getActive(request.getBranchOfficeId());
        List<TransferResponse> saved = new ArrayList<>();
        for (TransferRequest.Line line : request.getLines()) {
            if (line.getQuantity() == null || line.getQuantity() <= 0) {
                continue;
            }
            Item item = itemService.getActive(line.getItemId());
            if (line.getQuantity() > item.getQuantity()) {
                throw ApiException.badRequest("The maximum qty in stock for " + item.getName()
                        + " is " + item.getQuantity());
            }
            item.setQuantity(item.getQuantity() - line.getQuantity());
            item.setLastModifiedDate(new Date());

            Transfer transfer = new Transfer();
            transfer.setStatusFlag(1);
            transfer.setStatus(Transfer.STATUS_NOT_RETURNED);
            transfer.setItem(item);
            transfer.setBranchOffice(office);
            transfer.setQuantity(line.getQuantity());
            transfer.setRate(item.getRate());
            transfer.setRemainingQtyToReturn(line.getQuantity());
            transfer.setTransferRequestNumber(ValidationSupport.blankToNull(request.getRequestNumber()));
            transfer.setTransferDate(request.getTransferDate());
            transfer.setLastModifiedDate(new Date());
            saved.add(Mappers.toTransfer(transferRepository.save(transfer)));
        }
        if (saved.isEmpty()) {
            throw ApiException.badRequest("Please fill the required data");
        }
        return saved;
    }

    public Transfer getActive(Integer id) {
        return transferRepository.findByIdAndStatusFlag(id, 1)
                .orElseThrow(() -> ApiException.notFound("Transfer not found"));
    }
}
