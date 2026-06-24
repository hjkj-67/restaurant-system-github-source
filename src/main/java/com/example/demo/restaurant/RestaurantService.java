package com.example.demo.restaurant;

import com.example.demo.restaurant.model.AddOrderItemRequest;
import com.example.demo.restaurant.model.BusinessOverview;
import com.example.demo.restaurant.model.CreateMemberRechargeRequest;
import com.example.demo.restaurant.model.CreateMemberRequest;
import com.example.demo.restaurant.model.CreateMenuItemRequest;
import com.example.demo.restaurant.model.CreatePaymentRequest;
import com.example.demo.restaurant.model.CreateTableRequest;
import com.example.demo.restaurant.model.UpdateMenuItemRequest;
import com.example.demo.restaurant.model.DiningOrder;
import com.example.demo.restaurant.model.DishSalesItem;
import com.example.demo.restaurant.model.MemberBalanceLog;
import com.example.demo.restaurant.model.MemberLibrary;
import com.example.demo.restaurant.model.MemberLibraryItem;
import com.example.demo.restaurant.model.MemberPointsLog;
import com.example.demo.restaurant.model.MemberRechargeRecord;
import com.example.demo.restaurant.model.MenuItem;
import com.example.demo.restaurant.model.OrderLine;
import com.example.demo.restaurant.model.PaymentRecord;
import com.example.demo.restaurant.model.RestaurantDashboard;
import com.example.demo.restaurant.model.RestaurantMember;
import com.example.demo.restaurant.model.RestaurantTable;
import com.example.demo.restaurant.model.RevenuePoint;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class RestaurantService {

    private static final int POINTS_PER_YUAN = 10;
    private static final Set<String> CHINESE_CATEGORIES = Set.of("热菜", "凉菜", "主食");
    private static final Set<String> WESTERN_CATEGORIES = Set.of("主菜", "沙拉", "甜品", "饮品");
    private static final Set<String> ALLOWED_IMAGE_EXT = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

    private final JdbcTemplate jdbcTemplate;

    @Value("${restaurant.dish-images-dir:./data/dishes}")
    private String dishImagesDir;

    public RestaurantService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public RestaurantDashboard dashboard(Long tableId) {
        List<RestaurantTable> tables = jdbcTemplate.query(
                "SELECT id, name, seats, status, area, guest_count FROM restaurant_table WHERE active = TRUE ORDER BY area, id",
                this::mapTable
        ).stream().map(this::enrichTable).toList();
        List<MenuItem> menu = jdbcTemplate.query(
                "SELECT id, name, cuisine, category, price, image_url, available FROM menu_item WHERE available = TRUE ORDER BY cuisine, category, id",
                this::mapMenuItem
        );
        long selectedTableId = tableId != null ? tableId : tables.stream().findFirst().map(RestaurantTable::id).orElse(0L);
        DiningOrder order = selectedTableId == 0L ? null : findCurrentOrder(selectedTableId);
        return new RestaurantDashboard(tables, menu, order);
    }

    public BusinessOverview overview(LocalDate startDate, LocalDate endDate) {
        LocalDate safeStart = startDate == null ? LocalDate.now() : startDate;
        LocalDate safeEnd = endDate == null ? safeStart : endDate;
        if (safeEnd.isBefore(safeStart)) {
            throw new IllegalArgumentException("\u7ed3\u675f\u65e5\u671f\u4e0d\u80fd\u65e9\u4e8e\u5f00\u59cb\u65e5\u671f");
        }
        LocalDateTime startAt = safeStart.atStartOfDay();
        LocalDateTime endAt = safeEnd.plusDays(1).atStartOfDay();
        BigDecimal orderAmount = valueOrZero(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(oi.price * oi.quantity), 0) "
                        + "FROM order_item oi "
                        + "JOIN dining_order o ON o.id = oi.order_id "
                        + "WHERE o.closed_at >= ? AND o.closed_at < ?",
                BigDecimal.class,
                startAt,
                endAt
        ));
        BigDecimal paidAmount = valueOrZero(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount), 0) FROM payment_record WHERE paid_at >= ? AND paid_at < ?",
                BigDecimal.class,
                startAt,
                endAt
        ));
        Integer orderCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM dining_order WHERE closed_at >= ? AND closed_at < ?",
                Integer.class,
                startAt,
                endAt
        );
        Integer openOrderCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM dining_order WHERE status = '\u8fdb\u884c\u4e2d'",
                Integer.class
        );
        Integer tableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM restaurant_table WHERE active = TRUE",
                Integer.class
        );
        Integer busyTableCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM restaurant_table WHERE active = TRUE AND status = '\u7528\u9910\u4e2d'",
                Integer.class
        );
        Integer dishCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM menu_item WHERE available = TRUE",
                Integer.class
        );
        Integer memberCount = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM restaurant_member", Integer.class);
        BigDecimal openOrderAmount = valueOrZero(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(oi.price * oi.quantity), 0) "
                        + "FROM order_item oi "
                        + "JOIN dining_order o ON o.id = oi.order_id "
                        + "WHERE o.status = '\u8fdb\u884c\u4e2d'",
                BigDecimal.class
        ));

        return new BusinessOverview(
                startAt.toString(),
                endAt.minusNanos(1).toString(),
                paidAmount,
                orderAmount,
                paidAmount,
                openOrderAmount,
                valueOrZero(orderCount),
                valueOrZero(openOrderCount),
                valueOrZero(tableCount),
                valueOrZero(busyTableCount),
                valueOrZero(dishCount),
                valueOrZero(memberCount),
                paymentDetails(startAt, endAt),
                revenueTrend(safeStart, safeEnd),
                dishSales(startAt, endAt)
        );
    }

    public List<RestaurantMember> members() {
        return jdbcTemplate.query(
                "SELECT id, name, phone, level, balance, points, created_at FROM restaurant_member ORDER BY id DESC",
                this::mapMember
        );
    }

    public RestaurantMember findMemberByPhone(String phone) {
        String normalizedPhone = requireText(phone, "\u8bf7\u8f93\u5165\u4f1a\u5458\u624b\u673a\u53f7");
        List<RestaurantMember> members = jdbcTemplate.query(
                "SELECT id, name, phone, level, balance, points, created_at FROM restaurant_member WHERE phone = ? ORDER BY id DESC LIMIT 1",
                this::mapMember,
                normalizedPhone
        );
        if (members.isEmpty()) {
            throw new IllegalArgumentException("\u672a\u627e\u5230\u8be5\u624b\u673a\u53f7\u4f1a\u5458");
        }
        return members.get(0);
    }

    public MemberLibrary memberLibrary() {
        List<RestaurantMember> members = members();
        List<MemberLibraryItem> items = new ArrayList<>();
        BigDecimal totalRecharge = BigDecimal.ZERO;
        BigDecimal totalBalance = BigDecimal.ZERO;
        int totalPoints = 0;
        for (RestaurantMember member : members) {
            MemberLibraryItem item = buildMemberLibraryItem(member);
            items.add(item);
            totalRecharge = totalRecharge.add(item.totalRechargeAmount());
            totalBalance = totalBalance.add(item.balance());
            totalPoints += item.points();
        }
        return new MemberLibrary(members.size(), totalRecharge, totalBalance, totalPoints, items);
    }

    public List<PaymentRecord> payments() {
        return jdbcTemplate.query(
                "SELECT p.id, p.order_id, p.table_id, t.name AS table_name, p.amount, p.method, p.paid_at "
                        + "FROM payment_record p "
                        + "JOIN restaurant_table t ON t.id = p.table_id "
                        + "ORDER BY p.paid_at DESC, p.id DESC LIMIT 50",
                this::mapPayment
        );
    }

    @Transactional
    public RestaurantDashboard createTable(CreateTableRequest request) {
        String name = requireText(request.name(), "\u684c\u53f7\u4e0d\u80fd\u4e3a\u7a7a");
        if (request.seats() <= 0) {
            throw new IllegalArgumentException("\u4eba\u6570\u5fc5\u987b\u5927\u4e8e 0");
        }
        jdbcTemplate.update(
                "INSERT INTO restaurant_table (name, seats, status, area, guest_count) VALUES (?, ?, '\u7a7a\u95f2', ?, 0)",
                name,
                request.seats(),
                resolveArea(name)
        );
        Long tableId = jdbcTemplate.query(
                "SELECT id FROM restaurant_table WHERE name = ? ORDER BY id DESC LIMIT 1",
                rs -> rs.next() ? rs.getLong("id") : null,
                name
        );
        return dashboard(tableId);
    }

    @Transactional
    public RestaurantDashboard updateTableGuests(long tableId, int guestCount) {
        RestaurantTable table = findTableById(tableId);
        if (guestCount < 0) {
            throw new IllegalArgumentException("\u7528\u9910\u4eba\u6570\u4e0d\u80fd\u5c0f\u4e8e 0");
        }
        if (guestCount > table.seats()) {
            throw new IllegalArgumentException("\u7528\u9910\u4eba\u6570\u4e0d\u80fd\u8d85\u8fc7\u684c\u4f4d\u5bb9\u91cf");
        }
        jdbcTemplate.update("UPDATE restaurant_table SET guest_count = ? WHERE id = ?", guestCount, tableId);
        if (guestCount > 0) {
            findCurrentOrderId(tableId);
            jdbcTemplate.update("UPDATE restaurant_table SET status = '\u7528\u9910\u4e2d' WHERE id = ?", tableId);
        } else if (currentOrderIdOrNull(tableId) == null) {
            resetTableIdle(tableId);
        }
        return dashboard(tableId);
    }

    @Transactional
    public RestaurantDashboard createMenuItem(CreateMenuItemRequest request, Long tableId) {
        String name = requireText(request.name(), "菜品名不能为空");
        String cuisine = normalizeCuisine(request.cuisine());
        String category = requireText(request.category(), "分类不能为空");
        validateMenuCategory(cuisine, category);
        if (request.price() == null || request.price().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("价格必须大于 0");
        }
        jdbcTemplate.update(
                "INSERT INTO menu_item (name, cuisine, category, price, image_url, available) VALUES (?, ?, ?, ?, ?, TRUE)",
                name,
                cuisine,
                category,
                request.price(),
                "/dishes/default.jpg"
        );
        return dashboard(tableId);
    }

    @Transactional
    public RestaurantDashboard updateMenuItem(long itemId, UpdateMenuItemRequest request, Long tableId) {
        String name = requireText(request.name(), "菜品名不能为空");
        String cuisine = normalizeCuisine(request.cuisine());
        String category = requireText(request.category(), "分类不能为空");
        validateMenuCategory(cuisine, category);
        if (request.price() == null || request.price().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("价格必须大于 0");
        }
        int updated = jdbcTemplate.update(
                "UPDATE menu_item SET name = ?, cuisine = ?, category = ?, price = ? WHERE id = ? AND available = TRUE",
                name,
                cuisine,
                category,
                request.price(),
                itemId
        );
        if (updated == 0) {
            throw new IllegalArgumentException("菜品不存在");
        }
        return dashboard(tableId);
    }

    @Transactional
    public RestaurantMember createMember(CreateMemberRequest request) {
        String name = requireText(request.name(), "\u4f1a\u5458\u59d3\u540d\u4e0d\u80fd\u4e3a\u7a7a");
        String phone = requireText(request.phone(), "\u624b\u673a\u53f7\u4e0d\u80fd\u4e3a\u7a7a");
        String level = request.level() == null || request.level().trim().isEmpty()
                ? "\u666e\u901a\u4f1a\u5458"
                : request.level().trim();
        BigDecimal balance = request.balance() == null ? BigDecimal.ZERO : request.balance();
        jdbcTemplate.update(
                "INSERT INTO restaurant_member (name, phone, level, balance, points) VALUES (?, ?, ?, ?, 0)",
                name,
                phone,
                level,
                balance
        );
        RestaurantMember member = jdbcTemplate.query(
                "SELECT id, name, phone, level, balance, points, created_at FROM restaurant_member WHERE phone = ? ORDER BY id DESC LIMIT 1",
                rs -> rs.next() ? mapMember(rs, 0) : null,
                phone
        );
        if (member != null && balance.compareTo(BigDecimal.ZERO) > 0) {
            insertRechargeRecord(member.id(), balance, "\u5f00\u5361\u5145\u503c");
            insertBalanceLog(member.id(), "\u5145\u503c", balance, member.balance(), "\u5f00\u5361\u5145\u503c");
        }
        return member;
    }

    @Transactional
    public MemberLibraryItem rechargeMember(CreateMemberRechargeRequest request) {
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("\u5145\u503c\u91d1\u989d\u5fc5\u987b\u5927\u4e8e 0");
        }
        RestaurantMember member = findMemberById(request.memberId());
        String note = request.note() == null || request.note().trim().isEmpty()
                ? "\u4f1a\u5458\u5145\u503c"
                : request.note().trim();
        jdbcTemplate.update(
                "UPDATE restaurant_member SET balance = balance + ? WHERE id = ?",
                request.amount(),
                member.id()
        );
        insertRechargeRecord(member.id(), request.amount(), note);
        BigDecimal balanceAfter = member.balance().add(request.amount());
        insertBalanceLog(member.id(), "\u5145\u503c", request.amount(), balanceAfter, note);
        int bonusPoints = request.amount().setScale(0, RoundingMode.FLOOR).intValue();
        if (bonusPoints > 0) {
            jdbcTemplate.update(
                    "UPDATE restaurant_member SET points = points + ? WHERE id = ?",
                    bonusPoints,
                    member.id()
            );
            insertPointsLog(member.id(), "\u5145\u503c\u8d60\u9001", bonusPoints, member.points() + bonusPoints, note);
        }
        return buildMemberLibraryItem(findMemberById(member.id()));
    }

    @Transactional
    public PaymentRecord payCurrentOrder(CreatePaymentRequest request) {
        Long orderId = currentOrderIdOrNull(request.tableId());
        if (orderId == null) {
            throw new IllegalStateException("\u5f53\u524d\u684c\u4f4d\u6ca1\u6709\u8fdb\u884c\u4e2d\u8ba2\u5355");
        }
        BigDecimal amount = request.amount() == null ? findOrderTotal(orderId) : request.amount();
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("\u6536\u6b3e\u91d1\u989d\u5fc5\u987b\u5927\u4e8e 0");
        }
        String method = request.method() == null || request.method().trim().isEmpty()
                ? "\u73b0\u91d1"
                : request.method().trim();
        if ("\u4f1a\u5458\u5361".equals(method)) {
            RestaurantMember member = findMemberByPhone(request.memberPhone());
            if (Boolean.TRUE.equals(request.usePoints())) {
                int pointsRequired = pointsForAmount(amount);
                if (member.points() < pointsRequired) {
                    throw new IllegalArgumentException(
                            "\u79ef\u5206\u4e0d\u8db3\uff0c\u9700\u8981 " + pointsRequired + " \u79ef\u5206"
                    );
                }
                jdbcTemplate.update(
                        "UPDATE restaurant_member SET points = points - ? WHERE id = ?",
                        pointsRequired,
                        member.id()
                );
                insertPointsLog(
                        member.id(),
                        "\u6d88\u8d39\u62b5\u6263",
                        pointsRequired,
                        member.points() - pointsRequired,
                        "\u8ba2\u5355\u6536\u6b3e\u62b5\u6263"
                );
                method = "\u4f1a\u5458\u5361\u00b7\u79ef\u5206";
            } else {
                if (member.balance().compareTo(amount) < 0) {
                    throw new IllegalArgumentException("\u4f1a\u5458\u5361\u4f59\u989d\u4e0d\u8db3");
                }
                jdbcTemplate.update(
                        "UPDATE restaurant_member SET balance = balance - ? WHERE id = ?",
                        amount,
                        member.id()
                );
                insertBalanceLog(
                        member.id(),
                        "\u6d88\u8d39",
                        amount,
                        member.balance().subtract(amount),
                        "\u8ba2\u5355\u6536\u6b3e\u6263\u6b3e"
                );
                method = "\u4f1a\u5458\u5361\u00b7\u4f59\u989d";
            }
        }
        jdbcTemplate.update(
                "INSERT INTO payment_record (order_id, table_id, amount, method) VALUES (?, ?, ?, ?)",
                orderId,
                request.tableId(),
                amount,
                method
        );
        jdbcTemplate.update(
                "UPDATE dining_order SET status = '\u5df2\u7ed3\u6e05', closed_at = CURRENT_TIMESTAMP WHERE id = ?",
                orderId
        );
        jdbcTemplate.update(
                "UPDATE restaurant_table SET status = '\u7a7a\u95f2', guest_count = 0 WHERE id = ?",
                request.tableId()
        );
        return jdbcTemplate.query(
                "SELECT p.id, p.order_id, p.table_id, t.name AS table_name, p.amount, p.method, p.paid_at "
                        + "FROM payment_record p "
                        + "JOIN restaurant_table t ON t.id = p.table_id "
                        + "WHERE p.order_id = ? "
                        + "ORDER BY p.id DESC LIMIT 1",
                this::mapPayment,
                orderId
        ).stream().findFirst().orElse(null);
    }

    @Transactional
    public RestaurantDashboard deleteTable(long tableId) {
        Long orderId = currentOrderIdOrNull(tableId);
        if (orderId != null) {
            throw new IllegalStateException("\u8bf7\u5148\u6e05\u53f0\uff0c\u518d\u5220\u9664\u684c\u4f4d");
        }
        jdbcTemplate.update("UPDATE restaurant_table SET active = FALSE WHERE id = ?", tableId);
        return dashboard(null);
    }

    @Transactional
    public RestaurantDashboard deleteMenuItem(long itemId, Long tableId) {
        jdbcTemplate.update("UPDATE menu_item SET available = FALSE WHERE id = ?", itemId);
        return dashboard(tableId);
    }

    @Transactional
    public RestaurantDashboard uploadDishImage(long itemId, MultipartFile file, Long tableId) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请选择要上传的图片");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("图片大小不能超过 5MB");
        }

        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM menu_item WHERE id = ? AND available = TRUE",
                Integer.class,
                itemId
        );
        if (exists == null || exists == 0) {
            throw new IllegalArgumentException("菜品不存在");
        }

        String ext = resolveImageExtension(file);
        Path dir = Paths.get(dishImagesDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(dir);
            removeExistingDishImages(dir, itemId);
            Path target = dir.resolve(itemId + "." + ext);
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new IllegalStateException("保存图片失败", ex);
        }

        String imageUrl = "/uploads/dishes/" + itemId + "." + ext;
        jdbcTemplate.update("UPDATE menu_item SET image_url = ? WHERE id = ?", imageUrl, itemId);
        return dashboard(tableId);
    }

    private String resolveImageExtension(MultipartFile file) {
        String original = file.getOriginalFilename();
        if (original != null && original.contains(".")) {
            String ext = original.substring(original.lastIndexOf('.') + 1).toLowerCase();
            if ("jpeg".equals(ext)) {
                return "jpg";
            }
            if (ALLOWED_IMAGE_EXT.contains(ext)) {
                return ext;
            }
        }

        String contentType = file.getContentType();
        if (contentType != null) {
            String normalized = contentType.toLowerCase();
            if (normalized.contains("jpeg") || normalized.contains("jpg")) {
                return "jpg";
            }
            if (normalized.contains("png")) {
                return "png";
            }
            if (normalized.contains("webp")) {
                return "webp";
            }
            if (normalized.contains("gif")) {
                return "gif";
            }
        }

        throw new IllegalArgumentException("仅支持 JPG、PNG、WEBP、GIF 格式图片");
    }

    private void removeExistingDishImages(Path dir, long itemId) throws IOException {
        String prefix = itemId + ".";
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, prefix + "*")) {
            for (Path path : stream) {
                Files.deleteIfExists(path);
            }
        }
    }

    @Transactional
    public DiningOrder addItem(AddOrderItemRequest request) {
        if (request.quantity() <= 0) {
            throw new IllegalArgumentException("数量必须大于 0");
        }

        MenuItem menuItem = jdbcTemplate.queryForObject(
                "SELECT id, name, cuisine, category, price, image_url, available FROM menu_item WHERE id = ? AND available = TRUE",
                this::mapMenuItem,
                request.menuItemId()
        );
        if (menuItem == null) {
            throw new IllegalArgumentException("菜品不存在");
        }

        long orderId = findCurrentOrderId(request.tableId());
        Long existingLineId = jdbcTemplate.query(
                "SELECT id FROM order_item WHERE order_id = ? AND menu_item_id = ?",
                rs -> rs.next() ? rs.getLong("id") : null,
                orderId,
                request.menuItemId()
        );

        if (existingLineId == null) {
            jdbcTemplate.update(
                    "INSERT INTO order_item (order_id, menu_item_id, item_name, price, quantity) VALUES (?, ?, ?, ?, ?)",
                    orderId,
                    menuItem.id(),
                    menuItem.name(),
                    menuItem.price(),
                    request.quantity()
            );
        } else {
            jdbcTemplate.update(
                    "UPDATE order_item SET quantity = quantity + ? WHERE id = ?",
                    request.quantity(),
                    existingLineId
            );
        }

        jdbcTemplate.update("UPDATE restaurant_table SET status = '用餐中' WHERE id = ?", request.tableId());
        return findCurrentOrder(request.tableId());
    }

    @Transactional
    public DiningOrder deleteLine(long tableId, long lineId) {
        Long orderId = currentOrderIdOrNull(tableId);
        if (orderId != null) {
            jdbcTemplate.update("DELETE FROM order_item WHERE id = ? AND order_id = ?", lineId, orderId);
        }
        refreshTableStatus(tableId);
        return findCurrentOrder(tableId);
    }

    @Transactional
    public DiningOrder clearTable(long tableId) {
        Long orderId = currentOrderIdOrNull(tableId);
        if (orderId != null) {
            jdbcTemplate.update("DELETE FROM order_item WHERE order_id = ?", orderId);
            jdbcTemplate.update("UPDATE dining_order SET status = '已结清', closed_at = CURRENT_TIMESTAMP WHERE id = ?", orderId);
        }
        jdbcTemplate.update("UPDATE restaurant_table SET status = '\u7a7a\u95f2', guest_count = 0 WHERE id = ?", tableId);
        return findCurrentOrder(tableId);
    }

    private long findCurrentOrderId(long tableId) {
        Long existingId = currentOrderIdOrNull(tableId);
        if (existingId != null) {
            return existingId;
        }

        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO dining_order (table_id, status) VALUES (?, '进行中')",
                    new String[]{"id"}
            );
            statement.setLong(1, tableId);
            return statement;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("开台失败");
        }
        return key.longValue();
    }

    private Long currentOrderIdOrNull(long tableId) {
        return jdbcTemplate.query(
                "SELECT id FROM dining_order WHERE table_id = ? AND status = '进行中' ORDER BY id DESC LIMIT 1",
                rs -> rs.next() ? rs.getLong("id") : null,
                tableId
        );
    }

    private DiningOrder findCurrentOrder(long tableId) {
        return jdbcTemplate.query(
                "SELECT id, table_id, status, opened_at FROM dining_order WHERE table_id = ? AND status = '进行中' ORDER BY id DESC LIMIT 1",
                rs -> {
                    if (!rs.next()) {
                        return new DiningOrder(null, tableId, "未开台", null, List.of(), BigDecimal.ZERO);
                    }
                    long orderId = rs.getLong("id");
                    List<OrderLine> lines = findOrderLines(orderId);
                    BigDecimal total = lines.stream()
                            .map(OrderLine::subtotal)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                    return new DiningOrder(
                            orderId,
                            rs.getLong("table_id"),
                            rs.getString("status"),
                            toLocalDateTime(rs.getTimestamp("opened_at")),
                            lines,
                            total
                    );
                },
                tableId
        );
    }

    private List<OrderLine> findOrderLines(long orderId) {
        return jdbcTemplate.query(
                "SELECT id, menu_item_id, item_name, price, quantity, price * quantity AS subtotal "
                        + "FROM order_item "
                        + "WHERE order_id = ? "
                        + "ORDER BY id",
                this::mapOrderLine,
                orderId
        );
    }

    private BigDecimal findOrderTotal(long orderId) {
        return valueOrZero(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(price * quantity), 0) FROM order_item WHERE order_id = ?",
                BigDecimal.class,
                orderId
        ));
    }

    private List<PaymentRecord> paymentDetails(LocalDateTime startAt, LocalDateTime endAt) {
        return jdbcTemplate.query(
                "SELECT p.id, p.order_id, p.table_id, t.name AS table_name, p.amount, p.method, p.paid_at "
                        + "FROM payment_record p "
                        + "JOIN restaurant_table t ON t.id = p.table_id "
                        + "WHERE p.paid_at >= ? AND p.paid_at < ? "
                        + "ORDER BY p.paid_at DESC, p.id DESC",
                this::mapPayment,
                startAt,
                endAt
        );
    }

    private RestaurantTable enrichTable(RestaurantTable table) {
        DiningOrder order = findCurrentOrder(table.id());
        if (order.id() == null || order.openedAt() == null) {
            return table;
        }
        long diningMinutes = Math.max(0, Duration.between(order.openedAt(), LocalDateTime.now()).toMinutes());
        return new RestaurantTable(
                table.id(),
                table.name(),
                table.seats(),
                table.status(),
                table.area(),
                table.guestCount(),
                order.openedAt(),
                diningMinutes,
                order.items()
        );
    }

    private RestaurantTable findTableById(long tableId) {
        List<RestaurantTable> tables = jdbcTemplate.query(
                "SELECT id, name, seats, status, area, guest_count FROM restaurant_table WHERE id = ?",
                this::mapTable,
                tableId
        );
        if (tables.isEmpty()) {
            throw new IllegalArgumentException("\u684c\u4f4d\u4e0d\u5b58\u5728");
        }
        return tables.get(0);
    }

    private void resetTableIdle(long tableId) {
        jdbcTemplate.update(
                "UPDATE restaurant_table SET status = '\u7a7a\u95f2', guest_count = 0 WHERE id = ?",
                tableId
        );
    }

    private String resolveArea(String tableName) {
        if (tableName != null && tableName.trim().toUpperCase().startsWith("B")) {
            return "\u5305\u95f4";
        }
        return "\u5927\u5385";
    }

    private List<RevenuePoint> revenueTrend(LocalDate startDate, LocalDate endDate) {
        return jdbcTemplate.query(
                "SELECT FORMATDATETIME(paid_at, 'yyyy-MM-dd') AS day_label, "
                        + "COALESCE(SUM(amount), 0) AS revenue, "
                        + "COUNT(*) AS order_count "
                        + "FROM payment_record "
                        + "WHERE paid_at >= ? AND paid_at < ? "
                        + "GROUP BY FORMATDATETIME(paid_at, 'yyyy-MM-dd') "
                        + "ORDER BY day_label",
                (rs, rowNum) -> new RevenuePoint(
                        rs.getString("day_label"),
                        rs.getBigDecimal("revenue"),
                        rs.getInt("order_count")
                ),
                startDate.atStartOfDay(),
                endDate.plusDays(1).atStartOfDay()
        );
    }

    private List<DishSalesItem> dishSales(LocalDateTime startAt, LocalDateTime endAt) {
        return jdbcTemplate.query(
                "SELECT oi.menu_item_id, oi.item_name, "
                        + "COALESCE(SUM(oi.quantity), 0) AS quantity, "
                        + "COALESCE(SUM(oi.price * oi.quantity), 0) AS amount "
                        + "FROM order_item oi "
                        + "JOIN dining_order o ON o.id = oi.order_id "
                        + "WHERE o.status = '\u5df2\u7ed3\u6e05' AND o.closed_at >= ? AND o.closed_at < ? "
                        + "GROUP BY oi.menu_item_id, oi.item_name "
                        + "ORDER BY amount DESC, quantity DESC",
                (rs, rowNum) -> new DishSalesItem(
                        rs.getLong("menu_item_id"),
                        rs.getString("item_name"),
                        rs.getInt("quantity"),
                        rs.getBigDecimal("amount")
                ),
                startAt,
                endAt
        );
    }

    private void refreshTableStatus(long tableId) {
        Integer itemCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) "
                        + "FROM order_item oi "
                        + "JOIN dining_order o ON o.id = oi.order_id "
                        + "WHERE o.table_id = ? AND o.status = '进行中'",
                Integer.class,
                tableId
        );
        if (itemCount == null || itemCount == 0) {
            jdbcTemplate.update("UPDATE restaurant_table SET status = '\u7a7a\u95f2', guest_count = 0 WHERE id = ?", tableId);
        }
    }

    private RestaurantTable mapTable(ResultSet rs, int rowNum) throws SQLException {
        return new RestaurantTable(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getInt("seats"),
                rs.getString("status"),
                rs.getString("area"),
                rs.getInt("guest_count"),
                null,
                null,
                List.of()
        );
    }

    private MenuItem mapMenuItem(ResultSet rs, int rowNum) throws SQLException {
        String imageUrl = rs.getString("image_url");
        if (imageUrl == null || imageUrl.isBlank()) {
            imageUrl = "/dishes/default.jpg";
        }
        String cuisine = rs.getString("cuisine");
        if (cuisine == null || cuisine.isBlank()) {
            cuisine = "中餐";
        }
        return new MenuItem(
                rs.getLong("id"),
                rs.getString("name"),
                cuisine,
                rs.getString("category"),
                rs.getBigDecimal("price"),
                imageUrl,
                rs.getBoolean("available")
        );
    }

    private String normalizeCuisine(String cuisine) {
        if (cuisine == null || cuisine.isBlank()) {
            return "中餐";
        }
        String value = cuisine.trim();
        if ("西餐".equals(value)) {
            return value;
        }
        return "中餐";
    }

    private void validateMenuCategory(String cuisine, String category) {
        Set<String> allowed = "西餐".equals(cuisine) ? WESTERN_CATEGORIES : CHINESE_CATEGORIES;
        if (!allowed.contains(category)) {
            throw new IllegalArgumentException(
                    "西餐".equals(cuisine)
                            ? "西餐分类只能是：主菜、沙拉、甜品、饮品"
                            : "中餐分类只能是：热菜、凉菜、主食"
            );
        }
    }

    private OrderLine mapOrderLine(ResultSet rs, int rowNum) throws SQLException {
        return new OrderLine(
                rs.getLong("id"),
                rs.getLong("menu_item_id"),
                rs.getString("item_name"),
                rs.getBigDecimal("price"),
                rs.getInt("quantity"),
                rs.getBigDecimal("subtotal")
        );
    }

    private PaymentRecord mapPayment(ResultSet rs, int rowNum) throws SQLException {
        return new PaymentRecord(
                rs.getLong("id"),
                rs.getLong("order_id"),
                rs.getLong("table_id"),
                rs.getString("table_name"),
                rs.getBigDecimal("amount"),
                rs.getString("method"),
                toLocalDateTime(rs.getTimestamp("paid_at"))
        );
    }

    private RestaurantMember mapMember(ResultSet rs, int rowNum) throws SQLException {
        return new RestaurantMember(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getString("phone"),
                rs.getString("level"),
                rs.getBigDecimal("balance"),
                rs.getInt("points"),
                toLocalDateTime(rs.getTimestamp("created_at"))
        );
    }

    private LocalDateTime toLocalDateTime(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private int pointsForAmount(BigDecimal amount) {
        return amount.multiply(BigDecimal.valueOf(POINTS_PER_YUAN))
                .setScale(0, RoundingMode.CEILING)
                .intValue();
    }

    private RestaurantMember findMemberById(long memberId) {
        List<RestaurantMember> members = jdbcTemplate.query(
                "SELECT id, name, phone, level, balance, points, created_at FROM restaurant_member WHERE id = ?",
                this::mapMember,
                memberId
        );
        if (members.isEmpty()) {
            throw new IllegalArgumentException("\u4f1a\u5458\u4e0d\u5b58\u5728");
        }
        return members.get(0);
    }

    private MemberLibraryItem buildMemberLibraryItem(RestaurantMember member) {
        BigDecimal totalRecharge = valueOrZero(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount), 0) FROM member_recharge_record WHERE member_id = ?",
                BigDecimal.class,
                member.id()
        ));
        BigDecimal totalBalanceConsumed = valueOrZero(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(amount), 0) FROM member_balance_log WHERE member_id = ? AND type = '\u6d88\u8d39'",
                BigDecimal.class,
                member.id()
        ));
        Integer totalPointsEarned = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(points), 0) FROM member_points_log WHERE member_id = ? AND type = '\u5145\u503c\u8d60\u9001'",
                Integer.class,
                member.id()
        );
        Integer totalPointsConsumed = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(points), 0) FROM member_points_log WHERE member_id = ? AND type = '\u6d88\u8d39\u62b5\u6263'",
                Integer.class,
                member.id()
        );
        return new MemberLibraryItem(
                member.id(),
                member.name(),
                member.phone(),
                member.level(),
                member.balance(),
                member.points(),
                member.createdAt(),
                totalRecharge,
                totalBalanceConsumed,
                valueOrZero(totalPointsEarned),
                valueOrZero(totalPointsConsumed),
                rechargeRecords(member.id()),
                balanceLogs(member.id()),
                pointsLogs(member.id())
        );
    }

    private List<MemberRechargeRecord> rechargeRecords(long memberId) {
        return jdbcTemplate.query(
                "SELECT id, member_id, amount, note, created_at FROM member_recharge_record WHERE member_id = ? ORDER BY id DESC LIMIT 20",
                this::mapRechargeRecord,
                memberId
        );
    }

    private List<MemberBalanceLog> balanceLogs(long memberId) {
        return jdbcTemplate.query(
                "SELECT id, member_id, type, amount, balance_after, note, created_at FROM member_balance_log WHERE member_id = ? ORDER BY id DESC LIMIT 20",
                this::mapBalanceLog,
                memberId
        );
    }

    private List<MemberPointsLog> pointsLogs(long memberId) {
        return jdbcTemplate.query(
                "SELECT id, member_id, type, points, points_after, note, created_at FROM member_points_log WHERE member_id = ? ORDER BY id DESC LIMIT 20",
                this::mapPointsLog,
                memberId
        );
    }

    private void insertRechargeRecord(long memberId, BigDecimal amount, String note) {
        jdbcTemplate.update(
                "INSERT INTO member_recharge_record (member_id, amount, note) VALUES (?, ?, ?)",
                memberId,
                amount,
                note
        );
    }

    private void insertBalanceLog(long memberId, String type, BigDecimal amount, BigDecimal balanceAfter, String note) {
        jdbcTemplate.update(
                "INSERT INTO member_balance_log (member_id, type, amount, balance_after, note) VALUES (?, ?, ?, ?, ?)",
                memberId,
                type,
                amount,
                balanceAfter,
                note
        );
    }

    private void insertPointsLog(long memberId, String type, int points, int pointsAfter, String note) {
        jdbcTemplate.update(
                "INSERT INTO member_points_log (member_id, type, points, points_after, note) VALUES (?, ?, ?, ?, ?)",
                memberId,
                type,
                points,
                pointsAfter,
                note
        );
    }

    private MemberRechargeRecord mapRechargeRecord(ResultSet rs, int rowNum) throws SQLException {
        return new MemberRechargeRecord(
                rs.getLong("id"),
                rs.getLong("member_id"),
                rs.getBigDecimal("amount"),
                rs.getString("note"),
                toLocalDateTime(rs.getTimestamp("created_at"))
        );
    }

    private MemberBalanceLog mapBalanceLog(ResultSet rs, int rowNum) throws SQLException {
        return new MemberBalanceLog(
                rs.getLong("id"),
                rs.getLong("member_id"),
                rs.getString("type"),
                rs.getBigDecimal("amount"),
                rs.getBigDecimal("balance_after"),
                rs.getString("note"),
                toLocalDateTime(rs.getTimestamp("created_at"))
        );
    }

    private MemberPointsLog mapPointsLog(ResultSet rs, int rowNum) throws SQLException {
        return new MemberPointsLog(
                rs.getLong("id"),
                rs.getLong("member_id"),
                rs.getString("type"),
                rs.getInt("points"),
                rs.getInt("points_after"),
                rs.getString("note"),
                toLocalDateTime(rs.getTimestamp("created_at"))
        );
    }

    private String requireText(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private BigDecimal valueOrZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }
}
