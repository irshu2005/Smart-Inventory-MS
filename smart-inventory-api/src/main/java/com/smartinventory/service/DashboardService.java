package com.smartinventory.service;

import com.smartinventory.dto.response.DashboardResponse;
import com.smartinventory.repository.BranchOfficeRepository;
import com.smartinventory.repository.CategoryRepository;
import com.smartinventory.repository.ItemRepository;
import com.smartinventory.repository.TransferRepository;
import com.smartinventory.repository.VendorRepository;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {

    private final ItemRepository itemRepository;
    private final CategoryRepository categoryRepository;
    private final VendorRepository vendorRepository;
    private final BranchOfficeRepository branchOfficeRepository;
    private final TransferRepository transferRepository;

    public DashboardService(ItemRepository itemRepository,
                            CategoryRepository categoryRepository,
                            VendorRepository vendorRepository,
                            BranchOfficeRepository branchOfficeRepository,
                            TransferRepository transferRepository) {
        this.itemRepository = itemRepository;
        this.categoryRepository = categoryRepository;
        this.vendorRepository = vendorRepository;
        this.branchOfficeRepository = branchOfficeRepository;
        this.transferRepository = transferRepository;
    }

    public DashboardResponse load(String username) {
        return DashboardResponse.builder()
                .username(username)
                .activeItems(itemRepository.countByStatusFlag(1))
                .categories(categoryRepository.findByStatusFlagOrderByIdDesc(1).size())
                .vendors(vendorRepository.findByStatusFlagOrderByIdDesc(1).size())
                .branchOffices(branchOfficeRepository.findByStatusFlagOrderByIdDesc(1).size())
                .openTransfers(transferRepository.countByStatusFlagAndRemainingQtyToReturnGreaterThan(1, 0))
                .build();
    }
}
