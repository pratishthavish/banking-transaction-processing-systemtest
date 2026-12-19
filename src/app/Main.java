
package app;

import service.BankService;
import service.impl.BankServiceImpl;
import util.DBConnection;

import java.math.BigDecimal;
import java.util.Scanner;
import java.util.UUID;

public class Main {

    public static void main(String[] args) {
        BankService bankService = new BankServiceImpl();

        try (Scanner scanner = new Scanner(System.in)) {
            System.out.println("Welcome to NG Bank");

            boolean running = true;

            while (running) {
                System.out.println("""
                        ===== NG BANK MENU =====
                        1. Create Account
                        2. Deposit
                        3. Withdraw
                        4. Transfer
                        5. Account Statement
                        6. List Accounts
                        7. Search Accounts by Customer Name
                        0. Exit
                        """);

                System.out.print("Enter your choice: ");
                String choice = scanner.nextLine().trim();

                try {
                    switch (choice) {
                        case "1" -> openAccount(scanner, bankService);
                        case "2" -> deposit(scanner, bankService);
                        case "3" -> withdraw(scanner, bankService);
                        case "4" -> transfer(scanner, bankService);
                        case "5" -> statement(scanner, bankService);
                        case "6" -> listAccounts(bankService);
                        case "7" -> searchAccounts(scanner, bankService);
                        case "0" -> {
                            running = false;
                            System.out.println("Thank you for using NG Bank!");
                        }
                        default -> System.out.println("Invalid choice. Please try again.");
                    }
                } catch (NumberFormatException e) {
                    System.out.println("Invalid amount. Please enter a valid number.");
                } catch (RuntimeException e) {
                    System.out.println("Operation failed: " + e.getMessage());
                }
            }
        } finally {
            DBConnection.closePool();
            System.out.println("Database connection pool closed.");
        }
    }

    private static void openAccount(Scanner scanner, BankService bankService) {
        System.out.print("Customer Name: ");
        String name = scanner.nextLine().trim();

        System.out.print("Customer Email: ");
        String email = scanner.nextLine().trim();

        System.out.print("Account Type (Savings/Current): ");
        String type = scanner.nextLine().trim();

        System.out.print("Initial Deposit (blank for 0): ");
        String amountInput = scanner.nextLine().trim();

        BigDecimal initialAmount = amountInput.isBlank()
                ? BigDecimal.ZERO
                : new BigDecimal(amountInput);

        if (initialAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Initial deposit cannot be negative.");
        }

        String accountNumber = bankService.openAccount(name, email, type);

        if (initialAmount.compareTo(BigDecimal.ZERO) > 0) {
            bankService.deposit(
                    accountNumber,
                    initialAmount,
                    "Initial Deposit",
                    UUID.randomUUID().toString()
            );
        }

        System.out.println("Account opened successfully!");
        System.out.println("Account Number: " + accountNumber);
    }

    private static void deposit(Scanner scanner, BankService bankService) {
        System.out.print("Account Number: ");
        String accountNumber = scanner.nextLine().trim();

        System.out.print("Amount: ");
        BigDecimal amount = new BigDecimal(scanner.nextLine().trim());

        bankService.deposit(
                accountNumber,
                amount,
                "Deposit",
                UUID.randomUUID().toString()
        );

        System.out.println("Deposit completed successfully.");
    }

    private static void withdraw(Scanner scanner, BankService bankService) {
        System.out.print("Account Number: ");
        String accountNumber = scanner.nextLine().trim();

        System.out.print("Amount: ");
        BigDecimal amount = new BigDecimal(scanner.nextLine().trim());

        bankService.withdraw(
                accountNumber,
                amount,
                "Withdrawal",
                UUID.randomUUID().toString()
        );

        System.out.println("Withdrawal completed successfully.");
    }

    private static void transfer(Scanner scanner, BankService bankService) {
        System.out.print("Source Account Number: ");
        String sourceAccount = scanner.nextLine().trim();

        System.out.print("Destination Account Number: ");
        String destinationAccount = scanner.nextLine().trim();

        System.out.print("Amount: ");
        BigDecimal amount = new BigDecimal(scanner.nextLine().trim());

        bankService.transfer(
                sourceAccount,
                destinationAccount,
                amount,
                "Transfer",
                UUID.randomUUID().toString()
        );

        System.out.println("Transfer completed successfully.");
    }

    private static void statement(Scanner scanner, BankService bankService) {
        System.out.print("Account Number: ");
        String accountNumber = scanner.nextLine().trim();

        var transactions = bankService.getStatement(accountNumber);

        if (transactions.isEmpty()) {
            System.out.println("No transactions found.");
            return;
        }

        System.out.println("\n------ ACCOUNT STATEMENT ------");

        transactions.forEach(transaction ->
                System.out.println(
                        transaction.getTimestamp() + " | "
                                + transaction.getType() + " | "
                                + transaction.getAmount() + " | "
                                + transaction.getNote()
                )
        );
    }

    private static void listAccounts(BankService bankService) {
        var accounts = bankService.listAccounts();

        if (accounts.isEmpty()) {
            System.out.println("No accounts found.");
            return;
        }

        System.out.println("\n------ ACCOUNT LIST ------");

        accounts.forEach(account ->
                System.out.println(
                        account.getAccountNo() + " | "
                                + account.getAccountType() + " | "
                                + account.getBalance()
                )
        );
    }

    private static void searchAccounts(Scanner scanner, BankService bankService) {
        System.out.print("Customer Name Contains: ");
        String query = scanner.nextLine().trim();

        var accounts = bankService.searchAccountByCustomerName(query);

        if (accounts.isEmpty()) {
            System.out.println("No matching accounts found.");
            return;
        }

        System.out.println("\n------ SEARCH RESULTS ------");

        accounts.forEach(account ->
                System.out.println(
                        account.getAccountNo() + " | "
                                + account.getAccountType() + " | "
                                + account.getBalance()
                )
        );
    }
}
