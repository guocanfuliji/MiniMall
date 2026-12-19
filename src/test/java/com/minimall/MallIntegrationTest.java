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

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 端到端 HTTP 集成测试（H2 MySQL 模式），覆盖注册登录、商品、购物车、地址、下单、
 * 支付、发货、收货、取消、权限与参数校验等完整链路。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class MallIntegrationTest {

    @Value("${local.server.port}")
    int port;

    private final RestTemplate rest = newRestTemplate();

    static RestTemplate newRestTemplate() {
        RestTemplate template = new RestTemplate();
        template.setRequestFactory(new JdkClientHttpRequestFactory());
        return template;
    }

    // ---------- HTTP 小工具 ----------

    record Resp(int status, String body) {
        boolean ok() {
            return status == 200 && body != null && body.contains("\"code\":0");
        }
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

    Resp get(String path, String token) {
        return call(HttpMethod.GET, path, token, null);
    }

    Resp post(String path, String token, String body) {
        return call(HttpMethod.POST, path, token, body);
    }

    static String str(String json, String field) {
        Matcher m = Pattern.compile("\"" + field + "\":\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    static long num(String json, String field) {
        Matcher m = Pattern.compile("\"" + field + "\":(\\d+)").matcher(json);
        return m.find() ? Long.parseLong(m.group(1)) : -1;
    }

    static BigDecimal dec(String json, String field) {
        Matcher m = Pattern.compile("\"" + field + "\":([0-9]+(?:\\.[0-9]+)?)").matcher(json);
        assertThat(m.find()).as("field %s in %s", field, json).isTrue();
        return new BigDecimal(m.group(1));
    }

    static String unique(String prefix) {
        return prefix + (System.nanoTime() % 100_000_000L);
    }

    String adminToken() {
        Resp r = post("/api/auth/login", null, "{\"username\":\"admin\",\"password\":\"Admin@123\"}");
        assertThat(r.ok()).as(r.body()).isTrue();
        return str(r.body(), "token");
    }

    String registerUser(String username) {
        Resp r = post("/api/auth/register", null,
                "{\"username\":\"" + username + "\",\"password\":\"pass123456\",\"nickname\":\"测试用户\"}");
        assertThat(r.ok()).as(r.body()).isTrue();
        return str(r.body(), "token");
    }

    long firstCategoryId() {
        Resp r = get("/api/categories", null);
        assertThat(r.ok()).as(r.body()).isTrue();
        return num(r.body(), "id");
    }

    long createProduct(String adminToken, String name, String price, int stock) {
        Resp r = post("/api/admin/products", adminToken,
                "{\"categoryId\":" + firstCategoryId() + ",\"name\":\"" + name + "\",\"subtitle\":\"测试副标题\","
                        + "\"description\":\"测试描述\",\"price\":" + price + ",\"stock\":" + stock + ",\"imageUrl\":\"🛒\"}");
        assertThat(r.ok()).as(r.body()).isTrue();
        return num(r.body(), "id");
    }

    // ---------- 测试用例 ----------

    @Test
    void seedDataIsAvailable() {
        Resp products = get("/api/products?page=1&size=5", null);
        assertThat(products.ok()).as(products.body()).isTrue();
        assertThat(products.body()).contains("\"totalPages\"", "\"size\":5");

        Resp categories = get("/api/categories", null);
        assertThat(categories.ok()).isTrue();
        assertThat(categories.body()).contains("数码影音");
    }

    @Test
    void customerFlowFromCartToCompleted() {
        String username = unique("buyer");
        String userToken = registerUser(username);
        String adminToken = adminToken();

        // 注册后可直接用令牌访问 /me
        Resp me = get("/api/auth/me", userToken);
        assertThat(me.ok()).as(me.body()).isTrue();
        assertThat(me.body()).contains(username).contains("\"role\":\"USER\"");

        // 管理员创建商品
        String productName = unique("测试商品");
        long productId = createProduct(adminToken, productName, "12.50", 5);

        // 公开详情与搜索
        Resp detail = get("/api/products/" + productId, null);
        assertThat(detail.ok()).as(detail.body()).isTrue();
        assertThat(detail.body()).contains(productName).contains("\"stock\":5");
        assertThat(dec(detail.body(), "price")).isEqualByComparingTo("12.50");

        Resp search = get("/api/products?keyword=" + productName, null);
        assertThat(search.ok()).isTrue();
        assertThat(search.body()).contains(productName);

        // 加购 2 件 -> 改数量为 3 件
        Resp cart = post("/api/cart/items", userToken, "{\"productId\":" + productId + ",\"quantity\":2}");
        assertThat(cart.ok()).as(cart.body()).isTrue();
        assertThat(num(cart.body(), "totalQuantity")).isEqualTo(2);
        long cartItemId = num(cart.body(), "id");

        Resp updated = call(HttpMethod.PUT, "/api/cart/items/" + cartItemId, userToken, "{\"quantity\":3}");
        assertThat(updated.ok()).as(updated.body()).isTrue();
        assertThat(num(updated.body(), "totalQuantity")).isEqualTo(3);

        // 加购超过库存被拒绝
        Resp tooMany = post("/api/cart/items", userToken, "{\"productId\":" + productId + ",\"quantity\":3}");
        assertThat(tooMany.status()).isEqualTo(409);
        assertThat(tooMany.body()).contains("库存不足");

        // 新增收货地址
        Resp address = post("/api/addresses", userToken,
                "{\"receiver\":\"张三\",\"phone\":\"13800138000\",\"detail\":\"北京市朝阳区测试路 1 号\",\"defaulted\":true}");
        assertThat(address.ok()).as(address.body()).isTrue();
        long addressId = num(address.body(), "id");

        // 购物车结算
        Resp order = post("/api/orders/from-cart", userToken,
                "{\"addressId\":" + addressId + ",\"remark\":\"尽快发货\"}");
        assertThat(order.ok()).as(order.body()).isTrue();
        long orderId = num(order.body(), "id");
        assertThat(order.body()).contains("\"status\":\"PENDING_PAYMENT\"").contains("\"totalQuantity\":3")
                .contains("尽快发货").contains("北京市朝阳区测试路 1 号");
        assertThat(dec(order.body(), "totalAmount")).isEqualByComparingTo("37.50");

        // 下单后购物车清空、库存扣减
        Resp cartAfter = get("/api/cart", userToken);
        assertThat(num(cartAfter.body(), "totalQuantity")).isZero();
        Resp productAfter = get("/api/products/" + productId, null);
        assertThat(num(productAfter.body(), "stock")).isEqualTo(2);

        // 支付前不能发货 / 确认收货
        Resp confirmTooEarly = post("/api/orders/" + orderId + "/confirm", userToken, null);
        assertThat(confirmTooEarly.status()).isEqualTo(409);
        Resp shipTooEarly = post("/api/admin/orders/" + orderId + "/ship", adminToken, null);
        assertThat(shipTooEarly.status()).isEqualTo(409);

        // 模拟支付
        Resp paid = post("/api/orders/" + orderId + "/pay", userToken, null);
        assertThat(paid.ok()).as(paid.body()).isTrue();
        assertThat(paid.body()).contains("\"status\":\"PAID\"");
        // 重复支付被拒绝
        Resp payAgain = post("/api/orders/" + orderId + "/pay", userToken, null);
        assertThat(payAgain.status()).isEqualTo(409);

        // 已支付订单不能取消
        Resp cancelPaid = post("/api/orders/" + orderId + "/cancel", userToken, null);
        assertThat(cancelPaid.status()).isEqualTo(409);

        // 销量累加
        Resp productPaid = get("/api/products/" + productId, null);
        assertThat(num(productPaid.body(), "sales")).isEqualTo(3);

        // 管理员发货
        Resp shipped = post("/api/admin/orders/" + orderId + "/ship", adminToken, null);
        assertThat(shipped.ok()).as(shipped.body()).isTrue();
        assertThat(shipped.body()).contains("\"status\":\"SHIPPED\"");

        // 用户确认收货
        Resp completed = post("/api/orders/" + orderId + "/confirm", userToken, null);
        assertThat(completed.ok()).as(completed.body()).isTrue();
        assertThat(completed.body()).contains("\"status\":\"COMPLETED\"");

        // 订单列表与详情
        Resp list = get("/api/orders", userToken);
        assertThat(list.ok()).as(list.body()).isTrue();
        assertThat(list.body()).contains(str(completed.body(), "orderNo"));
        Resp orderDetail = get("/api/orders/" + orderId, userToken);
        assertThat(orderDetail.ok()).isTrue();
        assertThat(orderDetail.body()).contains(productName);
    }

    @Test
    void cancelOrderRestoresStockAndOrdersAreIsolated() {
        String adminToken = adminToken();
        String userToken = registerUser(unique("cancel"));
        long productId = createProduct(adminToken, unique("可取消商品"), "10.00", 4);

        // 立即购买 3 件（直接填写收货信息，不依赖地址簿）
        Resp order = post("/api/orders", userToken,
                "{\"receiver\":\"李四\",\"phone\":\"13900139000\",\"address\":\"上海市浦东新区测试路 2 号\","
                        + "\"items\":[{\"productId\":" + productId + ",\"quantity\":3}]}");
        assertThat(order.ok()).as(order.body()).isTrue();
        long orderId = num(order.body(), "id");
        assertThat(dec(order.body(), "totalAmount")).isEqualByComparingTo("30.00");
        assertThat(num(get("/api/products/" + productId, null).body(), "stock")).isEqualTo(1);

        // 取消订单：库存归还
        Resp cancelled = post("/api/orders/" + orderId + "/cancel", userToken, null);
        assertThat(cancelled.ok()).as(cancelled.body()).isTrue();
        assertThat(cancelled.body()).contains("\"status\":\"CANCELLED\"");
        assertThat(num(get("/api/products/" + productId, null).body(), "stock")).isEqualTo(4);

        // 重复取消 / 支付已取消订单都被拒绝
        assertThat(post("/api/orders/" + orderId + "/cancel", userToken, null).status()).isEqualTo(409);
        assertThat(post("/api/orders/" + orderId + "/pay", userToken, null).status()).isEqualTo(409);

        // 库存不足时下单失败且整体回滚（不会产生订单）
        Resp over = post("/api/orders", userToken,
                "{\"receiver\":\"李四\",\"phone\":\"13900139000\",\"address\":\"上海市浦东新区测试路 2 号\","
                        + "\"items\":[{\"productId\":" + productId + ",\"quantity\":5}]}");
        assertThat(over.status()).isEqualTo(409);
        assertThat(over.body()).contains("库存不足");
        assertThat(num(get("/api/products/" + productId, null).body(), "stock")).isEqualTo(4);

        // 其他用户看不到该订单
        String otherToken = registerUser(unique("other"));
        Resp otherView = get("/api/orders/" + orderId, otherToken);
        assertThat(otherView.status()).isEqualTo(404);
        assertThat(post("/api/orders/" + orderId + "/pay", otherToken, null).status()).isEqualTo(404);
        // 其他用户也不能使用别人的地址下单
        Resp address = post("/api/addresses", userToken,
                "{\"receiver\":\"李四\",\"phone\":\"13900139000\",\"detail\":\"上海市浦东新区测试路 2 号\",\"defaulted\":true}");
        long addressId = num(address.body(), "id");
        Resp stolen = post("/api/orders/from-cart", otherToken, "{\"addressId\":" + addressId + "}");
        assertThat(stolen.status()).isEqualTo(404);
        assertThat(stolen.body()).contains("收货地址不存在");
        Resp stolenDirect = post("/api/orders", otherToken,
                "{\"addressId\":" + addressId + ",\"items\":[{\"productId\":" + productId + ",\"quantity\":1}]}");
        assertThat(stolenDirect.status()).isEqualTo(404);
        assertThat(stolenDirect.body()).contains("收货地址不存在");
    }

    @Test
    void authValidationAndPermissions() {
        // 未登录访问受保护接口
        assertThat(get("/api/cart", null).status()).isEqualTo(401);
        assertThat(get("/api/orders", null).status()).isEqualTo(401);
        assertThat(get("/api/auth/me", null).status()).isEqualTo(401);

        // 普通用户不能访问管理员接口
        String userToken = registerUser(unique("perm"));
        assertThat(get("/api/admin/products", userToken).status()).isEqualTo(403);
        assertThat(get("/api/admin/orders", userToken).status()).isEqualTo(403);
        assertThat(post("/api/admin/products", userToken,
                "{\"categoryId\":1,\"name\":\"x\",\"price\":1,\"stock\":1}").status()).isEqualTo(403);

        // 伪造/篡改令牌
        assertThat(get("/api/auth/me", userToken + "x").status()).isEqualTo(401);
        assertThat(get("/api/auth/me", "not-a-token").status()).isEqualTo(401);

        // 管理员可以访问
        String adminToken = adminToken();
        assertThat(get("/api/admin/products", adminToken).ok()).isTrue();
        assertThat(get("/api/admin/orders", adminToken).ok()).isTrue();

        // 登录失败与参数校验
        Resp badLogin = post("/api/auth/login", null, "{\"username\":\"admin\",\"password\":\"wrong\"}");
        assertThat(badLogin.status()).isEqualTo(401);
        assertThat(str(badLogin.body(), "message")).isEqualTo("用户名或密码错误");

        Resp shortPwd = post("/api/auth/register", null,
                "{\"username\":\"" + unique("short") + "\",\"password\":\"123\"}");
        assertThat(shortPwd.status()).isEqualTo(400);

        Resp badUsername = post("/api/auth/register", null, "{\"username\":\"a b\",\"password\":\"123456\"}");
        assertThat(badUsername.status()).isEqualTo(400);

        // 重复注册
        String existing = unique("dup");
        registerUser(existing);
        Resp duplicate = post("/api/auth/register", null,
                "{\"username\":\"" + existing + "\",\"password\":\"123456\"}");
        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(duplicate.body()).contains("用户名已被注册");

        // 非法 JSON
        Resp malformed = post("/api/auth/login", null, "{oops");
        assertThat(malformed.status()).isEqualTo(400);

        // 不存在的路径返回 404 JSON 而非 500
        Resp notFound = get("/api/not-exists", null);
        assertThat(notFound.status()).isEqualTo(404);
    }

    @Test
    void adminProductAndCategoryLifecycle() {
        String adminToken = adminToken();
        String userToken = registerUser(unique("life"));

        // 新建分类
        String categoryName = unique("测试分类");
        Resp category = post("/api/admin/categories", adminToken,
                "{\"name\":\"" + categoryName + "\",\"sortOrder\":99}");
        assertThat(category.ok()).as(category.body()).isTrue();
        long categoryId = num(category.body(), "id");

        // 在该分类下新建商品
        String productName = unique("生命周期商品");
        Resp created = post("/api/admin/products", adminToken,
                "{\"categoryId\":" + categoryId + ",\"name\":\"" + productName + "\",\"price\":88.00,\"stock\":9,\"imageUrl\":\"📦\"}");
        assertThat(created.ok()).as(created.body()).isTrue();
        long productId = num(created.body(), "id");
        assertThat(created.body()).contains("\"status\":\"ON_SALE\"").contains(categoryName);

        // 分类下有商品时不能删除
        Resp deleteCategoryBlocked = call(HttpMethod.DELETE, "/api/admin/categories/" + categoryId, adminToken, null);
        assertThat(deleteCategoryBlocked.status()).isEqualTo(409);
        assertThat(deleteCategoryBlocked.body()).contains("分类下存在商品");

        // 修改商品
        Resp updated = call(HttpMethod.PUT, "/api/admin/products/" + productId, adminToken,
                "{\"categoryId\":" + categoryId + ",\"name\":\"" + productName + "\",\"price\":66.60,\"stock\":12}");
        assertThat(updated.ok()).as(updated.body()).isTrue();
        assertThat(dec(updated.body(), "price")).isEqualByComparingTo("66.60");
        assertThat(num(updated.body(), "stock")).isEqualTo(12);

        // 下架后公开接口不可见、不能加购
        Resp offSale = post("/api/admin/products/" + productId + "/off-sale", adminToken, null);
        assertThat(offSale.ok()).as(offSale.body()).isTrue();
        assertThat(offSale.body()).contains("\"status\":\"OFF_SALE\"");
        assertThat(get("/api/products/" + productId, null).status()).isEqualTo(404);
        assertThat(get("/api/products?keyword=" + productName, null).body()).doesNotContain(productName);
        Resp addOffSale = post("/api/cart/items", userToken, "{\"productId\":" + productId + ",\"quantity\":1}");
        assertThat(addOffSale.status()).isEqualTo(409);
        assertThat(addOffSale.body()).contains("已下架");
        // 管理员列表仍能看到
        assertThat(get("/api/admin/products?status=OFF_SALE&keyword=" + productName, adminToken).body())
                .contains(productName);

        // 重新上架
        Resp onSale = post("/api/admin/products/" + productId + "/on-sale", adminToken, null);
        assertThat(onSale.ok()).isTrue();
        assertThat(onSale.body()).contains("\"status\":\"ON_SALE\"");

        // 删除商品后可以删除分类
        Resp deleted = call(HttpMethod.DELETE, "/api/admin/products/" + productId, adminToken, null);
        assertThat(deleted.ok()).as(deleted.body()).isTrue();
        assertThat(get("/api/admin/products/" + productId, adminToken).status()).isEqualTo(404);
        Resp deleteCategory = call(HttpMethod.DELETE, "/api/admin/categories/" + categoryId, adminToken, null);
        assertThat(deleteCategory.ok()).as(deleteCategory.body()).isTrue();

        // 分类名重复
        Resp dupCategory = post("/api/admin/categories", adminToken, "{\"name\":\"" + categoryName + "\"}");
        assertThat(dupCategory.ok()).isTrue(); // 刚才已删除，可重新创建
        long newId = num(dupCategory.body(), "id");
        Resp dupAgain = post("/api/admin/categories", adminToken, "{\"name\":\"" + categoryName + "\"}");
        assertThat(dupAgain.status()).isEqualTo(409);
        assertThat(call(HttpMethod.DELETE, "/api/admin/categories/" + newId, adminToken, null).ok()).isTrue();
    }

    @Test
    void addressBookManagement() {
        String token = registerUser(unique("addr"));
        // 第一条自动设为默认
        Resp first = post("/api/addresses", token,
                "{\"receiver\":\"王五\",\"phone\":\"13700137000\",\"detail\":\"广州市天河区测试路 3 号\"}");
        assertThat(first.ok()).as(first.body()).isTrue();
        long firstId = num(first.body(), "id");
        assertThat(first.body()).contains("\"defaulted\":true");

        // 第二条设为默认会取消第一条的默认
        Resp second = post("/api/addresses", token,
                "{\"receiver\":\"赵六\",\"phone\":\"13600136000\",\"detail\":\"深圳市南山区测试路 4 号\",\"defaulted\":true}");
        long secondId = num(second.body(), "id");
        Resp list = get("/api/addresses", token);
        assertThat(list.body()).contains("\"receiver\":\"赵六\",\"phone\":\"13600136000\",\"detail\":\"深圳市南山区测试路 4 号\",\"defaulted\":true");
        assertThat(list.body()).contains("\"receiver\":\"王五\",\"phone\":\"13700137000\",\"detail\":\"广州市天河区测试路 3 号\",\"defaulted\":false");

        // 手机号格式校验
        Resp badPhone = post("/api/addresses", token,
                "{\"receiver\":\"王五\",\"phone\":\"12345\",\"detail\":\"测试\"}");
        assertThat(badPhone.status()).isEqualTo(400);

        // 删除默认地址后自动补选默认
        assertThat(call(HttpMethod.DELETE, "/api/addresses/" + secondId, token, null).ok()).isTrue();
        assertThat(get("/api/addresses", token).body()).contains("\"defaulted\":true");

        // 不能删除别人的地址
        String otherToken = registerUser(unique("addr2"));
        assertThat(call(HttpMethod.DELETE, "/api/addresses/" + firstId, otherToken, null).status()).isEqualTo(404);
    }
}
