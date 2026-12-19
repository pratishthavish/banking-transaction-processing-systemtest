package exceptions;

public class InsufficientBalanceException extends InsufficientFundException {
    public InsufficientBalanceException(String message) {
        super(message);
    }
}