# -*- coding: utf-8 -*-
"""Generate project documentation Word file."""
from docx import Document
from docx.shared import Pt, Cm
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn

OUT = r"D:\webhj\臻膳管家项目说明文档.docx"


def set_cn_font(run, name="宋体", size=12, bold=False):
    run.font.name = name
    run._element.rPr.rFonts.set(qn("w:eastAsia"), name)
    run.font.size = Pt(size)
    run.bold = bold


def add_title(doc, text):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run(text)
    set_cn_font(r, "黑体", 22, True)


def add_h1(doc, text):
    p = doc.add_paragraph()
    r = p.add_run(text)
    set_cn_font(r, "黑体", 16, True)


def add_h2(doc, text):
    p = doc.add_paragraph()
    r = p.add_run(text)
    set_cn_font(r, "黑体", 14, True)


def add_h3(doc, text):
    p = doc.add_paragraph()
    r = p.add_run(text)
    set_cn_font(r, "黑体", 12, True)


def add_body(doc, text):
    p = doc.add_paragraph()
    r = p.add_run(text)
    set_cn_font(r, "宋体", 12)


def add_bullets(doc, items):
    for item in items:
        p = doc.add_paragraph(style="List Bullet")
        r = p.add_run(item)
        set_cn_font(r, "宋体", 12)


def add_table(doc, headers, rows):
    table = doc.add_table(rows=1 + len(rows), cols=len(headers))
    table.style = "Table Grid"
    for i, h in enumerate(headers):
        cell = table.rows[0].cells[i]
        cell.text = h
        for p in cell.paragraphs:
            for r in p.runs:
                set_cn_font(r, "黑体", 11, True)
    for ri, row in enumerate(rows):
        for ci, val in enumerate(row):
            cell = table.rows[ri + 1].cells[ci]
            cell.text = str(val)
            for p in cell.paragraphs:
                for r in p.runs:
                    set_cn_font(r, "宋体", 11)


