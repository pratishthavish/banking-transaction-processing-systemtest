
package dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TransactionResponse {
    private String id;
    private String accountNumber;
    private String sourceAccountNumber;
    private String destinationAccountNumber;
    private BigDecimal amount;
    private LocalDateTime timestamp;
    private String note;
    private String type;
    private String status;

    public TransactionResponse(String id, String accountNumber, String sourceAccountNumber, String destinationAccountNumber, BigDecimal amount, LocalDateTime timestamp, String note, String type, String status) {
        this.id = id;
        this.accountNumber = accountNumber;
        this.sourceAccountNumber = sourceAccountNumber;
        this.destinationAccountNumber = destinationAccountNumber;
        this.amount = amount;
        this.timestamp = timestamp;
        this.note = note;
        this.type = type;
        this.status = status;
    }

    public String getId() { return id; }
    public String getAccountNumber() { return accountNumber; }
    public String getSourceAccountNumber() { return sourceAccountNumber; }
    public String getDestinationAccountNumber() { return destinationAccountNumber; }
    public BigDecimal getAmount() { return amount; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getNote() { return note; }
    public String getType() { return type; }
    public String getStatus() { return status; }
}
