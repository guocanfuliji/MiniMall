package com.minimall.cart;

import com.minimall.common.ApiResult;
import com.minimall.common.LoginUser;
import com.minimall.common.RequireLogin;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@RequireLogin
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ApiResult<CartView> get(LoginUser loginUser) {
        return ApiResult.ok(cartService.getCart(loginUser.id()));
    }

    @PostMapping("/items")
    public ApiResult<CartView> add(LoginUser loginUser,
                                   @Valid @RequestBody AddCartItemRequest request) {
        return ApiResult.ok(cartService.addItem(loginUser.id(), request));
    }

    @PutMapping("/items/{id}")
    public ApiResult<CartView> update(LoginUser loginUser, @PathVariable long id,
                                      @Valid @RequestBody UpdateCartItemRequest request) {
        return ApiResult.ok(cartService.updateQuantity(loginUser.id(), id, request.quantity()));
    }

    @DeleteMapping("/items/{id}")
    public ApiResult<CartView> remove(LoginUser loginUser, @PathVariable long id) {
        return ApiResult.ok(cartService.removeItem(loginUser.id(), id));
    }

    @DeleteMapping
    public ApiResult<CartView> clear(LoginUser loginUser) {
        return ApiResult.ok(cartService.clear(loginUser.id()));
    }
}
