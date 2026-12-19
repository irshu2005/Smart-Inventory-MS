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
@Table(name = "UnitsString")
public class UnitsString {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Integer id;

    @Column(name = "date_time")
    private Date dateTime;

    @Column(name = "dflag")
    private int statusFlag;

    @Column(name = "unit_value")
    private String value;

    @Column(name = "lastmodifieddate")
    private Date lastModifiedDate;
}
