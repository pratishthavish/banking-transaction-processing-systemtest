package exceptions;

public class DuplicateTransactionException extends InvalidTransactionException {
    public DuplicateTransactionException(String message) {
        super(message);
    }
}