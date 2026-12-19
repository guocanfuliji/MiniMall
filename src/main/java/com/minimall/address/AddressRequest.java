package com.minimall.address;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank(message = "不能为空")
        @Size(max = 50, message = "长度不能超过 50 位")
        String receiver,

        @NotBlank(message = "不能为空")
        @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
        String phone,

        @NotBlank(message = "不能为空")
        @Size(max = 200, message = "长度不能超过 200 位")
        String detail,

        Boolean defaulted
) {
}
