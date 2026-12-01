package dto;

public class AccountSummary {
    private String customerName;
    private String email;
    private String accountNo;
    private String accountType;
    private double balance;
    private String status;

    public AccountSummary(String customerName, String email, String accountNo, String accountType, double balance, String status) {
        this.customerName = customerName;
        this.email = email;
        this.accountNo = accountNo;
        this.accountType = accountType;
        this.balance = balance;
        this.status = status;
    }

    public String getCustomerName() { return customerName; }
    public String getEmail() { return email; }
    public String getAccountNo() { return accountNo; }
    public String getAccountType() { return accountType; }
    public double getBalance() { return balance; }
    public String getStatus() { return status; }
}
