package com.example;

import java.sql.Connection;
import java.sql.DriverManager;

public class DatabaseConnection {

    private static final String URL = System.getenv("DB_URL");

    private static final String USERNAME = System.getenv("DB_USER");

    private static final String PASSWORD = System.getenv("DB_PASSWORD");

    public static Connection getConnection() {

        try {

            return DriverManager.getConnection(
                    URL,
                    USERNAME,
                    PASSWORD
            );

        } catch (Exception e) {

            System.out.println("Database connection failed.");
            e.printStackTrace();

            return null;
        }
    }
}