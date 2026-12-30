package com.smartinventory.service;

import com.smartinventory.dto.request.ItemReturnRequest;
import com.smartinventory.entity.Item;
import com.smartinventory.entity.ItemReturn;
import com.smartinventory.entity.Transfer;
import com.smartinventory.exception.ApiException;
import com.smartinventory.repository.ItemRepository;
import com.smartinventory.repository.ItemReturnRepository;
import com.smartinventory.repository.TransferRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

@Service
public class ItemReturnService {

    private final ItemReturnRepository itemReturnRepository;
    private final TransferRepository transferRepository;
    private final ItemRepository itemRepository;
    private final TransferService transferService;

    public ItemReturnService(ItemReturnRepository itemReturnRepository,
                             TransferRepository transferRepository,
                             ItemRepository itemRepository,
                             TransferService transferService) {
        this.itemReturnRepository = itemReturnRepository;
        this.transferRepository = transferRepository;
        this.itemRepository = itemRepository;
        this.transferService = transferService;
    }

    @Transactional
    public void saveReturnedItem(ItemReturnRequest request) {
        boolean savedAny = false;
        for (ItemReturnRequest.Line line : request.getLines()) {
            if (line.getQuantity() == null || line.getQuantity() <= 0 || line.getDamageStatus() == null
                    || line.getDamageStatus() <= 0) {
                continue;
            }
            Transfer transfer = transferService.getActive(line.getTransferId());
            if (line.getQuantity() > transfer.getRemainingQtyToReturn()) {
                throw ApiException.badRequest("The maximum qty remaining to return is "
                        + transfer.getRemainingQtyToReturn());
            }

            ItemReturn itemReturn = new ItemReturn();
            itemReturn.setStatusFlag(1);
            itemReturn.setTransfer(transfer);
            itemReturn.setQuantity(line.getQuantity());
            itemReturn.setReturnNumber(request.getReturnNumber() == null ? null : request.getReturnNumber().trim());
            itemReturn.setAddedDate(new Date());
            itemReturn.setLastModifiedDate(new Date());
            itemReturn.setReturnItemCondition(line.getDamageStatus());

            if (line.getQuantity() == transfer.getRemainingQtyToReturn()) {
                transfer.setStatus(Transfer.STATUS_RETURNED_ALL);
            }
            transfer.setRemainingQtyToReturn(transfer.getRemainingQtyToReturn() - line.getQuantity());
            transfer.setLastModifiedDate(new Date());

            Item item = transfer.getItem();
            if (line.getDamageStatus() == ItemReturn.RETURN_ITEM_CONDITION_GOOD) {
                item.setQuantity(item.getQuantity() + line.getQuantity());
                item.setStatusFlag(1);
                item.setLastModifiedDate(new Date());
                itemRepository.save(item);
            }

            transferRepository.save(transfer);
            itemReturnRepository.save(itemReturn);
            savedAny = true;
        }
        if (!savedAny) {
            throw ApiException.badRequest("Please fill the required data");
        }
    }
}
