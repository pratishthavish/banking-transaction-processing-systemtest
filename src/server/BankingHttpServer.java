package server;

import auth.AdminSessionManager;
import auth.AuthService;
import auth.CustomerPinService;
import auth.CustomerSessionManager;
import auth.UserCredentials;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import exceptions.AccountNotFoundException;
import exceptions.InsufficientFundException;
import exceptions.ValidationException;
import service.AdminDashboardService;
import service.AdminReportsService;
import service.BankService;
import util.DBConnection;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import domain.Account;
import repository.AccountRepository;

public class BankingHttpServer {
    private final AccountRepository accountRepository = new AccountRepository();
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private HttpServer server;
    private ExecutorService executor;

    private final BankService bankService;
    private final AuthService authService = new AuthService();
    private final AdminSessionManager adminSessionManager = new AdminSessionManager();
    private final CustomerPinService customerPinService = new CustomerPinService();
    private final CustomerSessionManager customerSessionManager = new CustomerSessionManager();
    private final AdminDashboardService adminDashboardService = new AdminDashboardService();
    private final AdminReportsService adminReportsService = new AdminReportsService();

    private record CustomerLoginRequest(String accountNumber, String pin) {}
    private record AdminLoginRequest(String username, String password) {}

    private record CustomerTransactionRequest(
            BigDecimal amount,
            String note,
            String idempotencyKey,
            String destinationAccount
    ) {}

