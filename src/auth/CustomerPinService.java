package auth;

import java.sql.SQLException;
import domain.Account;
import repository.AccountRepository;
public class CustomerPinService {
    private final AccountRepository accountRepository = new AccountRepository();
    private final CustomerPinRepository pinRepository;

    public CustomerPinService() {
        this.pinRepository = new CustomerPinRepository();
    }

    private void validatePin(String pin) {
        if (pin == null || !pin.matches("[0-9]{4}")) {
            throw new IllegalArgumentException("PIN must contain exactly 4 digits");
        }
    }

    public void setPin(String accountNumber, String pin) throws SQLException {
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new IllegalArgumentException("Account number is required");
        }
        validatePin(pin);
        validateActiveAccount(accountNumber);
        if (pinRepository.hasPin(accountNumber)) {
            throw new IllegalStateException("PIN has already been configured");
        }
        String pinHash = PasswordUtil.hashPassword(pin);
        pinRepository.savePin(accountNumber, pinHash);
    }

    public boolean verifyPin(String accountNumber, String pin) throws SQLException {
        if (accountNumber == null || accountNumber.isBlank()) {
            throw new IllegalArgumentException("Account number is required");
        }
        validatePin(pin);
        validateActiveAccount(accountNumber);
        if (pinRepository.isLocked(accountNumber)) {
            throw new IllegalStateException("Too many incorrect attempts. Try again after 15 minutes.");
        }
        String storedHash = pinRepository.getPinHash(accountNumber);
        if (storedHash == null) {
            throw new IllegalStateException("PIN has not been configured for this account");
        }
        if (PasswordUtil.verifyPassword(pin, storedHash)) {
            pinRepository.resetFailedAttempts(accountNumber);
            return true;
        }
        pinRepository.incrementFailedAttempts(accountNumber);
        throw new IllegalArgumentException("Invalid account number or PIN");
    }

    private Account validateActiveAccount(String accountNumber) {
        Account account = accountRepository.findByNumber(accountNumber).orElseThrow(() -> new IllegalArgumentException("Invalid account number"
        ));
        if (!"ACTIVE".equalsIgnoreCase(account.getStatus())) {
            throw new IllegalStateException("This account is not active");
        }
        return account;
    }
}
