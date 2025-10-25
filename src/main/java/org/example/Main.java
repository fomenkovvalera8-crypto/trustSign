package org.example;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Старт программы
 */
public class Main {
    /**
     * Пример использования программы
     * @param args входные параметры (не используются)
     * @throws IOException при ошибке запроса
     * @throws InterruptedException при прерывании ожидания
     */
    public static void main(String[] args) throws IOException, InterruptedException {
        CrptApi api = new CrptApi(TimeUnit.SECONDS, 5);

        CrptApi.Document doc = new CrptApi.Document();
        doc.doc_id = "123";
        doc.owner_inn = "7724211288";
        doc.producer_inn = "7724211288";
        doc.production_date = "2025-10-25";
        doc.production_type = "OWN_PRODUCTION";

        CrptApi.Document.Product product = new CrptApi.Document.Product();
        product.tnved_code = "6401123456";
        product.uit_code = "ABC123";
        doc.products = new CrptApi.Document.Product[]{product};

        api.createDocument(doc, "BASE64_SIGNATURE");
    }
}