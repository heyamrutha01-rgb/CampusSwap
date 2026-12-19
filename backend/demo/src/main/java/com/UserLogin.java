package com.example;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class UserLogin {

    public static boolean loginUser(String email, String password) {

        String sql =
                "SELECT user_id, name FROM users " +
                "WHERE email = ? AND password = ?";

        try (
            Connection connection = DatabaseConnection.getConnection();
            PreparedStatement statement =
                    connection.prepareStatement(sql)
        ) {

            statement.setString(1, email);
            statement.setString(2, password);

            ResultSet result = statement.executeQuery();

            if (result.next()) {

                System.out.println(
                        "Login successful! Welcome, "
                        + result.getString("name")
                );

                result.close();
                return true;

            } else {

                System.out.println("Invalid email or password.");

                result.close();
                return false;
            }

        } catch (Exception e) {

            System.out.println("Login failed.");
            e.printStackTrace();
            return false;
        }
    }
}