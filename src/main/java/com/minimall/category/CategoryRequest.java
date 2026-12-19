package com.minimall.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "不能为空")
        @Size(max = 50, message = "长度不能超过 50 位")
        String name,

        Integer sortOrder
) {
}
