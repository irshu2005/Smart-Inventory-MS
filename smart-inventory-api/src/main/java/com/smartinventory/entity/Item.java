package com.smartinventory.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Date;

@Getter
@Setter
@Entity
@Table(name = "Item")
public class Item {

    public static final int ADD_TYPE_NEW_ENTRY = 1;
    public static final int ADD_TYPE_RETURNED_ENTRY = 2;
    public static final int ACCOUNT_TRANSFERRED_TO_NEW = 22;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "name")
    private String name;

    @Column(name = "rackno")
    private String rackNo;

    @Column(name = "rate")
    private BigDecimal rate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "unitsString_id")
    private UnitsString unitsString;

    @OneToOne(cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @JoinColumn(name = "specification_id")
    private Specification specification;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(name = "partsnumber")
    private String partsNumber;

    @Column(name = "quantity")
    private int quantity;

    @Column(name = "originalquantity")
    private int originalQuantity;

    private int status;

    @Column(name = "serialnumber")
    private String serialNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vendor_id")
    private Vendor vendor;

    @Column(name = "purchasedate")
    private Date purchaseDate;

    @Column(name = "addeddate")
    private Date addedDate;

    @Column(name = "dflag")
    private int statusFlag;

    @Column(name = "lastmodifieddate")
    private Date lastModifiedDate;

    @Column(name = "purchaseorderno")
    private String purchaseOrderNo;

    @Column(name = "addedtype")
    private int addedType;

    @Column(name = "accounttransferstatus")
    private int accountTransferStatus;

    @Column(name = "currentfiscalyear")
    private int currentFiscalYear;
}
