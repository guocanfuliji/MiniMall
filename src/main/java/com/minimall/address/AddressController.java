package com.minimall.address;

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

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequireLogin
public class AddressController {

    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    @GetMapping
    public ApiResult<List<Address>> list(LoginUser loginUser) {
        return ApiResult.ok(addressService.list(loginUser.id()));
    }

    @PostMapping
    public ApiResult<Address> create(LoginUser loginUser, @Valid @RequestBody AddressRequest request) {
        return ApiResult.ok(addressService.create(loginUser.id(), request));
    }

    @PutMapping("/{id}")
    public ApiResult<Address> update(LoginUser loginUser, @PathVariable long id,
                                     @Valid @RequestBody AddressRequest request) {
        return ApiResult.ok(addressService.update(loginUser.id(), id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(LoginUser loginUser, @PathVariable long id) {
        addressService.delete(loginUser.id(), id);
        return ApiResult.ok();
    }
}