def main():
    doc = Document()
    sec = doc.sections[0]
    sec.top_margin = Cm(2.54)
    sec.bottom_margin = Cm(2.54)
    sec.left_margin = Cm(3.17)
    sec.right_margin = Cm(3.17)

    add_title(doc, "臻膳管家餐厅管理系统")
    add_title(doc, "项目说明文档")
    doc.add_paragraph()
    add_body(doc, "项目名称：臻膳管家（restaurant-system）")
    add_body(doc, "文档说明：本文档从功能实现、技术架构、数据库设计三个维度，系统梳理本项目的实现方式与模块关联。")
    doc.add_page_break()

    # ========== 第一类 ==========
    add_h1(doc, "第一类  功能实现与模块关联")
    add_body(doc, "本系统采用「门户入口 + 服务员端 + 店长端」三端分离的前端架构，三端通过同一套 REST API 与 Spring Boot 后端通信，数据统一存储在 H2 数据库中。")

    add_h2(doc, "1.1  系统整体结构")
    add_bullets(doc, [
        "门户页（index.html）：纯静态页面，提供服务员端、店长端入口链接，不涉及业务 API。",
        "服务员端（/waiter/）：面向一线员工，负责前庭点单与收银收款。",
        "店长端（/manager/）：面向管理人员，负责营业分析、菜品管理、会员管理、桌位管理，同时也可收款。",
        "后端（Spring Boot，端口 8080）：提供 /api/auth/* 认证接口与 /api/restaurant/* 业务接口。",
    ])

    add_h2(doc, "1.2  服务员端功能板块")
    add_table(doc, ["板块", "功能", "主要 API"], [
        ("前庭", "选桌、设用餐人数、浏览菜单、加菜、删菜、清台", "GET dashboard；POST order-items；DELETE order-items；POST clear"),
        ("收款", "选桌、查看订单、选择支付方式、确认收款、查看收款记录", "GET dashboard；GET/POST payments；GET members/by-phone"),
    ])

    add_h3(doc, "1.2.1  前庭点单与其他板块的连接关系")
    add_body(doc, "前庭点单是系统的业务起点，其数据通过「桌位—订单—明细」三层结构与其他板块串联：")
    add_bullets(doc, [
        "选桌 → 调用 GET /api/restaurant/dashboard?tableId= 加载该桌当前订单（dining_order + order_item）。",
        "加菜 → POST /api/restaurant/order-items，后端若无进行中订单则自动创建 dining_order，写入 order_item，并将桌位置为「用餐中」。",
        "删菜/清台 → 修改 order_item 或整单清空；清台将订单标记为「已结清」但不产生收款记录。",
        "切换到「收款」板块 → 仍通过 dashboard 读取同一桌位的进行中订单，待收金额 = order_item 合计。",
        "确认收款 → POST /api/restaurant/payments，写入 payment_record，订单结清，桌位恢复「空闲」。",
        "店长端「营业」板块 → 通过 overview 接口统计已结清订单与 payment_record，展示营业额与菜品销量。",
    ])
    add_body(doc, "因此：前庭负责「开台—点菜—维护订单」，收款负责「结账落账」，店长端负责「配置与统计」，三端共享同一套桌位、订单、菜品数据。")

    add_h2(doc, "1.3  店长端功能板块")
    add_table(doc, ["板块", "功能", "与服务员端的区别"], [
        ("营业", "按日期查营收、订单数、桌位占用、菜品销量、收款明细", "服务员端无此功能"),
        ("收款", "与服务员端类似，但不可编辑用餐人数", "功能重叠，数据同源"),
        ("菜品", "新增/修改/下架菜品，查看销售历史", "服务员端只能读菜单，不能改"),
        ("会员", "会员库、开卡、充值、余额/积分流水", "服务员端仅在会员卡支付时查手机号"),
        ("桌位", "新增/删除桌位，查看用餐时长与当前点单", "服务员端只能选桌、改人数，不能增删桌"),
    ])

    add_h2(doc, "1.4  典型业务闭环（从点单到统计）")
    add_body(doc, "顾客入座 → 服务员选桌设人数 → 前庭加菜（order_item）→ 用餐完毕 → 收款板块结账（payment_record）→ 桌位空闲 → 店长端营业报表汇总该笔收款与菜品销量。")

    doc.add_page_break()

    # ========== 第二类 ==========
    add_h1(doc, "第二类  技术实现分析")
    add_h2(doc, "2.1  技术栈总览")
    add_table(doc, ["层次", "技术选型", "说明"], [
        ("前端", "Vue 3 + Vite 8", "WaiterApp.vue / ManagerApp.vue 单文件组件，无 Vue Router"),
        ("通信", "原生 fetch + JSON", "frontend/shared/api.js 封装 fetchJson"),
        ("后端", "Spring Boot 4.0.6", "RestaurantController + RestaurantService"),
        ("数据访问", "JdbcTemplate", "手写 SQL，无 JPA/MyBatis"),
        ("数据库", "H2 文件数据库", "jdbc:h2:file:./data/restaurant，MySQL 兼容模式"),
        ("认证", "PBKDF2 密码哈希", "app_user 表，前端 localStorage 存登录态"),
        ("部署", "单 JAR", "前端 build 后拷贝至 static/，mvn package 打包"),
    ])

    add_h2(doc, "2.2  前后端交互模式")
    add_body(doc, "生产环境前后端同源（8080）；开发时 Vite（5173）通过 proxy 将 /api 转发到后端。所有业务接口返回 JSON，错误时返回 { \"message\": \"...\" }，HTTP 400。")

    add_h3(doc, "2.2.1  示例：添加菜品（店长端）")
    add_body(doc, "（1）前端：ManagerApp.vue 中填写菜名、菜系、分类、价格，点击「保存」。")
    add_body(doc, "（2）请求：POST /api/restaurant/menu-items，Body 示例：")
    add_body(doc, '{ "name": "宫保鸡丁", "cuisine": "中餐", "category": "热菜", "price": 48.00 }')
    add_body(doc, "（3）控制器：RestaurantController.createMenuItem() 接收 CreateMenuItemRequest。")
    add_body(doc, "（4）服务层：RestaurantService.createMenuItem() 校验分类合法后执行 INSERT INTO menu_item。")
    add_body(doc, "（5）返回：RestaurantDashboard（含更新后的 menu 列表），前端刷新菜品列表。")
    add_body(doc, "（6）持久化：数据写入 H2 的 menu_item 表；available=TRUE 表示在售。")

    add_h3(doc, "2.2.2  示例：服务员加菜")
    add_body(doc, "（1）前端 WaiterApp.addItem() 读取 quantityMap 中数量，POST /api/restaurant/order-items。")
    add_body(doc, "（2）RestaurantService.addItem()：查 menu_item → 找或建 dining_order → INSERT/UPDATE order_item → UPDATE restaurant_table.status='用餐中'。")
    add_body(doc, "（3）返回 DiningOrder，前端再调 loadDashboard() 刷新三栏界面。")

    add_h3(doc, "2.2.3  示例：会员卡收款")
    add_body(doc, "前端 PayMethodPicker 选「会员卡」，输入手机号触发 GET /api/restaurant/members/by-phone；确认收款时 POST payments，后端按 usePoints 扣积分或扣余额，并写入 member_points_log / member_balance_log。")

    add_h2(doc, "2.3  关键源码路径")
    add_table(doc, ["模块", "路径"], [
        ("服务员端", "frontend/waiter/WaiterApp.vue"),
        ("店长端", "frontend/manager/ManagerApp.vue"),
        ("API 封装", "frontend/shared/api.js"),
        ("餐厅控制器", "src/main/java/.../restaurant/RestaurantController.java"),
        ("餐厅服务", "src/main/java/.../restaurant/RestaurantService.java"),
        ("认证", "src/main/java/.../restaurant/AuthController.java"),
        ("建表脚本", "src/main/resources/schema.sql"),
        ("初始菜品", "src/main/resources/data.sql"),
    ])

    doc.add_page_break()

    # ========== 第三类 ==========
    add_h1(doc, "第三类  数据库设计")
    add_h2(doc, "3.1  设计原则")
    add_bullets(doc, [
        "采用关系型表结构，通过外键关联桌位、订单、明细、收款、会员。",
        "订单明细保存菜名与单价快照，避免改价后历史订单失真。",
        "软删除：桌位用 active 字段，菜品用 available 字段。",
        "会员余额、积分变动均留流水表，便于对账与审计。",
    ])

    add_h2(doc, "3.2  核心表清单（共 10 张）")
    add_table(doc, ["表名", "用途", "关联"], [
        ("restaurant_table", "桌位", "→ dining_order, payment_record"),
        ("menu_item", "菜品", "→ order_item"),
        ("dining_order", "就餐订单", "table_id → restaurant_table"),
        ("order_item", "订单明细", "order_id, menu_item_id"),
        ("payment_record", "收款记录", "order_id, table_id"),
        ("restaurant_member", "会员主表", "→ 充值/流水表"),
        ("member_recharge_record", "充值记录", "member_id"),
        ("member_balance_log", "余额流水", "member_id"),
        ("member_points_log", "积分流水", "member_id"),
        ("app_user", "系统登录用户", "独立，无外键"),
    ])

    add_h2(doc, "3.3  用户、角色与权限设计说明")
    add_body(doc, "说明：本项目未采用独立的 role（角色表）、permission（权限表）、function（功能表）多表 RBAC 模型，而是采用轻量级设计：")
    add_bullets(doc, [
        "app_user 表：存储 username、password_hash、display_name、role、created_at。",
        "role 字段：仅两个取值 WAITER（服务员）或 MANAGER（店长），注册/登录时与端类型校验一致。",
        "权限控制：前端按端分离（服务员只能进 waiter，店长只能进 manager）；后端 API 当前不做 Token/Session 鉴权。",
        "为何不需要 role/permission/function 分表：本系统角色固定两种、功能边界清晰，用单字段 role 即可满足「分端登录」需求，降低复杂度。",
    ])

    add_h3(doc, "3.3.1  各端功能与数据表对应")
    add_table(doc, ["端/功能", "涉及的主要表"], [
        ("服务员-前庭点单", "restaurant_table, dining_order, order_item, menu_item"),
        ("服务员-收款", "dining_order, order_item, payment_record, restaurant_member（会员卡）"),
        ("店长-营业统计", "payment_record, dining_order, order_item, menu_item"),
        ("店长-菜品管理", "menu_item"),
        ("店长-会员管理", "restaurant_member, member_recharge_record, member_balance_log, member_points_log"),
        ("店长-桌位管理", "restaurant_table, dining_order, order_item"),
        ("登录注册", "app_user"),
    ])

    add_h2(doc, "3.4  ER 关系简述")
    add_body(doc, "restaurant_table 1:N dining_order 1:N order_item N:1 menu_item")
    add_body(doc, "dining_order 1:N payment_record")
    add_body(doc, "restaurant_member 1:N member_recharge_record / member_balance_log / member_points_log")
    add_body(doc, "app_user 独立，与业务表无直接外键。")

    add_h2(doc, "3.5  核心字段设计要点")
    add_table(doc, ["表.字段", "设计说明"], [
        ("dining_order.status", "进行中 / 已结清，区分未结账与已结账"),
        ("order_item.item_name, price", "快照，下单时复制，不受后续改价影响"),
        ("restaurant_table.guest_count", "用餐人数，≤ seats；>0 时通常伴随开台"),
        ("restaurant_table.area", "大厅/包间，由桌号规则或创建时指定"),
        ("menu_item.cuisine + category", "中餐：热菜/凉菜/主食；西餐：主菜/沙拉/甜品/饮品"),
        ("payment_record.method", "现金/微信/支付宝/银行卡/会员卡·余额/会员卡·积分"),
        ("app_user.role", "WAITER 或 MANAGER，实现双端账号隔离"),
    ])

    add_h2(doc, "3.6  预置数据")
    add_body(doc, "data.sql 预置 25 道菜品（id 1–25），含中餐 8 道、西餐 17 道，图片路径 /dishes/{id}.jpg。桌位、用户、会员需在使用前通过界面注册或店长端创建。")

    doc.add_page_break()
    add_h1(doc, "附录  主要 REST 接口一览")
    add_table(doc, ["方法", "路径", "说明"], [
        ("POST", "/api/auth/login", "登录"),
        ("POST", "/api/auth/register", "注册"),
        ("GET", "/api/restaurant/dashboard", "桌位+菜单+当前订单"),
        ("GET", "/api/restaurant/overview", "营业概览"),
        ("POST", "/api/restaurant/order-items", "加菜"),
        ("DELETE", "/api/restaurant/tables/{id}/order-items/{lineId}", "删菜"),
        ("POST", "/api/restaurant/tables/{id}/clear", "清台"),
        ("POST", "/api/restaurant/payments", "收款"),
        ("GET", "/api/restaurant/payments", "收款记录"),
        ("POST/PUT/DELETE", "/api/restaurant/menu-items", "菜品增改下架"),
        ("POST/DELETE", "/api/restaurant/tables", "桌位增删"),
        ("GET/POST", "/api/restaurant/members*", "会员查询/开卡/充值"),
    ])

    doc.save(OUT)
    print(f"Generated: {OUT}")


if __name__ == "__main__":
    main()
