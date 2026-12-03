
package server;

import auth.CustomerPinService;
import auth.CustomerSessionManager;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import service.BankService;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BankingHttpServer {
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private HttpServer server;
    private ExecutorService executor;
    private final BankService bankService;
    private final CustomerPinService customerPinService = new CustomerPinService();
    private final CustomerSessionManager customerSessionManager = new CustomerSessionManager();

    private record CustomerLoginRequest(String accountNumber, String pin) {}

    public BankingHttpServer(BankService bankService) {
        this.bankService = bankService;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 8080), 0);
        executor = Executors.newFixedThreadPool(10);
        server.setExecutor(executor);

        // CUSTOMER LOGIN
        server.createContext("/api/customer/login", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("POST")) {
                    exchange.getResponseHeaders().set("Allow", "POST");
                    sendJson(exchange, 405, Map.of(
                            "success", false,
                            "message", "Method not allowed"
                    ));
                    return;
                }

                CustomerLoginRequest request = objectMapper.readValue(
                        exchange.getRequestBody(),
                        CustomerLoginRequest.class
                );

                if (request == null || request.accountNumber() == null
                        || request.accountNumber().isBlank()
                        || request.pin() == null
                        || !request.pin().matches("[0-9]{4}")) {
                    sendJson(exchange, 400, Map.of(
                            "success", false,
                            "message", "Please provide a valid account number and 4-digit PIN"
                    ));
                    return;
                }

                String accountNumber = request.accountNumber().trim();

                customerPinService.verifyPin(accountNumber, request.pin());

                String sessionToken = customerSessionManager.createSession(accountNumber);

                exchange.getResponseHeaders().add(
                        "Set-Cookie",
                        "NG_CUSTOMER_SESSION=" + sessionToken
                                + "; Path=/api/customer; HttpOnly; SameSite=Strict; Max-Age=1800"
                );

                sendJson(exchange, 200, Map.of(
                        "success", true,
                        "message", "Login successful"
                ));

            } catch (IllegalArgumentException e) {
                sendJson(exchange, 401, Map.of(
                        "success", false,
                        "message", "Invalid account number or PIN"
                ));
            } catch (IllegalStateException e) {
                String message = e.getMessage() == null ? "" : e.getMessage();

                if (message.startsWith("Too many incorrect attempts")) {
                    sendJson(exchange, 423, Map.of(
                            "success", false,
                            "message", message
                    ));
                } else if (message.contains("PIN has not been configured")) {
                    sendJson(exchange, 409, Map.of(
                            "success", false,
                            "message", "PIN has not been configured for this account"
                    ));
                } else if (message.contains("not active")) {
                    sendJson(exchange, 403, Map.of(
                            "success", false,
                            "message", "This account is not active"
                    ));
                } else {
                    sendJson(exchange, 400, Map.of(
                            "success", false,
                            "message", "Unable to verify PIN"
                    ));
                }
            } catch (Exception e) {
                System.err.println("Customer login error: " + e.getMessage());
                sendJson(exchange, 500, Map.of(
                        "success", false,
                        "message", "Unable to process login request"
                ));
            } finally {
                exchange.close();
            }
        });

        // CHECK CUSTOMER SESSION
        server.createContext("/api/customer/session", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of(
                            "success", false,
                            "message", "Method not allowed"
                    ));
                    return;
                }

                String accountNumber = getAuthenticatedCustomer(exchange);

                if (accountNumber == null) {
                    sendJson(exchange, 401, Map.of(
                            "success", false,
                            "authenticated", false,
                            "message", "Session expired or invalid"
                    ));
                    return;
                }

                sendJson(exchange, 200, Map.of(
                        "success", true,
                        "authenticated", true,
                        "accountNumber", accountNumber
                ));
            } catch (Exception e) {
                System.err.println("Session verification error: " + e.getMessage());
                sendJson(exchange, 500, Map.of(
                        "success", false,
                        "message", "Unable to verify session"
                ));
            } finally {
                exchange.close();
            }
        });

        // CUSTOMER LOGOUT
        server.createContext("/api/customer/logout", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("POST")) {
                    exchange.getResponseHeaders().set("Allow", "POST");
                    sendJson(exchange, 405, Map.of(
                            "success", false,
                            "message", "Method not allowed"
                    ));
                    return;
                }

                customerSessionManager.invalidateSession(getSessionToken(exchange));

                exchange.getResponseHeaders().add(
                        "Set-Cookie",
                        "NG_CUSTOMER_SESSION=; Path=/api/customer; HttpOnly; SameSite=Strict; Max-Age=0"
                );

                sendJson(exchange, 200, Map.of(
                        "success", true,
                        "message", "Logged out successfully"
                ));
            } catch (Exception e) {
                System.err.println("Customer logout error: " + e.getMessage());
                sendJson(exchange, 500, Map.of(
                        "success", false,
                        "message", "Unable to process logout"
                ));
            } finally {
                exchange.close();
            }
        });

        // ADMIN ACCOUNT LIST
        server.createContext("/api/accounts", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of(
                            "error", "Method not allowed"
                    ));
                    return;
                }

                sendJson(exchange, 200, bankService.getAccountSummaries());

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "error", "Unable to retrieve accounts"
                ));
            } finally {
                exchange.close();
            }
        });

        // ACCOUNT TRANSACTION HISTORY
        server.createContext("/api/accounts/", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of(
                            "error", "Method not allowed"
                    ));
                    return;
                }

                String path = exchange.getRequestURI().getPath();
                String prefix = "/api/accounts/";
                String suffix = "/transactions";

                if (!path.startsWith(prefix) || !path.endsWith(suffix)) {
                    sendJson(exchange, 404, Map.of("error", "Not found"));
                    return;
                }

                String accountNumber = path.substring(
                        prefix.length(),
                        path.length() - suffix.length()
                );

                if (accountNumber.isBlank() || accountNumber.contains("/")) {
                    sendJson(exchange, 400, Map.of("error", "Invalid account number"));
                    return;
                }

                sendJson(exchange, 200,
                        bankService.getTransactionResponses(accountNumber));

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "error", "Unable to retrieve transactions"
                ));
            } finally {
                exchange.close();
            }
        });

        // FAILED TRANSACTION REPORT
        server.createContext("/api/reports/failed-transactions", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of(
                            "error", "Method not allowed"
                    ));
                    return;
                }

                sendJson(exchange, 200,
                        bankService.getFailedTransactionSummary());

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "error", "Unable to retrieve failed transaction report"
                ));
            } finally {
                exchange.close();
            }
        });

        // HEALTH CHECK
        server.createContext("/api/health", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of(
                            "error", "Method not allowed"
                    ));
                    return;
                }

                sendJson(exchange, 200, Map.of(
                        "status", "UP",
                        "message", "Banking API is running"
                ));
            } finally {
                exchange.close();
            }
        });

        // STATIC FILE HANDLER
        server.createContext("/", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.sendResponseHeaders(405, -1);
                    return;
                }

                String requestPath = exchange.getRequestURI().getPath();

                if (requestPath.equals("/")) {
                    requestPath = "/index.html";
                }

                if (requestPath.contains("\\") || requestPath.contains("..")) {
                    exchange.sendResponseHeaders(400, -1);
                    return;
                }

                String resourcePath = "static" + requestPath;

                try (InputStream input = getClass().getClassLoader()
                        .getResourceAsStream(resourcePath)) {

                    if (input == null) {
                        byte[] bytes = "404 - File Not Found"
                                .getBytes(StandardCharsets.UTF_8);

                        exchange.sendResponseHeaders(404, bytes.length);

                        try (var output = exchange.getResponseBody()) {
                            output.write(bytes);
                        }
                        return;
                    }

                    byte[] fileBytes = input.readAllBytes();

                    exchange.getResponseHeaders().set(
                            "Content-Type",
                            getContentType(requestPath)
                    );
                    exchange.getResponseHeaders().set(
                            "X-Content-Type-Options",
                            "nosniff"
                    );
                    exchange.getResponseHeaders().set(
                            "Cache-Control",
                            "no-store"
                    );

                    exchange.sendResponseHeaders(200, fileBytes.length);

                    try (var output = exchange.getResponseBody()) {
                        output.write(fileBytes);
                    }
                }
            } catch (Exception e) {
                System.err.println("Static file error: " + e.getMessage());
                if (exchange.getResponseCode() == -1) {
                    exchange.sendResponseHeaders(500, -1);
                }
            } finally {
                exchange.close();
            }
        });

        server.start();

        System.out.println("NG Bank HTTP Server Started");
        System.out.println("URL: http://localhost:8080");
        System.out.println("Health: http://localhost:8080/api/health");
        System.out.println("Accounts: http://localhost:8080/api/accounts");
    }

    // READ SESSION COOKIE
    private String getSessionToken(HttpExchange exchange) {
        String cookieHeader = exchange.getRequestHeaders().getFirst("Cookie");

        if (cookieHeader == null) {
            return null;
        }

        for (String cookie : cookieHeader.split(";")) {
            String[] parts = cookie.trim().split("=", 2);

            if (parts.length == 2
                    && parts[0].equals("NG_CUSTOMER_SESSION")) {
                return parts[1];
            }
        }

        return null;
    }

    // GET AUTHENTICATED CUSTOMER
    private String getAuthenticatedCustomer(HttpExchange exchange) {
        return customerSessionManager.getAccountNumber(
                getSessionToken(exchange)
        );
    }

    // SEND JSON RESPONSE
    private void sendJson(HttpExchange exchange, int status, Object data)
            throws IOException {

        byte[] responseBytes = objectMapper.writeValueAsBytes(data);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=UTF-8"
        );
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");

        exchange.sendResponseHeaders(status, responseBytes.length);

        try (var output = exchange.getResponseBody()) {
            output.write(responseBytes);
        }
    }

    // CONTENT TYPE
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
