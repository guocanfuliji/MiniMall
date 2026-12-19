package com.minimall.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 下单请求。收货信息二选一：
 * 1) addressId：使用地址簿中的地址；
 * 2) receiver + phone + address：直接填写收货信息。
 * items 仅用于「立即购买」，购物车结算接口会忽略它。
 */
public record CreateOrderRequest(
        Long addressId,
        @Size(max = 50, message = "长度不能超过 50 位") String receiver,
        @Size(max = 20, message = "长度不能超过 20 位") String phone,
        @Size(max = 255, message = "长度不能超过 255 位") String address,
        @Size(max = 255, message = "长度不能超过 255 位") String remark,
        @Size(max = 50, message = "单次下单商品种类不能超过 50") @Valid List<OrderItemRequest> items
) {
}
