package server;

import com.sun.net.httpserver.HttpServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import service.BankService;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BankingHttpServer {
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private HttpServer server;
    private ExecutorService executor;
    private final BankService bankService;

    public BankingHttpServer(BankService bankService) {
        this.bankService = bankService;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 8080), 0);
        executor = Executors.newFixedThreadPool(10);
        server.setExecutor(executor);

        server.createContext("/api/accounts", exchange -> {
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.getResponseHeaders().set("Allow", "GET");
                exchange.sendResponseHeaders(405, -1);
                exchange.close();
                return;
            }
            try {
                String response = objectMapper.writeValueAsString(bankService.getAccountSummaries());
                byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.sendResponseHeaders(200, responseBytes.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(responseBytes);
                }
            } catch (Exception e) {
                e.printStackTrace();
                byte[] errorBytes = "{\"error\":\"Unable to retrieve accounts\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(500, errorBytes.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(errorBytes);
                }
            }
        });

        server.createContext("/api/accounts/", exchange -> {
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.getResponseHeaders().set("Allow", "GET");
                exchange.sendResponseHeaders(405, -1);
                exchange.close();
                return;
            }
            String path = exchange.getRequestURI().getPath();
            String prefix = "/api/accounts/";
            String suffix = "/transactions";
            if (!path.startsWith(prefix) || !path.endsWith(suffix)) {
                exchange.sendResponseHeaders(404, -1);
                exchange.close();
                return;
            }
            String accountNumber = path.substring(prefix.length(), path.length() - suffix.length());
            if (accountNumber.isBlank() || accountNumber.contains("/")) {
                exchange.sendResponseHeaders(400, -1);
                exchange.close();
                return;
            }
            try {
                String response = objectMapper.writeValueAsString(bankService.getTransactionResponses(accountNumber));
                byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.sendResponseHeaders(200, responseBytes.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(responseBytes);
                }
            } catch (Exception e) {
                e.printStackTrace();
                byte[] errorBytes = "{\"error\":\"Unable to retrieve transactions\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(500, errorBytes.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(errorBytes);
                }
            }
        });

        server.createContext("/api/reports/failed-transactions", exchange -> {
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.getResponseHeaders().set("Allow", "GET");
                exchange.sendResponseHeaders(405, -1);
                exchange.close();
                return;
            }

            try {
                String response = objectMapper.writeValueAsString(
                        bankService.getFailedTransactionSummary()
                );
                byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);

                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.sendResponseHeaders(200, responseBytes.length);

                try (var output = exchange.getResponseBody()) {
                    output.write(responseBytes);
                }
            } catch (Exception e) {
                e.printStackTrace();
                byte[] errorBytes = "{\"error\":\"Unable to retrieve failed transaction report\"}"
                        .getBytes(StandardCharsets.UTF_8);

                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(500, errorBytes.length);

                try (var output = exchange.getResponseBody()) {
                    output.write(errorBytes);
                }
            }
        });

        server.createContext("/api/health", exchange -> {
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.sendResponseHeaders(405, -1);
                exchange.close();
                return;
            }
            String response = """
                    {"status":"UP","message":"Banking API is running"}
                    """;
            byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.sendResponseHeaders(200, responseBytes.length);
            try (var output = exchange.getResponseBody()) {
                output.write(responseBytes);
            }
        });

        server.createContext("/", exchange -> {
            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.sendResponseHeaders(405, -1);
                exchange.close();
                return;
            }
            String requestPath = exchange.getRequestURI().getPath();
            if (requestPath.equals("/")) {
                requestPath = "/index.html";
            }
            if (requestPath.contains("\\") || requestPath.contains("..")) {
                exchange.sendResponseHeaders(400, -1);
                exchange.close();
                return;
            }
            String resourcePath = "static" + requestPath;
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
                if (input == null) {
                    String response = "404 - File Not Found";
                    byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(404, bytes.length);
                    try (var output = exchange.getResponseBody()) {
                        output.write(bytes);
                    }
                    return;
                }
                byte[] fileBytes = input.readAllBytes();
                exchange.getResponseHeaders().set("Content-Type", getContentType(requestPath));
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                exchange.sendResponseHeaders(200, fileBytes.length);
                try (var output = exchange.getResponseBody()) {
                    output.write(fileBytes);
                }
            }
        });

        server.start();
        System.out.println("NG Bank HTTP Server Started");
        System.out.println("URL: http://localhost:8080");
        System.out.println("Health: http://localhost:8080/api/health");
        System.out.println("Accounts: http://localhost:8080/api/accounts");
    }

    private String getContentType(String path) {
        if (path.endsWith(".html")) return "text/html; charset=UTF-8";
        if (path.endsWith(".css")) return "text/css; charset=UTF-8";
        if (path.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (path.endsWith(".json")) return "application/json; charset=UTF-8";
        if (path.endsWith(".png")) return "image/png";
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) return "image/jpeg";
        if (path.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            System.out.println("Banking HTTP Server stopped.");
        }
        if (executor != null) {
            executor.shutdown();
        }
    }
}
