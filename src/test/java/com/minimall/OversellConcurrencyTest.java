package com.minimall;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 防超卖并发测试：库存 5 件，20 个并发下单请求，只能成功 5 个，库存最终为 0 且不为负。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:minimall_concurrency_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=20000")
@ActiveProfiles("test")
class OversellConcurrencyTest {

    @Value("${local.server.port}")
    int port;

    private final RestTemplate rest = newRestTemplate();

    static RestTemplate newRestTemplate() {
        RestTemplate template = new RestTemplate();
        template.setRequestFactory(new JdkClientHttpRequestFactory());
        return template;
    }

    record Resp(int status, String body) {
    }

    Resp call(HttpMethod method, String path, String token, String body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        try {
            ResponseEntity<String> res = rest.exchange("http://127.0.0.1:" + port + path, method,
                    new HttpEntity<>(body, headers), String.class);
            return new Resp(res.getStatusCode().value(), res.getBody());
        } catch (RestClientResponseException e) {
            return new Resp(e.getStatusCode().value(), e.getResponseBodyAsString());
        }
    }

    static String str(String json, String field) {
        Matcher m = Pattern.compile("\"" + field + "\":\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    static long num(String json, String field) {
        Matcher m = Pattern.compile("\"" + field + "\":(\\d+)").matcher(json);
        return m.find() ? Long.parseLong(m.group(1)) : -1;
    }

    @Test
    void concurrentOrdersNeverOversell() throws Exception {
        Resp adminLogin = call(HttpMethod.POST, "/api/auth/login", null,
                "{\"username\":\"admin\",\"password\":\"Admin@123\"}");
        assertThat(adminLogin.body()).contains("\"code\":0");
        String adminToken = str(adminLogin.body(), "token");

        Resp categories = call(HttpMethod.GET, "/api/categories", null, null);
        long categoryId = num(categories.body(), "id");

        int stock = 5;
        int attempts = 20;
        Resp created = call(HttpMethod.POST, "/api/admin/products", adminToken,
                "{\"categoryId\":" + categoryId + ",\"name\":\"并发抢购商品\",\"price\":9.90,\"stock\":" + stock + "}");
        assertThat(created.body()).as(created.body()).contains("\"code\":0");
        long productId = num(created.body(), "id");

        String username = "race" + (System.nanoTime() % 10_000_000L);
        Resp registered = call(HttpMethod.POST, "/api/auth/register", null,
                "{\"username\":\"" + username + "\",\"password\":\"pass123456\"}");
        assertThat(registered.body()).contains("\"code\":0");
        String userToken = str(registered.body(), "token");

        String orderBody = "{\"receiver\":\"并发测试\",\"phone\":\"13800138000\",\"address\":\"测试地址\","
                + "\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}";

        CountDownLatch startGate = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(attempts);
        try {
            List<Future<Resp>> futures = new ArrayList<>();
            for (int i = 0; i < attempts; i++) {
                Callable<Resp> task = () -> {
                    startGate.await();
                    return call(HttpMethod.POST, "/api/orders", userToken, orderBody);
                };
                futures.add(pool.submit(task));
            }
            startGate.countDown();

            int success = 0;
            int soldOut = 0;
            for (Future<Resp> future : futures) {
                Resp r = future.get();
                if (r.status() == 200 && r.body().contains("\"code\":0")) {
                    success++;
                } else if (r.status() == 409 && r.body().contains("\"code\":40902")) {
                    soldOut++;
                } else {
                    throw new AssertionError("unexpected response: " + r.status() + " " + r.body());
                }
            }
            assertThat(success).as("成功下单数必须等于库存").isEqualTo(stock);
            assertThat(soldOut).as("其余请求应返回库存不足").isEqualTo(attempts - stock);
        } finally {
            pool.shutdownNow();
        }

        Resp product = call(HttpMethod.GET, "/api/products/" + productId, null, null);
        assertThat(num(product.body(), "stock")).as("库存不能超卖").isZero();
        assertThat(num(product.body(), "sales")).isZero();

        Resp orders = call(HttpMethod.GET, "/api/orders?page=1&size=50", userToken, null);
        assertThat(orders.body()).contains("\"code\":0");
        assertThat(num(orders.body(), "total")).isEqualTo(stock);
    }
}
