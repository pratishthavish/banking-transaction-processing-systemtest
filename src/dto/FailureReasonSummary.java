package dto;

public class FailureReasonSummary {
    private final String reason;
    private final long count;

    public FailureReasonSummary(String reason, long count) {
        this.reason = reason;
        this.count = count;
    }

    public String getReason() {
        return reason;
    }

    public long getCount() {
        return count;
    }
}
