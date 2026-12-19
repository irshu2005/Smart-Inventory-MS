package com.smartinventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.Date;

@Getter
@Setter
@Entity
@Table(name = "Specification")
public class Specification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "specification1")
    private String specification1;

    @Column(name = "specification2")
    private String specification2;

    @Column(name = "specification3")
    private String specification3;

    @Column(name = "specification4")
    private String specification4;

    @Column(name = "specification5")
    private String specification5;

    @Column(name = "specification6")
    private String specification6;

    @Column(name = "specification7")
    private String specification7;

    @Column(name = "specification8")
    private String specification8;

    @Column(name = "specification9")
    private String specification9;

    @Column(name = "specification10")
    private String specification10;

    @Column(name = "dflag")
    private int statusFlag;

    @Column(name = "lastmodifieddate")
    private Date lastModifiedDate;

    @Column(name = "activestatus")
    private int activeStatus;
}
