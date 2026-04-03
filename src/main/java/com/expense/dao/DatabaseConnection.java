package com.expense.dao;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {
    private static final String URL = "jdbc:postgresql://YOUR_DATABASE_URL:6543/postgres?sslmode=require&prepareThreshold=0";
    private static final String USER = "YOUR_DATABASE_USER";
    private static final String PASS = "YOUR_DATABASE_PASSWORD";

    static {
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            e.printStackTrace();
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }
}