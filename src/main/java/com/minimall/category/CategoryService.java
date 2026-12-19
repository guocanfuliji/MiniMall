package com.minimall.category;

import com.minimall.common.BizException;
import com.minimall.common.ErrorCode;
import com.minimall.product.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    public List<Category> list() {
        return categoryRepository.findAll();
    }

    public Category get(long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new BizException(ErrorCode.CATEGORY_NOT_FOUND));
    }

    @Transactional
    public Category create(CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.findByName(name).isPresent()) {
            throw new BizException(ErrorCode.CATEGORY_NAME_EXISTS);
        }
        int sortOrder = request.sortOrder() == null ? 0 : request.sortOrder();
        long id = categoryRepository.insert(name, sortOrder);
        return get(id);
    }

    @Transactional
    public Category update(long id, CategoryRequest request) {
        get(id);
        String name = request.name().trim();
        categoryRepository.findByName(name).ifPresent(existing -> {
            if (existing.id() != id) {
                throw new BizException(ErrorCode.CATEGORY_NAME_EXISTS);
            }
        });
        int sortOrder = request.sortOrder() == null ? 0 : request.sortOrder();
        categoryRepository.update(id, name, sortOrder);
        return get(id);
    }

    @Transactional
    public void delete(long id) {
        get(id);
        if (productRepository.countByCategory(id) > 0) {
            throw new BizException(ErrorCode.CATEGORY_HAS_PRODUCTS);
        }
        categoryRepository.delete(id);
    }
}
