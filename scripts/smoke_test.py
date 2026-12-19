#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
MiniMall 端到端冒烟测试（仅依赖 Python 标准库）。
用法：先启动应用，再执行  python scripts/smoke_test.py [base_url]
默认 base_url 为 http://127.0.0.1:8080
"""
import json
import sys
import time
import urllib.error
import urllib.request

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8080").rstrip("/")
passed = 0


def call(method, path, token=None, body=None):
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, method=method)
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req) as resp:
            raw = resp.read().decode("utf-8")
            return resp.status, json.loads(raw) if raw else None
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8")
        return e.code, (json.loads(raw) if raw else None)


def check(name, condition, extra=""):
    global passed
    if not condition:
        print("FAIL  %s  %s" % (name, extra))
        sys.exit(1)
    passed += 1
    print("PASS  %s" % name)


def main():
    suffix = str(int(time.time() * 1000) % 10_000_000)
    username = "smoke" + suffix

    # 1. 注册 / 登录 / 当前用户
    status, res = call("POST", "/api/auth/register",
                       body={"username": username, "password": "pass123456", "nickname": "冒烟测试"})
    check("注册新用户", status == 200 and res["code"] == 0, res)
    token = res["data"]["token"]

    status, res = call("GET", "/api/auth/me", token)
    check("获取当前用户", status == 200 and res["data"]["username"] == username, res)

    status, res = call("POST", "/api/auth/login", body={"username": "admin", "password": "Admin@123"})
    check("管理员登录", status == 200 and res["data"]["user"]["role"] == "ADMIN", res)
    admin_token = res["data"]["token"]

    status, res = call("POST", "/api/auth/login", body={"username": username, "password": "wrong-pass"})
    check("错误密码被拒绝(401)", status == 401 and res["code"] == 40101, res)

    # 2. 分类与商品
    status, res = call("GET", "/api/categories")
    check("分类列表", status == 200 and len(res["data"]) >= 5, res)
    category_id = res["data"][0]["id"]

    product_name = "冒烟测试商品-" + suffix
    status, res = call("POST", "/api/admin/products", admin_token, {
        "categoryId": category_id, "name": product_name, "subtitle": "端到端验证",
        "description": "由 smoke_test.py 创建", "price": 19.90, "stock": 3, "imageUrl": "🧪"})
    check("管理员创建商品", status == 200 and res["data"]["status"] == "ON_SALE", res)
    product_id = res["data"]["id"]

    status, res = call("GET", "/api/products?keyword=" + urllib.request.quote(product_name))
    check("关键词搜索命中", status == 200 and res["data"]["total"] == 1, res)

    status, res = call("GET", "/api/products/%d" % product_id)
    check("商品详情", status == 200 and res["data"]["stock"] == 3 and float(res["data"]["price"]) == 19.90, res)

    status, res = call("POST", "/api/admin/products", token, {
        "categoryId": category_id, "name": "无权创建", "price": 1, "stock": 1})
    check("普通用户访问管理接口被拒(403)", status == 403, res)

    # 3. 购物车
    status, res = call("POST", "/api/cart/items", token, {"productId": product_id, "quantity": 2})
    check("加入购物车", status == 200 and res["data"]["totalQuantity"] == 2, res)
    cart_item_id = res["data"]["items"][0]["id"]

    status, res = call("PUT", "/api/cart/items/%d" % cart_item_id, token, {"quantity": 3})
    check("修改购物车数量", status == 200 and res["data"]["totalQuantity"] == 3
          and abs(float(res["data"]["totalAmount"]) - 59.70) < 1e-6, res)

    # 4. 地址与购物车结算
    status, res = call("POST", "/api/addresses", token, {
        "receiver": "冒烟测试员", "phone": "13800138000", "detail": "杭州市西湖区测试路 9 号", "defaulted": True})
    check("新增收货地址", status == 200 and res["data"]["defaulted"] is True, res)
    address_id = res["data"]["id"]

    status, res = call("POST", "/api/orders/from-cart", token, {"addressId": address_id, "remark": "smoke"})
    check("购物车结算下单", status == 200 and res["data"]["status"] == "PENDING_PAYMENT"
          and abs(float(res["data"]["totalAmount"]) - 59.70) < 1e-6, res)
    order_id = res["data"]["id"]
    order_no = res["data"]["orderNo"]

    status, res = call("GET", "/api/cart", token)
    check("下单后购物车清空", status == 200 and res["data"]["totalQuantity"] == 0, res)

    status, res = call("GET", "/api/products/%d" % product_id)
    check("下单后库存扣减", status == 200 and res["data"]["stock"] == 0, res)

    # 5. 库存不足、状态流转与权限
    status, res = call("POST", "/api/orders", token, {
        "receiver": "冒烟测试员", "phone": "13800138000", "address": "杭州市西湖区测试路 9 号",
        "items": [{"productId": product_id, "quantity": 1}]})
    check("库存不足下单失败(409)", status == 409 and res["code"] == 40902, res)

    status, res = call("POST", "/api/orders/%d/pay" % order_id, token)
    check("模拟支付", status == 200 and res["data"]["status"] == "PAID" and res["data"]["paidAt"], res)

    status, res = call("POST", "/api/orders/%d/cancel" % order_id, token)
    check("已支付订单不可取消(409)", status == 409 and res["code"] == 40901, res)

    status, res = call("POST", "/api/admin/orders/%d/ship" % order_id, admin_token)
    check("管理员发货", status == 200 and res["data"]["status"] == "SHIPPED", res)

    status, res = call("POST", "/api/orders/%d/confirm" % order_id, token)
    check("确认收货", status == 200 and res["data"]["status"] == "COMPLETED" and res["data"]["completedAt"], res)

    status, res = call("GET", "/api/products/%d" % product_id)
    check("支付后销量累加", status == 200 and res["data"]["sales"] == 3, res)

    status, res = call("GET", "/api/orders?status=COMPLETED", token)
    check("订单列表按状态筛选", status == 200 and res["data"]["total"] == 1
          and res["data"]["items"][0]["orderNo"] == order_no, res)

    # 6. 取消订单归还库存
    status, res = call("POST", "/api/admin/products", admin_token, {
        "categoryId": category_id, "name": "冒烟取消商品-" + suffix, "price": 5.00, "stock": 2})
    cancel_product_id = res["data"]["id"]
    status, res = call("POST", "/api/orders", token, {
        "receiver": "冒烟测试员", "phone": "13800138000", "address": "杭州市西湖区测试路 9 号",
        "items": [{"productId": cancel_product_id, "quantity": 2}]})
    check("立即购买下单", status == 200 and res["data"]["status"] == "PENDING_PAYMENT", res)
    cancel_order_id = res["data"]["id"]
    status, res = call("POST", "/api/orders/%d/cancel" % cancel_order_id, token)
    check("取消待支付订单", status == 200 and res["data"]["status"] == "CANCELLED", res)
    status, res = call("GET", "/api/products/%d" % cancel_product_id)
    check("取消后库存归还", status == 200 and res["data"]["stock"] == 2, res)

    # 7. 下架与删除
    status, res = call("POST", "/api/admin/products/%d/off-sale" % cancel_product_id, admin_token)
    check("商品下架", status == 200 and res["data"]["status"] == "OFF_SALE", res)
    status, res = call("GET", "/api/products/%d" % cancel_product_id)
    check("下架商品公开不可见(404)", status == 404, res)

    print("\n全部 %d 项检查通过 ✅" % passed)


if __name__ == "__main__":
    main()
