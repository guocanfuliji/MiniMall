package com.minimall.order;

import com.minimall.common.ApiResult;
import com.minimall.common.LoginUser;
import com.minimall.common.PageResult;
import com.minimall.common.RequireLogin;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequireLogin
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /**
     * 立即购买：按请求中的 items 下单。
     */
    @PostMapping
    public ApiResult<OrderView> create(LoginUser loginUser, @Valid @RequestBody CreateOrderRequest request) {
        return ApiResult.ok(orderService.create(loginUser.id(), request, false));
    }

    /**
     * 购物车结算：使用购物车中全部商品下单，成功后清空购物车。
     */
    @PostMapping("/from-cart")
    public ApiResult<OrderView> createFromCart(LoginUser loginUser, @Valid @RequestBody CreateOrderRequest request) {
        return ApiResult.ok(orderService.create(loginUser.id(), request, true));
    }

    @GetMapping
    public ApiResult<PageResult<OrderView>> list(LoginUser loginUser,
                                                 @RequestParam(required = false) String status,
                                                 @RequestParam(defaultValue = "1") int page,
                                                 @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(orderService.listByUser(loginUser.id(), status, page, size));
    }

    @GetMapping("/{id}")
    public ApiResult<OrderView> detail(LoginUser loginUser, @PathVariable long id) {
        return ApiResult.ok(orderService.getForUser(loginUser.id(), id));
    }

    @PostMapping("/{id}/pay")
    public ApiResult<OrderView> pay(LoginUser loginUser, @PathVariable long id) {
        return ApiResult.ok(orderService.pay(loginUser.id(), id));
    }

    @PostMapping("/{id}/cancel")
    public ApiResult<OrderView> cancel(LoginUser loginUser, @PathVariable long id) {
        return ApiResult.ok(orderService.cancel(loginUser.id(), id));
    }

    @PostMapping("/{id}/confirm")
    public ApiResult<OrderView> confirm(LoginUser loginUser, @PathVariable long id) {
        return ApiResult.ok(orderService.confirm(loginUser.id(), id));
    }
}
