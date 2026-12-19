package com.minimall.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ProductRequest(
        @NotNull(message = "不能为空") Long categoryId,

        @NotBlank(message = "不能为空")
        @Size(max = 100, message = "长度不能超过 100 位")
        String name,

        @Size(max = 200, message = "长度不能超过 200 位")
        String subtitle,

        @Size(max = 5000, message = "长度不能超过 5000 位")
        String description,

        @NotNull(message = "不能为空")
        @DecimalMin(value = "0.01", message = "必须大于 0")
        @Digits(integer = 8, fraction = 2, message = "最多 8 位整数、2 位小数")
        BigDecimal price,

        @NotNull(message = "不能为空")
        @Min(value = 0, message = "不能小于 0")
        Integer stock,

        @Size(max = 500, message = "长度不能超过 500 位")
        String imageUrl
) {
}
