import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedList;
import java.util.Queue;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class App {

    private static final String ENV_API_KEY        = "TWELVE_DATA_API_KEY";
    private static final String SYMBOL             = "DIA";
    private static final long   POLL_INTERVAL      = 15L;
    private static final int    CONNECT_TIMEOUT_SEC = 10;
    private static final int    REQUEST_TIMEOUT_SEC = 15;
    private static final String API_BASE_URL       =
            "https://api.twelvedata.com/price?symbol=%s&apikey=%s";

    private final Queue<String>       dataQueue = new LinkedList<>();
    private final HttpClient          httpClient;
    private final String              apiKey;
    private final DateTimeFormatter   formatter =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public App(String apiKey) {
        this.apiKey = apiKey;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SEC))
                .build();
    }

    private void fetchAndStore() {
        String timestamp = LocalDateTime.now().format(formatter);

        try {
            String url = String.format(API_BASE_URL, SYMBOL, apiKey);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(REQUEST_TIMEOUT_SEC))
                    .GET()
                    .build();

            HttpResponse<String> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            int statusCode = response.statusCode();
            String body    = response.body();

            if (statusCode != 200) {
                System.err.printf("[%s] ERROR - HTTP %d: %s%n", timestamp, statusCode, body);
                return;
            }

            String price = extractJsonStringValue(body, "price");

            if (price == null) {
                String message = extractJsonStringValue(body, "message");
                System.err.printf("[%s] API ERROR - %s%n",
                        timestamp, message != null ? message : body);
                return;
            }

            String record = String.format("[%s] %s price = $%s", timestamp, SYMBOL, price);
            dataQueue.offer(record);

            System.out.printf("Latest : %s%n", record);
            System.out.printf("Queue size: %d%n%n", dataQueue.size());

        } catch (java.net.http.HttpTimeoutException e) {
            System.err.printf("[%s] ERROR - Request timed out: %s%n", timestamp, e.getMessage());
        } catch (java.io.IOException e) {
            System.err.printf("[%s] ERROR - I/O error: %s%n", timestamp, e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.printf("[%s] ERROR - Thread interrupted: %s%n", timestamp, e.getMessage());
        } catch (Exception e) {
            System.err.printf("[%s] ERROR - Unexpected error: %s%n", timestamp, e.getMessage());
        }
    }

    private static String extractJsonStringValue(String json, String key) {
        if (json == null || json.isBlank()) return null;

        String searchKey = "\"" + key + "\"";
        int keyIndex = json.indexOf(searchKey);
        if (keyIndex == -1) return null;

        int colonIndex = json.indexOf(':', keyIndex + searchKey.length());
        if (colonIndex == -1) return null;

        int valueStart = colonIndex + 1;
        while (valueStart < json.length() && Character.isWhitespace(json.charAt(valueStart))) {
            valueStart++;
        }
        if (valueStart >= json.length()) return null;

        char firstChar = json.charAt(valueStart);

        if (firstChar == '"') {
            int endQuote = json.indexOf('"', valueStart + 1);
            if (endQuote == -1) return null;
            return json.substring(valueStart + 1, endQuote);
        } else {
            int end = valueStart;
            while (end < json.length() && ",}\n\r ".indexOf(json.charAt(end)) == -1) {
                end++;
            }
            return json.substring(valueStart, end);
        }
    }

    public static void main(String[] args) {
        String apiKey = System.getenv(ENV_API_KEY);
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("ERROR: Environment variable '" + ENV_API_KEY + "' is not set or is empty.");
            System.err.println("Please set it before running:  set " + ENV_API_KEY + "=<your_api_key>");
            System.exit(1);
        }

        System.out.println("===");
        System.out.println("  Twelve Data - DIA Price Tracker");
        System.out.println("  Symbol   : " + SYMBOL);
        System.out.println("  Interval : every " + POLL_INTERVAL + " seconds");
        System.out.println("===");
        System.out.println();

        App app = new App(apiKey);

        ScheduledExecutorService scheduler =
                Executors.newSingleThreadScheduledExecutor(runnable -> {
                    Thread thread = new Thread(runnable, "price-poller");
                    thread.setDaemon(true);
                    return thread;
                });

        scheduler.scheduleAtFixedRate(app::fetchAndStore, 0L, POLL_INTERVAL, TimeUnit.SECONDS);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutting down...");
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
            System.out.println("Final queue contents (" + app.dataQueue.size() + " records):");
            app.dataQueue.forEach(System.out::println);
        }));

        try {
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
