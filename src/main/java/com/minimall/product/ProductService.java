package com.minimall.product;

import com.minimall.cart.CartRepository;
import com.minimall.category.CategoryRepository;
import com.minimall.common.BizException;
import com.minimall.common.ErrorCode;
import com.minimall.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final CartRepository cartRepository;

    public ProductService(ProductRepository productRepository, CategoryRepository categoryRepository,
                          CartRepository cartRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.cartRepository = cartRepository;
    }

    public PageResult<ProductSummary> listPublished(String keyword, Long categoryId, String sort, int page, int size) {
        return productRepository.search(keyword, categoryId, ProductStatus.ON_SALE.name(), sort, page, size);
    }

    public ProductView getPublished(long id) {
        ProductView view = productRepository.findView(id)
                .orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND));
        if (!ProductStatus.ON_SALE.name().equals(view.status())) {
            throw new BizException(ErrorCode.PRODUCT_NOT_FOUND);
        }
        return view;
    }

    public PageResult<ProductSummary> listForAdmin(String keyword, Long categoryId, String status, String sort,
                                                   int page, int size) {
        return productRepository.search(keyword, categoryId, normalizeStatus(status), sort, page, size);
    }

    public ProductView getForAdmin(long id) {
        return productRepository.findView(id)
                .orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND));
    }

    @Transactional
    public ProductView create(ProductRequest request) {
        requireCategory(request.categoryId());
        String subtitle = request.subtitle() == null ? "" : request.subtitle().trim();
        String description = request.description() == null ? "" : request.description().trim();
        String imageUrl = request.imageUrl() == null ? "" : request.imageUrl().trim();
        long id = productRepository.insert(request.categoryId(), request.name().trim(), subtitle, description,
                request.price(), request.stock(), imageUrl, ProductStatus.ON_SALE.name());
        return getForAdmin(id);
    }

    @Transactional
    public ProductView update(long id, ProductRequest request) {
        productRepository.findById(id).orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND));
        requireCategory(request.categoryId());
        String subtitle = request.subtitle() == null ? "" : request.subtitle().trim();
        String description = request.description() == null ? "" : request.description().trim();
        String imageUrl = request.imageUrl() == null ? "" : request.imageUrl().trim();
        productRepository.update(id, request.categoryId(), request.name().trim(), subtitle, description,
                request.price(), request.stock(), imageUrl);
        return getForAdmin(id);
    }

    @Transactional
    public ProductView changeStatus(long id, boolean onSale) {
        productRepository.findById(id).orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND));
        productRepository.updateStatus(id, onSale ? ProductStatus.ON_SALE.name() : ProductStatus.OFF_SALE.name());
        return getForAdmin(id);
    }

    @Transactional
    public void delete(long id) {
        productRepository.findById(id).orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND));
        productRepository.delete(id);
        cartRepository.deleteByProduct(id);
    }

    private void requireCategory(long categoryId) {
        if (categoryRepository.findById(categoryId).isEmpty()) {
            throw new BizException(ErrorCode.CATEGORY_NOT_FOUND);
        }
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return ProductStatus.valueOf(status).name();
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.INVALID_PARAM, "商品状态不合法");
        }
    }
}
