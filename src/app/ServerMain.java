
package app;

import auth.CustomerPinService;
import server.BankingHttpServer;
import service.BankService;
import service.impl.BankServiceImpl;
import util.DBConnection;

public class ServerMain {

    public static void main(String[] args) {
        BankService bankService = new BankServiceImpl();
        BankingHttpServer httpServer = new BankingHttpServer(bankService);

        try {
            configureDemoPin("AC000001", "RAHUL_INITIAL_PIN");
            configureDemoPin("AC000002", "PRIYA_INITIAL_PIN");

            httpServer.start();

            Runtime.getRuntime().addShutdownHook(
                    new Thread(httpServer::stop, "banking-server-shutdown")
            );

        } catch (Exception e) {
            System.err.println("Failed to start Banking HTTP Server.");
            e.printStackTrace();
            DBConnection.closePool();
        }
    }

    private static void configureDemoPin(
            String accountNumber,
            String environmentVariable
    ) throws Exception {

        String pin = System.getenv(environmentVariable);

        if (pin == null || pin.isBlank()) {
            System.out.println(
                    "PIN setup skipped for " + accountNumber
                            + ". Environment variable "
                            + environmentVariable + " is missing."
            );
            return;
        }

        if (!pin.matches("[0-9]{4}")) {
            throw new IllegalArgumentException(
                    "Initial PIN must contain exactly 4 digits for " + accountNumber
            );
        }

        CustomerPinService pinService = new CustomerPinService();

        try {
            pinService.setPin(accountNumber, pin);

            System.out.println(
                    "Initial PIN configured for " + accountNumber
            );

        } catch (IllegalStateException e) {
            if ("PIN has already been configured".equals(e.getMessage())) {
                System.out.println(
                        "PIN already configured for " + accountNumber
                );
            } else {
                throw e;
            }
        }
    }
}
