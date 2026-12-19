package com.smartinventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Date;

@Getter
@Setter
@Entity
@Table(name = "Transfer")
public class Transfer {

    public static final int STATUS_RETURNED_ALL = 2;
    public static final int STATUS_NOT_RETURNED = 1;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branchOffice_id")
    private BranchOffice branchOffice;

    @Column(name = "transferdate")
    private Date transferDate;

    @Column(name = "dflag")
    private int statusFlag;

    @Column(name = "lastmodifieddate")
    private Date lastModifiedDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "item_id")
    private Item item;

    @Column(name = "quantity")
    private int quantity;

    @Column(name = "remainingqtytoreturn")
    private int remainingQtyToReturn;

    private int status;

    @Column(name = "rate")
    private BigDecimal rate;

    @Column(name = "delivereddate")
    private Date deliveredDate;

    private String transferRequestNumber;

    @Column(name = "receiveStatus")
    private int receiveStatus;
}
