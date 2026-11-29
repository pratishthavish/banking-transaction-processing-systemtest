
package app;

import server.BankingHttpServer;
public class ServerMain {

    public static void main(String[] args) {
        BankingHttpServer httpServer = new BankingHttpServer();
        try {
            httpServer.start();
            Runtime.getRuntime().addShutdownHook(new Thread(httpServer::stop));

        } catch (Exception e) {
            System.err.println("Failed to start Banking HTTP Server.");
            e.printStackTrace();
        }
    }
}
