package com.minimall.product;

import com.minimall.common.ApiResult;
import com.minimall.common.PageResult;
import com.minimall.common.RequireAdmin;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/products")
@RequireAdmin
public class AdminProductController {

    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ApiResult<PageResult<ProductSummary>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false, defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResult.ok(productService.listForAdmin(keyword, categoryId, status, sort, page, size));
    }

    @GetMapping("/{id}")
    public ApiResult<ProductView> detail(@PathVariable long id) {
        return ApiResult.ok(productService.getForAdmin(id));
    }

    @PostMapping
    public ApiResult<ProductView> create(@Valid @RequestBody ProductRequest request) {
        return ApiResult.ok(productService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResult<ProductView> update(@PathVariable long id, @Valid @RequestBody ProductRequest request) {
        return ApiResult.ok(productService.update(id, request));
    }

    @PostMapping("/{id}/on-sale")
    public ApiResult<ProductView> onSale(@PathVariable long id) {
        return ApiResult.ok(productService.changeStatus(id, true));
    }

    @PostMapping("/{id}/off-sale")
    public ApiResult<ProductView> offSale(@PathVariable long id) {
        return ApiResult.ok(productService.changeStatus(id, false));
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable long id) {
        productService.delete(id);
        return ApiResult.ok();
    }
}
