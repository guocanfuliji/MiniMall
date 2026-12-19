package com.minimall.cart;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddCartItemRequest(
        @NotNull(message = "不能为空") Long productId,
        @NotNull(message = "不能为空") @Min(value = 1, message = "至少为 1") @Max(value = 99, message = "最多为 99") Integer quantity
) {
}
