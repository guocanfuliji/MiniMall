package com.minimall.cart;

import com.minimall.common.BizException;
import com.minimall.common.ErrorCode;
import com.minimall.product.Product;
import com.minimall.product.ProductRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final ProductRepository productRepository;

    public CartService(CartRepository cartRepository, ProductRepository productRepository) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
    }

    public CartView getCart(long userId) {
        List<CartItemView> items = cartRepository.listViews(userId);
        int totalQuantity = items.stream().mapToInt(CartItemView::quantity).sum();
        BigDecimal totalAmount = items.stream()
                .filter(CartItemView::onSale)
                .map(CartItemView::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartView(items, totalQuantity, totalAmount, items.size());
    }

    @Transactional
    public CartView addItem(long userId, AddCartItemRequest request) {
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND));
        if (!product.onSale()) {
            throw new BizException(ErrorCode.PRODUCT_OFF_SALE, "商品「" + product.name() + "」已下架");
        }
        CartItem existing = cartRepository.findByUserAndProduct(userId, product.id()).orElse(null);
        if (existing == null) {
            ensureEnough(product, request.quantity());
            try {
                cartRepository.insert(userId, product.id(), request.quantity());
            } catch (DuplicateKeyException e) {
                // 并发加购同一商品：唯一键冲突后合并数量
                CartItem current = cartRepository.findByUserAndProduct(userId, product.id()).orElseThrow();
                int merged = current.quantity() + request.quantity();
                ensureQuantityLimit(merged);
                ensureEnough(product, merged);
                cartRepository.updateQuantity(current.id(), merged);
            }
        } else {
            int merged = existing.quantity() + request.quantity();
            ensureQuantityLimit(merged);
            ensureEnough(product, merged);
            cartRepository.updateQuantity(existing.id(), merged);
        }
        return getCart(userId);
    }

    @Transactional
    public CartView updateQuantity(long userId, long itemId, int quantity) {
        CartItem item = cartRepository.findByIdAndUser(itemId, userId)
                .orElseThrow(() -> new BizException(ErrorCode.CART_ITEM_NOT_FOUND));
        Product product = productRepository.findById(item.productId())
                .orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND));
        if (!product.onSale()) {
            throw new BizException(ErrorCode.PRODUCT_OFF_SALE, "商品「" + product.name() + "」已下架");
        }
        ensureEnough(product, quantity);
        cartRepository.updateQuantity(itemId, quantity);
        return getCart(userId);
    }

    @Transactional
    public CartView removeItem(long userId, long itemId) {
        if (cartRepository.deleteByIdAndUser(itemId, userId) == 0) {
            throw new BizException(ErrorCode.CART_ITEM_NOT_FOUND);
        }
        return getCart(userId);
    }

    @Transactional
    public CartView clear(long userId) {
        cartRepository.deleteByUser(userId);
        return getCart(userId);
    }

    private void ensureQuantityLimit(int quantity) {
        if (quantity > 99) {
            throw new BizException(ErrorCode.INVALID_PARAM, "单件商品购买数量不能超过 99");
        }
    }

    private void ensureEnough(Product product, int quantity) {
        if (quantity > product.stock()) {
            throw new BizException(ErrorCode.STOCK_NOT_ENOUGH,
                    "商品「" + product.name() + "」库存不足，当前仅剩 " + product.stock() + " 件");
        }
    }
}
