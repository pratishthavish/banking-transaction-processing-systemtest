
package domain;

import java.math.BigDecimal;

public class Account {
    private String accountNo;
    private String customerId;
    private BigDecimal balance;
    private String accountType;
    private String status;

    public Account(String accountNo, String customerId, BigDecimal balance, String accountType) {
        this(accountNo, customerId, balance, accountType, "ACTIVE");
    }

    public Account(String accountNo, String customerId, BigDecimal balance, String accountType, String status) {
        this.accountNo = accountNo;
        this.customerId = customerId;
        this.balance = balance;
        this.accountType = accountType;
        this.status = status;
    }

    public Account(String accountNo, String customerId, double balance, String accountType) {
        this(accountNo, customerId, BigDecimal.valueOf(balance), accountType);
    }

    public Account(String accountNo, String customerId, double balance, String accountType, String status) {
        this(accountNo, customerId, BigDecimal.valueOf(balance), accountType, status);
    }

    public String getAccountNo() {
        return accountNo;
    }

    public void setAccountNo(String accountNo) {
        this.accountNo = accountNo;
    }

    public String getCustomerId() {
        return customerId;
    }

    public void setCustomerId(String customerId) {
        this.customerId = customerId;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public String getAccountType() {
        return accountType;
    }

    public void setAccountType(String accountType) {

        this.accountType = accountType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {

        this.status = status;
    }
}
