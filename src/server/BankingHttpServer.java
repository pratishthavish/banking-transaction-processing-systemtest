
package server;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class BankingHttpServer {

    private HttpServer server;
    private ExecutorService executor;

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost",8080),0);

        executor = Executors.newFixedThreadPool(10);
        server.setExecutor(executor);
        server.createContext("/api/health", exchange -> {

            if (!exchange.getRequestMethod().equals("GET")) {
                exchange.sendResponseHeaders(405, -1);
                exchange.close();
                return;
            }

            String response = """
                    {"status":"UP","message":"Banking API is running"}
                    """;
            byte[] responseBytes=response.getBytes(StandardCharsets.UTF_8);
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
            if (requestPath.contains("\\")|| requestPath.contains("..")) {
                exchange.sendResponseHeaders(400, -1);
                exchange.close();
                return;
            }
            String resourcePath ="static" + requestPath;
            try (InputStream input = getClass().getClassLoader().getResourceAsStream(resourcePath)) {
                if (input == null) {
                    String response = "404 - File Not Found";
                    byte[] bytes =response.getBytes(StandardCharsets.UTF_8);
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
        System.out.println("SecureBank HTTP Server Started");
        System.out.println("URL: http://localhost:8080");
        System.out.println("Health: http://localhost:8080/api/health");
    }

    private String getContentType(String path) {
        if (path.endsWith(".html")) {
            return "text/html; charset=UTF-8";
        }
        if (path.endsWith(".css")) {
            return "text/css; charset=UTF-8";
        }
        if (path.endsWith(".js")) {
            return "application/javascript; charset=UTF-8";
        }
        if (path.endsWith(".json")) {
            return "application/json; charset=UTF-8";
        }
        if (path.endsWith(".png")) {
            return "image/png";
        }
        if (path.endsWith(".jpg") || path.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (path.endsWith(".svg")) {
            return "image/svg+xml";
        }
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
