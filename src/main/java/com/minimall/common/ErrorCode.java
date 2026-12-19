package com.minimall.common;

import org.springframework.http.HttpStatus;

/**
 * 业务错误码：HTTP 语义 + 业务序号。
 */
public enum ErrorCode {

    INVALID_PARAM(40000, "请求参数不正确", HttpStatus.BAD_REQUEST),
    CART_EMPTY(40001, "购物车为空，无法结算", HttpStatus.BAD_REQUEST),

    UNAUTHORIZED(40100, "请先登录", HttpStatus.UNAUTHORIZED),
    LOGIN_FAILED(40101, "用户名或密码错误", HttpStatus.UNAUTHORIZED),

    FORBIDDEN(40300, "没有访问权限", HttpStatus.FORBIDDEN),

    PRODUCT_NOT_FOUND(40401, "商品不存在", HttpStatus.NOT_FOUND),
    CATEGORY_NOT_FOUND(40402, "分类不存在", HttpStatus.NOT_FOUND),
    CART_ITEM_NOT_FOUND(40403, "购物车商品不存在", HttpStatus.NOT_FOUND),
    ADDRESS_NOT_FOUND(40404, "收货地址不存在", HttpStatus.NOT_FOUND),
    ORDER_NOT_FOUND(40405, "订单不存在", HttpStatus.NOT_FOUND),

    ORDER_STATUS_INVALID(40901, "当前订单状态不允许该操作", HttpStatus.CONFLICT),
    STOCK_NOT_ENOUGH(40902, "商品库存不足", HttpStatus.CONFLICT),
    PRODUCT_OFF_SALE(40903, "商品已下架", HttpStatus.CONFLICT),
    USERNAME_EXISTS(40904, "用户名已被注册", HttpStatus.CONFLICT),
    CATEGORY_HAS_PRODUCTS(40905, "分类下存在商品，无法删除", HttpStatus.CONFLICT),
    CATEGORY_NAME_EXISTS(40906, "分类名称已存在", HttpStatus.CONFLICT),

    INTERNAL_ERROR(50000, "服务内部错误", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String message;
    private final HttpStatus status;

    ErrorCode(int code, String message, HttpStatus status) {
        this.code = code;
        this.message = message;
        this.status = status;
    }

    public int code() {
        return code;
    }

    public String message() {
        return message;
    }

    public HttpStatus status() {
        return status;
    }
}
