package com.example;

import java.sql.Connection;
import java.sql.PreparedStatement;

public class UserRegistration {

    public static void registerUser(
            String name,
            String email,
            String password,
            String department,
            int year) {

        String sql =
                "INSERT INTO users (name, email, password, department, year) " +
                "VALUES (?, ?, ?, ?, ?)";

        try (
            Connection connection = DatabaseConnection.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql)
        ) {

            statement.setString(1, name);
            statement.setString(2, email);
            statement.setString(3, password);
            statement.setString(4, department);
            statement.setInt(5, year);

            statement.executeUpdate();

            System.out.println("User registered successfully!");

        } catch (Exception e) {

            System.out.println("Registration failed.");
            e.printStackTrace();
        }
    }
}