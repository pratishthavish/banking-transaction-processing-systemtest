
package app;

import auth.AuthService;
import java.io.Console;
import java.util.Scanner;

public class CreateAdmin {
    public static void main(String[] args) {
        Console console = System.console();

        try {
            String username;
            String password;

            if (console != null) {
                username = console.readLine("Enter admin username: ");
                char[] passwordChars = console.readPassword("Enter admin password (minimum 12 characters): ");
                password = new String(passwordChars);
                java.util.Arrays.fill(passwordChars, ' ');
            } else {
                Scanner scanner = new Scanner(System.in);
                System.out.print("Enter admin username: ");
                username = scanner.nextLine();
                System.out.print("Enter admin password (minimum 12 characters): ");
                password = scanner.nextLine();
            }

            new AuthService().registerUser(
                    null,
                    username,
                    password,
                    "ADMIN"
            );

            System.out.println("Admin account created successfully.");

        } catch (Exception e) {
            System.err.println("Unable to create admin account: " + e.getMessage());
        }
    }
}
