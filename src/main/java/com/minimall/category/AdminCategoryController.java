package com.minimall.category;

import com.minimall.common.ApiResult;
import com.minimall.common.RequireAdmin;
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
@RequestMapping("/api/admin/categories")
@RequireAdmin
public class AdminCategoryController {

    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public ApiResult<List<Category>> list() {
        return ApiResult.ok(categoryService.list());
    }

    @PostMapping
    public ApiResult<Category> create(@Valid @RequestBody CategoryRequest request) {
        return ApiResult.ok(categoryService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResult<Category> update(@PathVariable long id, @Valid @RequestBody CategoryRequest request) {
        return ApiResult.ok(categoryService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResult<Void> delete(@PathVariable long id) {
        categoryService.delete(id);
        return ApiResult.ok();
    }
}
