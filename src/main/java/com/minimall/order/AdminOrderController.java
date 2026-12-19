package com.minimall.order;

import com.minimall.common.ApiResult;
import com.minimall.common.PageResult;
import com.minimall.common.RequireAdmin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/orders")
@RequireAdmin
public class AdminOrderController {

    private final OrderService orderService;

    public AdminOrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public ApiResult<PageResult<OrderView>> list(@RequestParam(required = false) String status,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(orderService.listAll(status, page, size));
    }

    @GetMapping("/{id}")
    public ApiResult<OrderView> detail(@PathVariable long id) {
        return ApiResult.ok(orderService.getForAdmin(id));
    }

    @PostMapping("/{id}/ship")
    public ApiResult<OrderView> ship(@PathVariable long id) {
        return ApiResult.ok(orderService.ship(id));
    }
}
