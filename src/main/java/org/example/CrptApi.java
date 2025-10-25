package org.example;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Queue;
import java.util.concurrent.*;

public class CrptApi {

    private static final String API_URL = "https://ismp.crpt.ru/api/v3/lk/documents/create";

    private final HttpClient httpClient;
    private final ObjectMapper mapper = new ObjectMapper();
    private final long timeWindowMillis;
    private final Semaphore semaphore;
    private final Queue<Long> requestTimestamps = new ConcurrentLinkedQueue<>();

    public CrptApi(TimeUnit timeUnit, int requestLimit) {
        if (requestLimit <= 0) {
            throw new IllegalArgumentException("requestLimit must be positive");
        }
        this.timeWindowMillis = timeUnit.toMillis(1);
        this.httpClient = HttpClient.newHttpClient();
        this.semaphore = new Semaphore(requestLimit, true);
    }

    /**
     * Создаёт документ "Ввод в оборот товара, произведенного в РФ".
     *
     * @param document объект документа
     * @param signature открепленная подпись (Base64)
     * @throws IOException при ошибке запроса
     * @throws InterruptedException при прерывании ожидания
     */
    public void createDocument(Document document, String signature) throws IOException, InterruptedException {
        acquirePermit();

        String json = mapper.writeValueAsString(document);
        String encodedDocument = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));

        ApiRequest body = new ApiRequest("MANUAL", encodedDocument, "LP_INTRODUCE_GOODS", signature);
        String requestJson = mapper.writeValueAsString(body);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() >= 400) {
            throw new IOException("API error: " + response.statusCode() + " " + response.body());
        }
    }

    /** Ограничение по числу запросов */
    private void acquirePermit() throws InterruptedException {
        synchronized (requestTimestamps) {
            long now = Instant.now().toEpochMilli();
            while (!requestTimestamps.isEmpty() && now - requestTimestamps.peek() > timeWindowMillis) {
                requestTimestamps.poll();
                semaphore.release();
            }
            if (!semaphore.tryAcquire()) {
                long waitTime;
                do {
                    long oldest = requestTimestamps.peek() != null ? requestTimestamps.peek() : now;
                    waitTime = timeWindowMillis - (now - oldest);
                    if (waitTime > 0) {
                        requestTimestamps.wait(waitTime);
                    }
                    now = Instant.now().toEpochMilli();
                } while (!semaphore.tryAcquire());
            }
            requestTimestamps.add(now);
        }
    }

    /** Внутренний класс тела запроса API */
    private static class ApiRequest {
        public final String document_format;
        public final String product_document;
        public final String type;
        public final String signature;

        public ApiRequest(String format, String doc, String type, String signature) {
            this.document_format = format;
            this.product_document = doc;
            this.type = type;
            this.signature = signature;
        }
    }

    /** Внутренний класс описания документа “Ввод в оборот. Производство РФ” */
    public static class Document {
        public Description description;
        public String doc_id;
        public String doc_status;
        public String doc_type = "LP_INTRODUCE_GOODS";
        public boolean importRequest;
        public String owner_inn;
        public String participant_inn;
        public String producer_inn;
        public String production_date;
        public String production_type;
        public Product[] products;
        public String reg_date;
        public String reg_number;

        public static class Description {
            public String participantInn;
        }

        public static class Product {
            public String certificate_document;
            public String certificate_document_date;
            public String certificate_document_number;
            public String owner_inn;
            public String producer_inn;
            public String production_date;
            public String tnved_code;
            public String uit_code;
            public String uitu_code;
        }
    }
}

