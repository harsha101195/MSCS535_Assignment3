import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

public class AppLayerProtectionDemo {

    private static final int PORT = 8080;

    private static final int MAX_REQ = 60;
    private static final long WINDOW_MS = 60_000L;

    private static final int MAX_BODY_BYTES = 1_000_000;

    private static final Pattern COMMENT_ALLOWED = Pattern.compile("^[a-zA-Z0-9 .,!?'-]+$");

    private static class Counter {
        long windowStartMs;
        int count;
    }

    private static final Map<String, Counter> ipCounters = new ConcurrentHashMap<>();

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/api/comment", new CommentHandler());
        server.setExecutor(Executors.newFixedThreadPool(16));
        server.start();

        System.out.println("Server running on http://localhost:" + PORT);
    }

    private static class CommentHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addSecurityHeaders(exchange.getResponseHeaders());

            String method = exchange.getRequestMethod();
            if (!"POST".equalsIgnoreCase(method)) {
                send(exchange, 405, "Method Not Allowed");
                return;
            }

            String ip = getClientIp(exchange);
            if (!allowRequest(ip)) {
                send(exchange, 429, "Too Many Requests");
                return;
            }

            byte[] body;
            try {
                body = readBodyLimited(exchange.getRequestBody(), MAX_BODY_BYTES);
            } catch (RequestTooLargeException e) {
                send(exchange, 413, "Request Entity Too Large");
                return;
            }

            String json = new String(body, StandardCharsets.UTF_8).trim();
            String comment = extractCommentField(json);
            if (comment == null) {
                send(exchange, 400, "Bad Request: expected JSON like {\"comment\":\"...\"}");
                return;
            }

            if (comment.length() < 1 || comment.length() > 300) {
                send(exchange, 400, "Bad Request: comment must be 1..300 chars");
                return;
            }

            if (!COMMENT_ALLOWED.matcher(comment).matches()) {
                send(exchange, 400, "Bad Request: comment contains invalid characters");
                return;
            }

            send(exchange, 200, "Comment accepted (len=" + comment.length() + ")");
        }
    }

    private static void addSecurityHeaders(Headers h) {
        h.set("X-Content-Type-Options", "nosniff");
        h.set("X-Frame-Options", "DENY");
        h.set("Referrer-Policy", "no-referrer");
        h.set("Permissions-Policy", "geolocation=(), microphone=(), camera=()");
        h.set("Content-Security-Policy", "default-src 'self'; object-src 'none'; frame-ancestors 'none'");
        h.set("Strict-Transport-Security", "max-age=31536000; includeSubDomains");
        h.set("Content-Type", "text/plain; charset=utf-8");
    }

    private static boolean allowRequest(String ip) {
        long now = Instant.now().toEpochMilli();
        Counter c = ipCounters.computeIfAbsent(ip, k -> {
            Counter x = new Counter();
            x.windowStartMs = now;
            x.count = 0;
            return x;
        });

        synchronized (c) {
            if (now - c.windowStartMs >= WINDOW_MS) {
                c.windowStartMs = now;
                c.count = 0;
            }
            c.count++;
            return c.count <= MAX_REQ;
        }
    }

    private static String getClientIp(HttpExchange exchange) {
        String xf = exchange.getRequestHeaders().getFirst("X-Forwarded-For");
        if (xf != null && !xf.isBlank()) {
            int comma = xf.indexOf(',');
            return (comma >= 0 ? xf.substring(0, comma) : xf).trim();
        }
        InetSocketAddress remote = exchange.getRemoteAddress();
        return remote != null ? remote.getAddress().getHostAddress() : "unknown";
    }

    private static byte[] readBodyLimited(InputStream in, int maxBytes) throws IOException, RequestTooLargeException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int total = 0;

        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
            if (total > maxBytes) {
                throw new RequestTooLargeException();
            }
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static void send(HttpExchange exchange, int status, String msg) throws IOException {
        byte[] bytes = msg.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String extractCommentField(String json) {
        String key = "\"comment\"";
        int k = json.indexOf(key);
        if (k < 0) return null;

        int colon = json.indexOf(':', k + key.length());
        if (colon < 0) return null;

        int firstQuote = json.indexOf('"', colon + 1);
        if (firstQuote < 0) return null;

        int i = firstQuote + 1;
        StringBuilder sb = new StringBuilder();
        while (i < json.length()) {
            char c = json.charAt(i);
            if (c == '\\') {
                if (i + 1 >= json.length()) return null;
                char next = json.charAt(i + 1);
                if (next == '"' || next == '\\' || next == '/') sb.append(next);
                else if (next == 'n') sb.append('\n');
                else if (next == 't') sb.append('\t');
                else if (next == 'r') sb.append('\r');
                else return null;
                i += 2;
                continue;
            }
            if (c == '"') {
                return sb.toString();
            }
            sb.append(c);
            i++;
        }
        return null;
    }

    private static class RequestTooLargeException extends Exception { }
}