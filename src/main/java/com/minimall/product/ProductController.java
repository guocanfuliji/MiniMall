package com.minimall.product;

import com.minimall.common.ApiResult;
import com.minimall.common.PageResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ApiResult<PageResult<ProductSummary>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false, defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ApiResult.ok(productService.listPublished(keyword, categoryId, sort, page, size));
    }

    @GetMapping("/{id}")
    public ApiResult<ProductView> detail(@PathVariable long id) {
        return ApiResult.ok(productService.getPublished(id));
    }
}
