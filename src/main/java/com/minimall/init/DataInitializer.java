package com.minimall.init;

import com.minimall.category.CategoryRepository;
import com.minimall.common.PasswordHasher;
import com.minimall.common.Roles;
import com.minimall.product.ProductRepository;
import com.minimall.product.ProductStatus;
import com.minimall.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 首次启动时写入演示数据（仅当对应表为空时执行，不会覆盖已有数据）。
 * 演示账号：管理员 admin / Admin@123，普通用户 demo / Demo@123。
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public DataInitializer(UserRepository userRepository, CategoryRepository categoryRepository,
                           ProductRepository productRepository) {
        this.userRepository = userRepository;
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        initUsers();
        initCategoriesAndProducts();
    }

    private void initUsers() {
        if (userRepository.count() > 0) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        userRepository.insert("admin", PasswordHasher.hash("Admin@123"), "管理员", Roles.ADMIN, now);
        userRepository.insert("demo", PasswordHasher.hash("Demo@123"), "体验用户", Roles.USER, now);
        log.info("已初始化演示账号：管理员 admin / Admin@123，普通用户 demo / Demo@123");
    }

    private void initCategoriesAndProducts() {
        if (categoryRepository.count() > 0 || productRepository.count() > 0) {
            return;
        }
        long digital = categoryRepository.insert("数码影音", 1);
        long home = categoryRepository.insert("家居生活", 2);
        long clothing = categoryRepository.insert("服饰鞋包", 3);
        long food = categoryRepository.insert("食品饮料", 4);
        long books = categoryRepository.insert("图书文创", 5);

        String onSale = ProductStatus.ON_SALE.name();
        insertProduct(digital, "无线降噪耳机 Pro", "40 小时续航 · 主动降噪", "🎧",
                "双馈主动降噪，40mm 动圈单元，支持蓝牙 5.4 与双设备连接；单次充电续航 40 小时，快充 10 分钟听歌 4 小时。", "599.00", 120, onSale);
        insertProduct(digital, "机械键盘 K87", "热插拔轴体 · 三模连接", "⌨️",
                "87 键紧凑布局，支持有线 / 2.4G / 蓝牙三模连接，全键热插拔，原厂高度 PBT 键帽，Gasket 结构手感柔弹。", "329.00", 80, onSale);
        insertProduct(digital, "迷你充电宝 20000mAh", "双向快充 · 轻巧便携", "🔋",
                "20000mAh 大容量，支持 22.5W 双向快充，可同时为手机与耳机充电，自带数显电量，符合航空携带标准。", "129.00", 200, onSale);
        insertProduct(digital, "智能手表 Fit 3", "血氧监测 · 14 天续航", "⌚",
                "1.6 英寸 AMOLED 屏幕，支持心率、血氧、睡眠监测与 100+ 运动模式，典型使用续航 14 天，5ATM 防水。", "499.00", 60, onSale);

        insertProduct(home, "北欧落地灯", "三档调光 · 暖光氛围", "💡",
                "极简北欧设计，亚麻灯罩柔化光线，脚踏三档调光，适合客厅阅读角与卧室氛围照明，E27 通用灯头。", "259.00", 45, onSale);
        insertProduct(home, "陶瓷马克杯", "手工釉面 · 350ml", "🥛",
                "高温烧制陶瓷，手工窑变釉面每一只都略有不同，350ml 容量，可进微波炉与洗碗机。", "39.90", 300, onSale);
        insertProduct(home, "香薰加湿器", "静音雾化 · 七彩夜灯", "💧",
                "300ml 水箱，超声波静音雾化，支持定时与缺水断电保护，内置七彩呼吸夜灯，可加入精油使用。", "159.00", 90, onSale);

        insertProduct(clothing, "纯棉基础 T 恤", "260g 重磅 · 多色可选", "👕",
                "260g 精梳棉，厚实不透，领口双层加固不易变形，落肩版型，日常百搭，提供黑 / 白 / 灰三色。", "79.00", 500, onSale);
        insertProduct(clothing, "轻量运动跑鞋", "缓震回弹 · 透气网面", "👟",
                "单只约 230g，高弹中底缓震回弹，一体织透气鞋面，适合日常慢跑与通勤穿着。", "399.00", 150, onSale);
        insertProduct(clothing, "帆布托特包", "大容量 · 通勤百搭", "👜",
                "16 安加厚帆布，可装下 15.6 英寸笔记本，内置拉链暗袋，肩带加宽不勒肩，通勤上学都合适。", "119.00", 220, onSale);

        insertProduct(food, "云南挂耳咖啡 20 包", "中深烘焙 · 坚果巧克力风味", "☕",
                "云南保山高海拔阿拉比卡豆，中深烘焙，坚果与黑巧克力风味，独立氮气锁鲜包装，热水手冲即可享用。", "69.00", 400, onSale);
        insertProduct(food, "每日坚果礼盒 30 袋", "六种坚果 · 科学配比", "🥜",
                "巴旦木、腰果、核桃仁、榛子、蔓越莓干与蓝莓干六种搭配，每日一小袋，独立包装锁鲜。", "99.00", 260, onSale);

        insertProduct(books, "《深入理解分布式系统》", "从原理到实践", "📘",
                "系统讲解分布式系统的一致性、容错、共识与事务，结合大量工程案例，适合后端工程师进阶阅读。", "89.00", 100, onSale);
        insertProduct(books, "手账本套装", "道林纸 · 附贴纸胶带", "📒",
                "100g 道林纸内页书写顺滑不洇墨，硬壳精装可平摊，随本附赠和纸胶带与贴纸，记录生活每一天。", "49.00", 180, onSale);
        log.info("已初始化 {} 个分类、{} 个演示商品", 5, productRepository.count());
    }

    private void insertProduct(long categoryId, String name, String subtitle, String emoji,
                               String description, String price, int stock, String status) {
        productRepository.insert(categoryId, name, subtitle, description, new BigDecimal(price), stock, emoji, status);
    }
}
