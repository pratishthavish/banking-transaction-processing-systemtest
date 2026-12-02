
package service;

import domain.Account;
import domain.Transaction;
import dto.AccountSummary;
import dto.TransactionResponse;
import dto.FailureReasonSummary;

import java.util.List;

public interface BankService {
    String openAccount(String name, String email, String accountType);
    List<Account> listAccounts();
    List<AccountSummary> getAccountSummaries();
    List<TransactionResponse> getTransactionResponses(String account);
    List<FailureReasonSummary> getFailedTransactionSummary();
    void deposit(String accountNumber, Double amount, String note, String idempotencyKey);
    void withdraw(String accountNumber, Double amount, String withdrawal, String idempotencyKey);
    void transfer(String from, String to, Double amount, String transfer, String idempotencyKey);
    List<Transaction> getStatement(String account);
    List<Account> searchAccountByCustomerName(String q);
}