    public BankingHttpServer(BankService bankService) {
        this.bankService = bankService;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 8080), 0);

        executor = new ThreadPoolExecutor(
                5, 10, 60, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(100),
                new ThreadPoolExecutor.AbortPolicy()
        );

        server.setExecutor(executor);

        // ADMIN LOGIN
        server.createContext("/api/admin/login", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("POST")) {
                    exchange.getResponseHeaders().set("Allow", "POST");
                    sendJson(exchange, 405, Map.of("success", false, "message", "Method not allowed"));
                    return;
                }

                AdminLoginRequest request = objectMapper.readValue(
                        exchange.getRequestBody(), AdminLoginRequest.class
                );

                if (request == null || request.username() == null
                        || request.username().isBlank()
                        || request.password() == null
                        || request.password().isEmpty()) {
                    sendJson(exchange, 400, Map.of(
                            "success", false,
                            "message", "Username and password are required"
                    ));
                    return;
                }

                UserCredentials user = authService.login(
                        request.username().trim(), request.password()
                );

                if (!"ADMIN".equals(user.getRole())) {
                    sendJson(exchange, 403, Map.of(
                            "success", false,
                            "message", "Administrator access required"
                    ));
                    return;
                }

                String token = adminSessionManager.createSession(user);

                exchange.getResponseHeaders().add(
                        "Set-Cookie",
                        "NG_ADMIN_SESSION=" + token
                                + "; Path=/api; HttpOnly; SameSite=Strict; Max-Age=1800"
                );

                sendJson(exchange, 200, Map.of(
                        "success", true,
                        "message", "Admin login successful"
                ));

            } catch (IllegalArgumentException e) {
                sendJson(exchange, 401, Map.of(
                        "success", false,
                        "message", "Invalid username or password"
                ));
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "success", false,
                        "message", "Unable to process admin login"
                ));
            } finally {
                exchange.close();
            }
        });

        // VERIFY ADMIN SESSION
        server.createContext("/api/admin/session", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("success", false, "message", "Method not allowed"));
                    return;
                }

                if (!isAuthenticatedAdmin(exchange)) {
                    sendJson(exchange, 401, Map.of(
                            "success", false,
                            "authenticated", false,
                            "message", "Admin session expired or invalid"
                    ));
                    return;
                }

                sendJson(exchange, 200, Map.of(
                        "success", true,
                        "authenticated", true
                ));

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "success", false,
                        "message", "Unable to verify admin session"
                ));
            } finally {
                exchange.close();
            }
        });

        // ADMIN LOGOUT
        server.createContext("/api/admin/logout", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("POST")) {
                    exchange.getResponseHeaders().set("Allow", "POST");
                    sendJson(exchange, 405, Map.of("success", false, "message", "Method not allowed"));
                    return;
                }

                adminSessionManager.invalidateSession(
                        getCookieToken(exchange, "NG_ADMIN_SESSION")
                );

                exchange.getResponseHeaders().add(
                        "Set-Cookie",
                        "NG_ADMIN_SESSION=; Path=/api; HttpOnly; SameSite=Strict; Max-Age=0"
                );

                sendJson(exchange, 200, Map.of(
                        "success", true,
                        "message", "Admin logged out successfully"
                ));

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "success", false,
                        "message", "Unable to process admin logout"
                ));
            } finally {
                exchange.close();
            }
        });

        // ADMIN RECENT TRANSACTIONS
        server.createContext("/api/admin/recent-transactions", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                sendJson(exchange, 200, adminDashboardService.getRecentTransactions(10));

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of("error", "Unable to retrieve recent transactions"));
            } finally {
                exchange.close();
            }
        });

        // ADMIN ALL TRANSACTIONS
        server.createContext("/api/admin/transactions", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                sendJson(exchange, 200, adminDashboardService.getAllTransactions());

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of("error", "Unable to retrieve transactions"));
            } finally {
                exchange.close();
            }
        });

        // ADMIN TRANSACTION SUMMARY
        server.createContext("/api/admin/transaction-summary", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                sendJson(exchange, 200, adminDashboardService.getTransactionSummary());

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of("error", "Unable to retrieve transaction summary"));
            } finally {
                exchange.close();
            }
        });

        // CUSTOMER LOGIN
        server.createContext("/api/customer/login", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("POST")) {
                    exchange.getResponseHeaders().set("Allow", "POST");
                    sendJson(exchange, 405, Map.of("success", false, "message", "Method not allowed"));
                    return;
                }

                CustomerLoginRequest request = objectMapper.readValue(
                        exchange.getRequestBody(), CustomerLoginRequest.class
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
                                + "; Path=/api; HttpOnly; SameSite=Strict; Max-Age=1800"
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
                    sendJson(exchange, 423, Map.of("success", false, "message", message));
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
                e.printStackTrace();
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
                    sendJson(exchange, 405, Map.of("success", false, "message", "Method not allowed"));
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
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "success", false,
                        "message", "Unable to verify session"
                ));
            } finally {
                exchange.close();
            }
        });

        // CUSTOMER ACCOUNT DETAILS - AUTHENTICATED CUSTOMER ONLY
        server.createContext("/api/customer/account", exchange -> {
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
                            "message", "Authentication required"
                    ));
                    return;
                }

                var account = accountRepository.findByNumber(accountNumber)
                        .orElse(null);

                if (account == null) {
                    sendJson(exchange, 404, Map.of(
                            "success", false,
                            "message", "Account not found"
                    ));
                    return;
                }

                sendJson(exchange, 200, Map.of(
                        "success", true,
                        "accountNumber", account.getAccountNo(),
                        "accountType", account.getAccountType(),
                        "balance", account.getBalance(),
                        "status", account.getStatus()
                ));

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "success", false,
                        "message", "Unable to retrieve account details"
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

                customerSessionManager.invalidateSession(
                        getCookieToken(exchange, "NG_CUSTOMER_SESSION")
                );

                exchange.getResponseHeaders().add(
                        "Set-Cookie",
                        "NG_CUSTOMER_SESSION=; Path=/api; HttpOnly; SameSite=Strict; Max-Age=0"
                );

                sendJson(exchange, 200, Map.of(
                        "success", true,
                        "message", "Logged out successfully"
                ));

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "success", false,
                        "message", "Unable to process logout request"
                ));
            } finally {
                exchange.close();
            }
        });

        // CUSTOMER DEPOSIT
        server.createContext("/api/customer/deposit", exchange ->
                handleCustomerTransaction(exchange, "DEPOSIT"));

        // CUSTOMER WITHDRAWAL
        server.createContext("/api/customer/withdraw", exchange ->
                handleCustomerTransaction(exchange, "WITHDRAW"));

        // CUSTOMER TRANSFER
        server.createContext("/api/customer/transfer", exchange ->
                handleCustomerTransaction(exchange, "TRANSFER"));

        // ADMIN ACCOUNT LIST
        server.createContext("/api/accounts", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                sendJson(exchange, 200, bankService.getAccountSummaries());

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of("error", "Unable to retrieve accounts"));
            } finally {
                exchange.close();
            }
        });

        // ACCOUNT TRANSACTION HISTORY
        server.createContext("/api/accounts/", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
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
                        prefix.length(), path.length() - suffix.length()
                );

                if (accountNumber.isBlank() || accountNumber.contains("/")) {
                    sendJson(exchange, 400, Map.of("error", "Invalid account number"));
                    return;
                }

                if (!isAuthenticatedAdmin(exchange)) {
                    String customerAccount = getAuthenticatedCustomer(exchange);

                    if (customerAccount == null) {
                        sendJson(exchange, 401, Map.of("error", "Authentication required"));
                        return;
                    }

                    if (!customerAccount.equals(accountNumber)) {
                        sendJson(exchange, 403, Map.of(
                                "error", "You are not authorized to view this account"
                        ));
                        return;
                    }
                }

                sendJson(exchange, 200, bankService.getTransactionResponses(accountNumber));

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of("error", "Unable to retrieve transactions"));
            } finally {
                exchange.close();
            }
        });

        // FAILED TRANSACTION REPORT - ADMIN ONLY
        server.createContext("/api/reports/failed-transactions", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                sendJson(exchange, 200, adminReportsService.getFailureReasons());

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "error", "Unable to retrieve failed transaction report"
                ));
            } finally {
                exchange.close();
            }
        });

        // ALL FAILED AND REJECTED TRANSACTIONS - ADMIN ONLY
        server.createContext("/api/admin/reports/failed-transactions/all", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                sendJson(exchange, 200, adminReportsService.getAllFailedTransactions());

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "error", "Unable to retrieve all failed transactions"
                ));
            } finally {
                exchange.close();
            }
        });

        server.createContext("/api/admin/reports/failed-transactions/details", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                String query = exchange.getRequestURI().getRawQuery();
                String reason = null;

                if (query != null) {
                    for (String parameter : query.split("&")) {
                        String[] parts = parameter.split("=", 2);
                        if (parts.length == 2 && parts[0].equals("reason")) {
                            reason = URLDecoder.decode(
                                    parts[1], StandardCharsets.UTF_8
                            );
                            break;
                        }
                    }
                }

                if (reason == null || reason.isBlank()) {
                    sendJson(exchange, 400, Map.of("error", "Failure reason is required"));
                    return;
                }

                sendJson(
                        exchange,
                        200,
                        adminReportsService.getTransactionsByFailureReason(reason)
                );

            } catch (IllegalArgumentException e) {
                sendJson(exchange, 400, Map.of("error", e.getMessage()));
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "error", "Unable to retrieve failed transaction details"
                ));
            } finally {
                exchange.close();
            }
        });

        // ADMIN REPORTS
        server.createContext("/api/admin/reports/top-accounts", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                sendJson(exchange, 200, adminReportsService.getTopAccounts());

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of("error", "Unable to retrieve top accounts"));
            } finally {
                exchange.close();
            }
        });

        // INDIVIDUAL TRANSACTION DETAILS - ADMIN ONLY
        server.createContext("/api/admin/reports/daily-transactions", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                Map<String, String> params = new HashMap<>();
                String query = exchange.getRequestURI().getRawQuery();

                if (query != null && !query.isBlank()) {
                    for (String param : query.split("&")) {
                        String[] parts = param.split("=", 2);
                        String key = URLDecoder.decode(parts[0], StandardCharsets.UTF_8);
                        String value = parts.length > 1
                                ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                                : "";
                        params.put(key, value);
                    }
                }

                String type = params.getOrDefault("type", "ALL");
                String timestampValue = params.get("beforeTimestamp");
                String beforeId = params.get("beforeId");

                Timestamp beforeTimestamp = null;

                if (timestampValue != null && !timestampValue.isBlank()) {
                    try {
                        beforeTimestamp = Timestamp.valueOf(
                                OffsetDateTime.parse(timestampValue).toLocalDateTime()
                        );
                    } catch (DateTimeParseException e) {
                        beforeTimestamp = Timestamp.valueOf(
                                LocalDateTime.parse(timestampValue.replace(" ", "T"))
                        );
                    }
                }

                sendJson(exchange, 200, adminReportsService.getDailyTransactions(
                        type,
                        beforeTimestamp,
                        beforeId
                ));

            } catch (IllegalArgumentException e) {
                sendJson(exchange, 400, Map.of("error", e.getMessage()));
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of("error", "Unable to retrieve daily transactions"));
            } finally {
                exchange.close();
            }
        });

        // THRESHOLD ACCOUNTS REPORT
        server.createContext("/api/admin/reports/threshold-accounts", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                String value = exchange.getRequestURI().getQuery();
                int minimum = 5;

                if (value != null && value.startsWith("minimum=")) {
                    try {
                        minimum = Integer.parseInt(value.substring("minimum=".length()));
                    } catch (NumberFormatException e) {
                        sendJson(exchange, 400, Map.of("error", "Invalid minimum value"));
                        return;
                    }
                }

                sendJson(exchange, 200, adminReportsService.getAccountsAboveThreshold(minimum));

            } catch (IllegalArgumentException e) {
                sendJson(exchange, 400, Map.of("error", e.getMessage()));
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of("error", "Unable to retrieve threshold accounts"));
            } finally {
                exchange.close();
            }
        });

        // CUSTOMERS REPORT
        server.createContext("/api/admin/reports/customers", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                sendJson(exchange, 200, adminReportsService.getCustomers());

            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of("error", "Unable to retrieve customers"));
            } finally {
                exchange.close();
            }
        });

        // CUSTOMER HISTORY REPORT
        server.createContext("/api/admin/reports/customer-history", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
                    return;
                }

                if (!requireAdmin(exchange)) return;

                String query = exchange.getRequestURI().getRawQuery();
                String email = null;

                if (query != null) {
                    for (String parameter : query.split("&")) {
                        String[] parts = parameter.split("=", 2);

                        if (parts.length == 2 && parts[0].equals("email")) {
                            email = URLDecoder.decode(
                                    parts[1], StandardCharsets.UTF_8
                            );
                            break;
                        }
                    }
                }

                if (email == null || email.isBlank()) {
                    sendJson(exchange, 400, Map.of("error", "Customer email is required"));
                    return;
                }

                sendJson(exchange, 200, adminReportsService.getCustomerHistory(email));

            } catch (IllegalArgumentException e) {
                sendJson(exchange, 400, Map.of("error", e.getMessage()));
            } catch (Exception e) {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of("error", "Unable to retrieve customer history"));
            } finally {
                exchange.close();
            }
        });

        // HEALTH CHECK
        server.createContext("/api/health", exchange -> {
            try {
                if (!exchange.getRequestMethod().equals("GET")) {
                    exchange.getResponseHeaders().set("Allow", "GET");
                    sendJson(exchange, 405, Map.of("error", "Method not allowed"));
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

        // STATIC FILES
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
                        byte[] bytes = "404 - File Not Found".getBytes(StandardCharsets.UTF_8);
                        exchange.sendResponseHeaders(404, bytes.length);

                        try (var output = exchange.getResponseBody()) {
                            output.write(bytes);
                        }
                        return;
                    }

                    byte[] fileBytes = input.readAllBytes();

                    exchange.getResponseHeaders().set(
                            "Content-Type", getContentType(requestPath)
                    );
                    exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                    exchange.getResponseHeaders().set("Cache-Control", "no-store");

                    exchange.sendResponseHeaders(200, fileBytes.length);

                    try (var output = exchange.getResponseBody()) {
                        output.write(fileBytes);
                    }
                }

            } catch (Exception e) {
                e.printStackTrace();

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

    // PROCESS CUSTOMER MONEY-MOVEMENT REQUESTS
    private void handleCustomerTransaction(HttpExchange exchange, String operation)
            throws IOException {

        try {
            if (!exchange.getRequestMethod().equals("POST")) {
                exchange.getResponseHeaders().set("Allow", "POST");
                sendJson(exchange, 405, Map.of(
                        "success", false,
                        "message", "Method not allowed"
                ));
                return;
            }

            String expectedPath = "/api/customer/" + operation.toLowerCase();

            if (!exchange.getRequestURI().getPath().equals(expectedPath)) {
                sendJson(exchange, 404, Map.of(
                        "success", false,
                        "message", "Not found"
                ));
                return;
            }

            // Account number comes from the authenticated session.
            String accountNumber = getAuthenticatedCustomer(exchange);

            if (accountNumber == null) {
                sendJson(exchange, 401, Map.of(
                        "success", false,
                        "message", "Customer authentication required"
                ));
                return;
            }

            CustomerTransactionRequest request;

            try {
                request = objectMapper.readValue(
                        exchange.getRequestBody(),
                        CustomerTransactionRequest.class
                );
            } catch (Exception e) {
                sendJson(exchange, 400, Map.of(
                        "success", false,
                        "message", "Invalid transaction request"
                ));
                return;
            }

            if (request == null || request.amount() == null
                    || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
                sendJson(exchange, 400, Map.of(
                        "success", false,
                        "message", "Amount must be greater than zero"
                ));
                return;
            }

            if (request.amount().scale() > 2) {
                sendJson(exchange, 400, Map.of(
                        "success", false,
                        "message", "Amount cannot have more than 2 decimal places"
                ));
                return;
            }

            if (request.idempotencyKey() == null
                    || request.idempotencyKey().isBlank()
                    || request.idempotencyKey().length() > 100) {
                sendJson(exchange, 400, Map.of(
                        "success", false,
                        "message", "A valid idempotency key is required"
                ));
                return;
            }

            String note = request.note() == null ? null : request.note().trim();

            if (note != null && note.length() > 250) {
                sendJson(exchange, 400, Map.of(
                        "success", false,
                        "message", "Note cannot exceed 250 characters"
                ));
                return;
            }

            switch (operation) {
                case "DEPOSIT" ->
                        bankService.deposit(
                                accountNumber,
                                request.amount(),
                                note,
                                request.idempotencyKey().trim()
                        );

                case "WITHDRAW" ->
                        bankService.withdraw(
                                accountNumber,
                                request.amount(),
                                note,
                                request.idempotencyKey().trim()
                        );

                case "TRANSFER" -> {
                    String destination = request.destinationAccount();

                    if (destination == null || destination.isBlank()) {
                        sendJson(exchange, 400, Map.of(
                                "success", false,
                                "message", "Destination account is required"
                        ));
                        return;
                    }

                    destination = destination.trim();

                    if (destination.equals(accountNumber)) {
                        sendJson(exchange, 400, Map.of(
                                "success", false,
                                "message", "Source and destination accounts cannot be the same"
                        ));
                        return;
                    }

                    bankService.transfer(
                            accountNumber,
                            destination,
                            request.amount(),
                            note,
                            request.idempotencyKey().trim()
                    );
                }

                default -> {
                    sendJson(exchange, 404, Map.of(
                            "success", false,
                            "message", "Unknown transaction operation"
                    ));
                    return;
                }
            }

            sendJson(exchange, 200, Map.of(
                    "success", true,
                    "message", operation + " completed successfully"
            ));

        } catch (RuntimeException e) {
            Throwable cause = getRootCause(e);
            String message = cause.getMessage() == null
                    ? "Transaction could not be completed"
                    : cause.getMessage();

            if (cause instanceof InsufficientFundException) {
                sendJson(exchange, 409, Map.of(
                        "success", false,
                        "status", "REJECTED",
                        "message", "Insufficient balance"
                ));
            } else if (cause instanceof AccountNotFoundException) {
                sendJson(exchange, 404, Map.of(
                        "success", false,
                        "status", "REJECTED",
                        "message", "Account not found"
                ));
            } else if (cause instanceof ValidationException) {
                sendJson(exchange, 400, Map.of(
                        "success", false,
                        "status", "REJECTED",
                        "message", message
                ));
            } else {
                e.printStackTrace();
                sendJson(exchange, 500, Map.of(
                        "success", false,
                        "status", "FAILED",
                        "message", "Transaction failed due to a system error"
                ));
            }

        } catch (Exception e) {
            e.printStackTrace();
            sendJson(exchange, 500, Map.of(
                    "success", false,
                    "status", "FAILED",
                    "message", "Unable to process transaction"
            ));
        } finally {
            exchange.close();
        }
    }

    // FIND THE ORIGINAL EXCEPTION
    private Throwable getRootCause(Throwable exception) {
        Throwable cause = exception;

        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }

        return cause;
    }

    // CHECK ADMIN AUTHENTICATION
    private boolean isAuthenticatedAdmin(HttpExchange exchange) {
        String token = getCookieToken(exchange, "NG_ADMIN_SESSION");
        return adminSessionManager.isValidAdminSession(token);
    }

    // REQUIRE ADMIN AUTHENTICATION
    private boolean requireAdmin(HttpExchange exchange) throws IOException {
        if (!isAuthenticatedAdmin(exchange)) {
            sendJson(exchange, 401, Map.of(
                    "success", false,
                    "authenticated", false,
                    "message", "Administrator authentication required"
            ));
            return false;
        }

        return true;
    }

    // READ A COOKIE BY NAME
    private String getCookieToken(HttpExchange exchange, String cookieName) {
        String cookieHeader = exchange.getRequestHeaders().getFirst("Cookie");

        if (cookieHeader == null) {
            return null;
        }

        for (String cookie : cookieHeader.split(";")) {
            String[] parts = cookie.trim().split("=", 2);

            if (parts.length == 2 && parts[0].equals(cookieName)) {
                return parts[1];
            }
        }

        return null;
    }

    // GET AUTHENTICATED CUSTOMER
    private String getAuthenticatedCustomer(HttpExchange exchange) {
        String token = getCookieToken(exchange, "NG_CUSTOMER_SESSION");
        return customerSessionManager.getAccountNumber(token);
    }

    // SEND JSON RESPONSE
    private void sendJson(HttpExchange exchange, int status, Object data)
            throws IOException {

        byte[] responseBytes = objectMapper.writeValueAsBytes(data);

        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=UTF-8"
        );
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");

        exchange.sendResponseHeaders(status, responseBytes.length);

        try (var output = exchange.getResponseBody()) {
            output.write(responseBytes);
        }
    }

    // CONTENT TYPE FOR STATIC FILES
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

        DBConnection.closePool();
        System.out.println("Database connection pool closed.");
    }
}