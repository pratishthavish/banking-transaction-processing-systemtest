package app;

import server.BankingHttpServer;
import service.BankService;
import service.impl.BankServiceImpl;

public class ServerMain {
    public static void main(String[] args) {
        BankService bankService = new BankServiceImpl();
        BankingHttpServer httpServer = new BankingHttpServer(bankService);
        try {
            httpServer.start();
            Runtime.getRuntime().addShutdownHook(new Thread(httpServer::stop));
        } catch (Exception e) {
            System.err.println("Failed to start Banking HTTP Server.");
            e.printStackTrace();
        }
    }
}