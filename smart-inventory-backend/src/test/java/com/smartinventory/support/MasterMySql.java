package com.smartinventory.support;

import org.testcontainers.mysql.MySQLContainer;

public final class MasterMySql {

    public static final MySQLContainer MYSQL = new MySQLContainer("mysql:8");

    static {
        MYSQL.start();
    }

    private MasterMySql() {
    }
}
