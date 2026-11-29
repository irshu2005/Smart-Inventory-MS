package com.smartinventory.master.web;

public record VendorResponse(long id, String name, String address, String phone, boolean active) {
}
