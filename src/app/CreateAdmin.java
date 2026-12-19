
package app;

import auth.AuthService;
import util.DBConnection;

import java.io.Console;
import java.util.Arrays;
import java.util.Scanner;

public class CreateAdmin {

    public static void main(String[] args) {
        Console console = System.console();
        Scanner scanner = null;
        char[] passwordChars = null;

        try {
            String username;

            if (console != null) {
                username = console.readLine("Enter admin username: ");
                passwordChars = console.readPassword(
                        "Enter admin password (minimum 12 characters): "
                );
            } else {
                scanner = new Scanner(System.in);

                System.out.print("Enter admin username: ");
                username = scanner.nextLine();

                System.out.print("Enter admin password (minimum 12 characters): ");
                passwordChars = scanner.nextLine().toCharArray();
            }

            if (username == null || username.isBlank()) {
                throw new IllegalArgumentException("Username cannot be empty.");
            }

            if (passwordChars == null || passwordChars.length < 12) {
                throw new IllegalArgumentException(
                        "Password must contain at least 12 characters."
                );
            }

            String password = new String(passwordChars);

            new AuthService().registerUser(
                    null,
                    username.trim(),
                    password,
                    "ADMIN"
            );

            System.out.println("Admin account created successfully.");

        } catch (Exception e) {
            System.err.println("Unable to create admin account: " + e.getMessage());

        } finally {
            if (passwordChars != null) {
                Arrays.fill(passwordChars, ' ');
            }

            DBConnection.closePool();
            System.out.println("Database connection pool closed.");
        }
    }
}
