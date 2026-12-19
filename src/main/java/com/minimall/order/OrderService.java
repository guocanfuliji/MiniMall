package com.minimall.order;

import com.minimall.address.Address;
import com.minimall.address.AddressService;
import com.minimall.cart.CartItem;
import com.minimall.cart.CartRepository;
import com.minimall.common.BizException;
import com.minimall.common.ErrorCode;
import com.minimall.common.PageResult;
import com.minimall.product.Product;
import com.minimall.product.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class OrderService {

    private static final int MAX_ITEM_KINDS = 50;
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final DateTimeFormatter ORDER_NO_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final CartRepository cartRepository;
    private final AddressService addressService;

    public OrderService(OrderRepository orderRepository, ProductRepository productRepository,
                        CartRepository cartRepository, AddressService addressService) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.cartRepository = cartRepository;
        this.addressService = addressService;
    }

    private record Shipping(String receiver, String phone, String address) {
    }

    private record OrderLine(Product product, int quantity, BigDecimal subtotal) {
    }

    /**
     * 创建订单（事务）：校验商品 -> 原子扣库存 -> 写订单与明细快照 -> 清空购物车。
     * 任何一步失败都会整体回滚，不会出现「扣了库存却没订单」的情况。
     */
    @Transactional
    public OrderView create(long userId, CreateOrderRequest request, boolean fromCart) {
        Shipping shipping = resolveShipping(userId, request);
        String remark = request.remark() == null ? "" : request.remark().trim();

        // TreeMap 按 productId 升序处理，保证多商品并发下单时加锁顺序一致，降低死锁概率
        Map<Long, Integer> quantities = new TreeMap<>();
        if (fromCart) {
            for (CartItem item : cartRepository.findItemsByUser(userId)) {
                quantities.merge(item.productId(), item.quantity(), Integer::sum);
            }
            if (quantities.isEmpty()) {
                throw new BizException(ErrorCode.CART_EMPTY);
            }
        } else {
            if (request.items() == null || request.items().isEmpty()) {
                throw new BizException(ErrorCode.INVALID_PARAM, "请选择要购买的商品");
            }
            if (request.items().size() > MAX_ITEM_KINDS) {
                throw new BizException(ErrorCode.INVALID_PARAM, "单次下单商品种类不能超过 " + MAX_ITEM_KINDS);
            }
            for (OrderItemRequest item : request.items()) {
                quantities.merge(item.productId(), item.quantity(), Integer::sum);
            }
            for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
                if (entry.getValue() > 99) {
                    throw new BizException(ErrorCode.INVALID_PARAM, "单件商品购买数量不能超过 99");
                }
            }
        }
        if (quantities.size() > MAX_ITEM_KINDS) {
            throw new BizException(ErrorCode.INVALID_PARAM, "单次下单商品种类不能超过 " + MAX_ITEM_KINDS);
        }

        List<OrderLine> lines = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            long productId = entry.getKey();
            int quantity = entry.getValue();
            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND));
            if (!product.onSale()) {
                throw new BizException(ErrorCode.PRODUCT_OFF_SALE, "商品「" + product.name() + "」已下架");
            }
            if (product.stock() < quantity) {
                throw new BizException(ErrorCode.STOCK_NOT_ENOUGH,
                        "商品「" + product.name() + "」库存不足，当前仅剩 " + product.stock() + " 件");
            }
            // 防超卖关键：带库存条件的原子更新，影响行数为 0 说明被并发抢完了
            if (productRepository.deductStock(productId, quantity) == 0) {
                Product latest = productRepository.findById(productId)
                        .orElseThrow(() -> new BizException(ErrorCode.PRODUCT_NOT_FOUND));
                if (!latest.onSale()) {
                    throw new BizException(ErrorCode.PRODUCT_OFF_SALE, "商品「" + latest.name() + "」已下架");
                }
                throw new BizException(ErrorCode.STOCK_NOT_ENOUGH, "商品「" + latest.name() + "」库存不足");
            }
            BigDecimal subtotal = product.price().multiply(BigDecimal.valueOf(quantity))
                    .setScale(2, RoundingMode.HALF_UP);
            lines.add(new OrderLine(product, quantity, subtotal));
            totalAmount = totalAmount.add(subtotal);
        }
        totalAmount = totalAmount.setScale(2, RoundingMode.HALF_UP);

        LocalDateTime now = LocalDateTime.now();
        String orderNo = nextOrderNo(now);
        long orderId = orderRepository.insertOrder(orderNo, userId, OrderStatus.PENDING_PAYMENT.name(),
                totalAmount, shipping.receiver(), shipping.phone(), shipping.address(), remark, now);
        for (OrderLine line : lines) {
            orderRepository.insertOrderItem(orderId, line.product().id(), line.product().name(),
                    line.product().imageUrl(), line.product().price(), line.quantity(), line.subtotal());
        }
        if (fromCart) {
            cartRepository.deleteByUser(userId);
        }
        return detailOf(orderId, userId, false);
    }

    /**
     * 模拟支付：待支付 -> 待发货，同时累加商品销量。
     */
    @Transactional
    public OrderView pay(long userId, long orderId) {
        LocalDateTime now = LocalDateTime.now();
        if (orderRepository.markPaid(orderId, userId, now) == 0) {
            throw transitionError(orderId, userId, false, "支付");
        }
        for (OrderItem item : orderRepository.findItemsByOrderId(orderId)) {
            productRepository.increaseSales(item.productId(), item.quantity());
        }
        return detailOf(orderId, userId, false);
    }

    /**
     * 取消订单（仅待支付）：状态 CAS 更新成功后归还库存，避免重复归还。
     */
    @Transactional
    public OrderView cancel(long userId, long orderId) {
        LocalDateTime now = LocalDateTime.now();
        if (orderRepository.markCancelled(orderId, userId, now) == 0) {
            throw transitionError(orderId, userId, false, "取消");
        }
        for (OrderItem item : orderRepository.findItemsByOrderId(orderId)) {
            productRepository.restoreStock(item.productId(), item.quantity());
        }
        return detailOf(orderId, userId, false);
    }

    /**
     * 确认收货（仅待收货）。
     */
    @Transactional
    public OrderView confirm(long userId, long orderId) {
        LocalDateTime now = LocalDateTime.now();
        if (orderRepository.markCompleted(orderId, userId, now) == 0) {
            throw transitionError(orderId, userId, false, "确认收货");
        }
        return detailOf(orderId, userId, false);
    }

    /**
     * 管理员发货（仅待发货）。
     */
    @Transactional
    public OrderView ship(long orderId) {
        LocalDateTime now = LocalDateTime.now();
        if (orderRepository.markShipped(orderId, now) == 0) {
            Order order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new BizException(ErrorCode.ORDER_NOT_FOUND));
            throw new BizException(ErrorCode.ORDER_STATUS_INVALID,
                    "订单当前状态为「" + order.statusEnum().label() + "」，无法发货");
        }
        return detailOf(orderId, 0, true);
    }

    public PageResult<OrderView> listByUser(long userId, String status, int page, int size) {
        OrderStatus orderStatus = parseStatus(status);
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 50);
        long total = orderRepository.countByUser(userId, orderStatus);
        List<Order> orders = orderRepository.pageByUser(userId, orderStatus, safeSize, (long) (safePage - 1) * safeSize);
        return PageResult.of(assemble(orders), total, safePage, safeSize);
    }

    public OrderView getForUser(long userId, long orderId) {
        return detailOf(orderId, userId, false);
    }

    public PageResult<OrderView> listAll(String status, int page, int size) {
        OrderStatus orderStatus = parseStatus(status);
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(size, 1), 50);
        long total = orderRepository.countAll(orderStatus);
        List<Order> orders = orderRepository.pageAll(orderStatus, safeSize, (long) (safePage - 1) * safeSize);
        return PageResult.of(assemble(orders), total, safePage, safeSize);
    }

    public OrderView getForAdmin(long orderId) {
        return detailOf(orderId, 0, true);
    }

    private Shipping resolveShipping(long userId, CreateOrderRequest request) {
        if (request.addressId() != null) {
            Address address = addressService.get(userId, request.addressId());
            return new Shipping(address.receiver(), address.phone(), address.detail());
        }
        String receiver = request.receiver() == null ? "" : request.receiver().trim();
        String phone = request.phone() == null ? "" : request.phone().trim();
        String address = request.address() == null ? "" : request.address().trim();
        if (receiver.isEmpty() || phone.isEmpty() || address.isEmpty()) {
            throw new BizException(ErrorCode.INVALID_PARAM, "请填写完整的收货人、手机号和收货地址");
        }
        if (!PHONE_PATTERN.matcher(phone).matches()) {
            throw new BizException(ErrorCode.INVALID_PARAM, "手机号格式不正确");
        }
        return new Shipping(receiver, phone, address);
    }

    private OrderView detailOf(long orderId, long userId, boolean admin) {
        Order order = (admin ? orderRepository.findById(orderId) : orderRepository.findByIdAndUser(orderId, userId))
                .orElseThrow(() -> new BizException(ErrorCode.ORDER_NOT_FOUND));
        return OrderView.of(order, orderRepository.findItemsByOrderId(orderId));
    }

    private List<OrderView> assemble(List<Order> orders) {
        if (orders.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = orders.stream().map(Order::id).toList();
        Map<Long, List<OrderItem>> grouped = orderRepository.findItemsByOrderIds(orderIds).stream()
                .collect(Collectors.groupingBy(OrderItem::orderId, LinkedHashMap::new, Collectors.toList()));
        return orders.stream()
                .map(order -> OrderView.of(order, grouped.getOrDefault(order.id(), List.of())))
                .toList();
    }

    private BizException transitionError(long orderId, long userId, boolean admin, String action) {
        Order order = (admin ? orderRepository.findById(orderId) : orderRepository.findByIdAndUser(orderId, userId))
                .orElse(null);
        if (order == null) {
            return new BizException(ErrorCode.ORDER_NOT_FOUND);
        }
        return new BizException(ErrorCode.ORDER_STATUS_INVALID,
                "订单当前状态为「" + order.statusEnum().label() + "」，无法" + action);
    }

    private OrderStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return OrderStatus.valueOf(status);
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.INVALID_PARAM, "订单状态不合法");
        }
    }

    private String nextOrderNo(LocalDateTime now) {
        return now.format(ORDER_NO_TIME) + String.format("%04d", ThreadLocalRandom.current().nextInt(10_000));
    }
}
