# -*- coding: utf-8 -*-
"""Generate two Web full-stack project reports from D:\\webhj template."""
import os
import shutil
from docx import Document

TEMPLATE_DIR = r"D:\webhj"
OUT_SERVER = os.path.join(TEMPLATE_DIR, "Web全栈开发项目报告-服务端.docx")
OUT_MANAGER = os.path.join(TEMPLATE_DIR, "Web全栈开发项目报告-店长端.docx")
PROJECT_NAME = "基于Spring Boot的臻膳管家餐厅管理系统的设计与实现"


def find_template():
    for name in os.listdir(TEMPLATE_DIR):
        if (
            name.endswith(".docx")
            and "Web" in name
            and "服务端" not in name
            and "店长端" not in name
            and "说明" not in name
        ):
            return os.path.join(TEMPLATE_DIR, name)
    raise FileNotFoundError("未找到 Web全栈开发项目报告 模板")


def find_idx(doc, keyword, start=0):
    for i in range(start, len(doc.paragraphs)):
        if keyword in doc.paragraphs[i].text:
            return i
    return -1


def set_text(p, text):
    if p.runs:
        p.runs[0].text = text
        for r in p.runs[1:]:
            r.text = ""
    elif text:
        p.add_run(text)


def remove_paragraph(p):
    p._element.getparent().remove(p._element)


def insert_after(ref_para, doc, text, style="Normal"):
    new_p = doc.add_paragraph(text, style=style)
    ref_para._element.addnext(new_p._element)
    return new_p


def load_template_styles(doc):
    """Resolve custom styles from template paragraphs to avoid encoding mismatch."""
    styles = {
        "Normal": "Normal",
        "Heading 1": "Heading 1",
        "Heading 2": "Heading 2",
        "Heading 3": "Heading 3",
        "Caption": "Caption",
        "toc 1": "toc 1",
        "toc 2": "toc 2",
    }
    for i, key in [(54, "body"), (61, "fig"), (12, "req")]:
        if i < len(doc.paragraphs):
            name = doc.paragraphs[i].style.name
            if key == "body":
                styles["body"] = name
            elif key == "fig":
                styles["fig"] = name
            elif key == "req":
                styles["req"] = name
    return styles


def S(styles, key):
    return styles.get(key, key)


def replace_range(doc, styles, start, end, new_paragraphs):
    """Replace paragraphs [start, end) with new_paragraphs list of (style_key, text)."""
    if start >= end:
        return
    anchor = doc.paragraphs[start - 1]._element if start > 0 else None
    for i in range(end - 1, start - 1, -1):
        remove_paragraph(doc.paragraphs[i])
    current = anchor
    body = doc.element.body
    for style_key, text in new_paragraphs:
        style_name = S(styles, style_key)
        try:
            p = doc.add_paragraph(text, style=style_name)
        except KeyError:
            p = doc.add_paragraph(text, style="Normal")
        el = p._element
        body.remove(el)
        if current is None:
            body.insert(0, el)
        else:
            current.addnext(el)
        current = el


def update_cover(doc):
    if doc.tables:
        for row in doc.tables[0].rows:
            if row.cells[1].text.strip() == "设计名称":
                row.cells[2].text = PROJECT_NAME


def update_toc(doc, variant):
    toc_start = find_idx(doc, "目  录")
    ch1 = find_idx(doc, "第1章")
    if toc_start < 0 or ch1 < 0:
        return
    if variant == "server":
        items = [
            ("toc 1", "第1章  选题说明\t1"),
            ("toc 1", "第2章  系统设计\t2"),
            ("toc 2", "2.1  体系架构设计\t2"),
            ("toc 2", "2.2  功能详细设计\t4"),
            ("toc 1", "第3章  系统实现\t6"),
            ("toc 2", "3.1  服务端架构与REST API设计\t6"),
            ("toc 2", "3.2  核心业务服务实现\t8"),
            ("toc 1", "结论\t9"),
            ("toc 1", "附件：答辩记录\t10"),
        ]
    else:
        items = [
            ("toc 1", "第1章  选题说明\t1"),
            ("toc 1", "第2章  系统设计\t2"),
            ("toc 2", "2.1  体系架构设计\t2"),
            ("toc 2", "2.2  功能详细设计\t4"),
            ("toc 1", "第3章  系统实现\t6"),
            ("toc 2", "3.1  店长端前端架构与页面组织\t6"),
            ("toc 2", "3.2  营业与会员桌位模块实现\t8"),
            ("toc 1", "结论\t9"),
            ("toc 1", "附件：答辩记录\t10"),
        ]
    idx = toc_start + 1
    for style, text in items:
        if idx < ch1 and idx < len(doc.paragraphs):
            p = doc.paragraphs[idx]
            p.style = style
            set_text(p, text)
            idx += 1


# ---------- Shared content ----------

CH1 = [
    ("Normal", "随着餐饮行业数字化转型的深入推进，传统人工点单、手工记账的模式已难以满足现代餐厅对效率、准确性和数据分析的需求。尤其在中小型餐饮企业中，前台点单与后台管理信息割裂、营业数据难以实时汇总、会员与收款流程缺乏统一平台等问题日益突出，制约了经营决策的科学化与服务质量的提升。"),
    ("Normal", "臻膳管家餐厅管理系统面向上述痛点，以「服务员端 + 店长端 + 统一后端」为产品形态，覆盖前庭点单、桌位管理、收款结算、菜品维护、会员运营与营业分析等核心业务。系统采用 Vue 3 构建前端交互界面，Spring Boot 提供 REST 接口与业务逻辑，H2 文件数据库持久化业务数据，实现前后端分离、模块化协作的 Web 全栈解决方案。"),
    ("Normal", "从实践意义看，本系统为餐厅日常运营提供了一站式数字化工具：服务员可在前庭快速完成选桌、设人数、加菜与收款；店长可在管理端维护菜品与桌位、查看营收趋势与菜品销量、管理会员充值与积分。从教学意义看，项目完整贯穿 HTML/CSS/JavaScript、Vue 组件化开发、Java 后端分层设计、SQL 数据库建模与接口联调等 Web 全栈核心技能，具有较好的课程设计示范价值。"),
]

CH2 = [
    ("Heading 1", "第2章  系统设计"),
    ("body", "在完成对臻膳管家系统需求的全面分析后，接下来的工作重心转向如何将这些需求转化为具体的技术方案。系统设计是整个软件开发过程中的关键环节，它决定了系统的整体结构、技术选型以及各组成部分之间的协作方式。本章将从宏观到微观，依次展开对臻膳管家餐厅管理系统的体系架构设计与功能详细设计，为后续的系统实现与答辩演示提供明确的指导蓝图。"),
    ("Heading 2", "2.1  体系架构设计"),
    ("Heading 3", "2.1.1  整体架构设计"),
    ("body", "系统采用前后端分离的三层架构，主要由表现层（Vue 3 构建的服务员端与店长端 Web 界面）、业务逻辑层（Spring Boot 实现的 REST 控制器与服务类）、数据访问层（JdbcTemplate 操作 H2 关系型数据库）组成。表现层通过 fetch 调用 /api/restaurant/* 与 /api/auth/* 接口；业务层负责参数校验、事务控制与领域规则；数据层将桌位、订单、明细、收款、会员等实体持久化到 schema.sql 定义的 10 张核心表中。"),
    ("body", "服务员端（WaiterApp.vue）提供「前庭」「收款」两大板块；店长端（ManagerApp.vue）提供「营业」「收款」「菜品」「会员」「桌位」五大板块。两端共享 dashboard、payments、members 等 API，通过 app_user.role 字段区分 WAITER 与 MANAGER 登录身份。生产环境前端构建产物部署于 Spring Boot static 目录，开发环境 Vite 代理 /api 至 8080 端口，实现联调与热更新。"),
    ("body", "整体架构设计图如图2-1所示。"),
    ("fig", "图2-1  整体架构设计图"),
    ("Heading 3", "2.1.2  功能架构设计"),
    ("body", "本系统功能架构以餐厅日常运营流程为主线，划分为门户入口、服务员端、店长端与后端服务四个层次。服务员端前庭模块负责选桌、设置用餐人数、浏览菜单、加菜删菜与清台；收款模块负责查看订单、选择支付方式并完成结账。店长端营业模块按日期统计营收、订单数、桌位占用与菜品销量；菜品模块支持新增、修改与下架；会员模块支持开卡、充值及余额/积分流水查询；桌位模块支持增删桌位与状态查看。"),
    ("body", "后端 RestaurantController 统一暴露 REST 接口，RestaurantService 封装 JdbcTemplate 数据操作，AuthController 处理注册登录。功能架构设计图如图2-2所示。"),
    ("fig", "图2-2  功能架构设计图"),
    ("Heading 2", "2.2  功能详细设计"),
    ("Normal", "功能详细设计在需求分析基础上，对各项功能做进一步细化与实现规划，明确业务规则及操作流程，为开发与答辩提供依据。合理的模块划分有助于提升系统开发效率与可维护性。"),
    ("Heading 3", "2.2.1  前庭点单管理"),
    ("body", "前庭点单模块是服务员端的核心功能，承担着开台、点菜与订单维护工作。该模块主要包含三项子功能：桌位选择、用餐人数设置与菜单点菜。"),
    ("body", "桌位选择：服务员在前庭面板按大厅/包间浏览桌位列表，点击桌位后调用 GET /api/restaurant/dashboard?tableId= 加载该桌当前订单与菜单。用餐人数设置：通过 PUT /api/restaurant/tables/{id}/guests 更新 guest_count，后端校验人数不超过 seats，并在人数大于 0 时将桌位置为「用餐中」。菜单点菜：选择菜品数量后 POST /api/restaurant/order-items，后端自动创建或关联 dining_order，写入 order_item 并保存菜名与单价快照。"),
    ("body", "前庭点单时序图如图2-3所示。"),
    ("fig", "图2-3  前庭点单管理时序图"),
    ("Heading 3", "2.2.2  收款与营业统计"),
    ("body", "收款模块连接前庭点单与营业统计，完成「订单—收款—清台」闭环。服务员或店长在收款界面选择桌位，系统展示进行中订单明细与待收金额。支付方式支持现金、微信、支付宝、银行卡及会员卡（余额/积分）。确认收款时 POST /api/restaurant/payments，后端写入 payment_record，将 dining_order 标记为已结清，桌位恢复「空闲」。店长端营业模块通过 GET /api/restaurant/overview 汇总营收趋势与菜品销量。"),
]

CH3_SERVER = [
    ("Heading 1", "第3章  系统实现"),
    ("body", "本章从服务端视角阐述臻膳管家系统的实现过程。后端基于 Spring Boot 4.0.6，采用 Controller—Service—JdbcTemplate 分层结构，通过 RESTful API 为服务员端与店长端提供统一数据服务。以下重点说明后端整体架构、核心业务接口及关键代码实现。"),
    ("Heading 2", "3.1  服务端架构与REST API设计"),
    ("body", "服务端入口为 RestaurantController 与 AuthController。RestaurantController 映射 /api/restaurant/* 路径，涵盖 dashboard、overview、order-items、payments、menu-items、tables、members 等 20 余个接口；AuthController 提供 /api/auth/login 与 /api/auth/register，使用 PBKDF2 算法存储密码哈希。"),
    ("body", "RestaurantService 是业务核心类，使用 JdbcTemplate 执行 SQL，配合 @Transactional 保证点单、收款、充值等操作的原子性。ApiExceptionHandler 统一捕获 IllegalArgumentException 并返回 HTTP 400 与 JSON message。数据库由 schema.sql 建表、data.sql 预置 25 道菜品完成，H2 文件库路径为 ./data/restaurant。"),
    ("body", "服务端接口分层结构如图3-1所示。"),
    ("Normal", "图3-1  服务端接口分层结构图"),
    ("Normal", "在明确业务流程与模块划分后，以下展示核心后端代码："),
    ("body", "@PutMapping(\"/api/restaurant/tables/{tableId}/guests\")"),
    ("body", "public RestaurantDashboard updateTableGuests(@PathVariable long tableId, @RequestBody UpdateTableGuestsRequest request) {"),
    ("body", "    return restaurantService.updateTableGuests(tableId, request.guestCount());"),
    ("body", "}"),
    ("body", "@PostMapping(\"/api/restaurant/order-items\")"),
    ("body", "public DiningOrder addItem(@RequestBody AddOrderItemRequest request) {"),
    ("body", "    return restaurantService.addItem(request);"),
    ("body", "}"),
    ("body", "@PostMapping(\"/api/restaurant/payments\")"),
    ("body", "public PaymentRecord createPayment(@RequestBody CreatePaymentRequest request) {"),
    ("body", "    return restaurantService.payCurrentOrder(request);"),
    ("body", "}"),
    ("Caption", "图3-2  服务端核心接口代码"),
    ("Heading 2", "3.2  核心业务服务实现"),
    ("body", "加菜流程：addItem 方法根据 tableId 查找或创建 status=「进行中」的 dining_order，读取 menu_item 价格与名称写入 order_item，并 UPDATE restaurant_table SET status='用餐中'。"),
    ("body", "收款流程：payCurrentOrder 校验订单非空，插入 payment_record，更新 dining_order 为已结清；若支付方式为会员卡，则扣减 restaurant_member 余额或积分，并写入 member_balance_log / member_points_log。"),
    ("body", "营业统计：overview 方法按日期范围聚合 payment_record.amount 与 order_item 销量，返回 BusinessOverview 供店长端图表展示。上述服务方法均通过手写 SQL 实现，便于课程设计中理解 SQL 与 Java 的直接映射关系。"),
]

CH3_MANAGER = [
    ("Heading 1", "第3章  系统实现"),
    ("body", "本章从店长端视角阐述臻膳管家系统的实现过程。店长端前端位于 frontend/manager/ManagerApp.vue，基于 Vue 3 组合式 API 开发，通过 shared/api.js 封装 fetchJson 与后端通信。店长端面向 MANAGER 角色，提供营业分析、收款、菜品管理、会员管理与桌位管理五大功能模块。"),
    ("Heading 2", "3.1  店长端前端架构与页面组织"),
    ("body", "店长端采用单页应用结构：登录后进入功能首页，点击卡片切换 activeTab（business/payment/dishes/member/tables）。各模块共享 tables、menu、currentOrder 等响应式状态，通过 loadDashboard、loadOverview、loadMemberLibrary 等函数按需拉取数据。"),
    ("body", "营业模块使用 computed 属性 trendPolyline 将 overview.revenueTrend 转换为 SVG 折线图坐标，dishSales 展示菜品销量排行；收款模块复用 PayMethodPicker 与 useMemberPayment 组合式函数。菜品模块提供 dishForm 表单，支持按中餐/西餐切换 category 选项，调用 POST/PUT/DELETE /api/restaurant/menu-items 完成增改下架。"),
    ("body", "店长端页面组织结构如图3-1所示。"),
    ("Normal", "图3-1  店长端页面组织结构图"),
    ("Normal", "在明确页面结构与数据流后，以下展示核心前端代码："),
    ("body", "const saveDish = async () => {"),
    ("body", "  const payload = { ...dishForm.value, price: Number(dishForm.value.price) }"),
    ("body", "  const url = editingDishId.value ? `/api/restaurant/menu-items/${editingDishId.value}` : '/api/restaurant/menu-items'"),
    ("body", "  await fetchJson(url, { method: editingDishId.value ? 'PUT' : 'POST', body: JSON.stringify(payload) })"),
    ("body", "  await loadDashboard()"),
    ("body", "}"),
    ("body", "const loadOverview = async () => {"),
    ("body", "  overview.value = await fetchJson(`/api/restaurant/overview?start=${rangeForm.value.start}&end=${rangeForm.value.end}`)"),
    ("body", "}"),
    ("Caption", "图3-2  店长端核心功能代码"),
    ("Heading 2", "3.2  营业与会员桌位模块实现"),
    ("body", "会员模块：loadMemberLibrary 调用 GET /api/restaurant/members/library 获取会员列表、充值记录、余额与积分流水；createMember 提交开卡信息，rechargeMember 完成充值并刷新会员库。"),
    ("body", "桌位模块：createTable 通过 POST /api/restaurant/tables 新增桌位，deleteTable 软删除（active=false）；tables 面板展示 area、seats、guestCount、status 及当前点单摘要，便于店长掌握前厅实况。"),
    ("Normal", "样式方面，style.css 为 manager-topbar、manager-home-grid、income-card 等类提供独立主题，themeImages.js 配置各 Tab 背景图，dishImage.js 通过版本号参数实现菜品图片缓存刷新。店长端营业与菜品管理界面如图3-2所示。"),
]

CONCLUSION_SERVER = [
    ("Heading 1", "结论"),
    ("body", "本研究围绕餐厅数字化管理需求，设计并实现了基于 Spring Boot 与 Vue 3 的臻膳管家系统服务端。服务端通过 REST API 将桌位、订单、收款、菜品、会员等业务统一建模，采用 JdbcTemplate + H2 实现轻量级持久化，在保证功能完整的同时降低了框架学习成本，适合 Web 全栈课程设计场景。"),
    ("body", "在实现层面，服务端完整支撑了点单—收款—统计业务闭环，接口设计清晰、事务边界明确、异常处理统一。dashboard 接口被服务员端与店长端复用，overview 与 members 接口为管理决策提供数据基础，体现了「一套后端、多端接入」的架构优势。测试表明各接口在 IDEA 运行与 JAR 部署模式下均能稳定响应。"),
    ("body", "后续可在服务端引入 Spring Security 与 JWT 鉴权、迁移至 MySQL 生产库、增加操作日志与数据备份机制，以进一步提升系统的安全性与可运维性。总体而言，本服务端实现达到了课程设计对 Java 后端开发的技术要求。"),
]

CONCLUSION_MANAGER = [
    ("Heading 1", "结论"),
    ("body", "本研究从店长端交互与业务管理角度，完成了臻膳管家餐厅管理系统管理端的开发与集成。店长端以 Vue 3 组件化方式组织五大功能模块，通过统一的 fetchJson 与后端 REST 接口协作，实现了营业数据可视化、菜品生命周期管理、会员运营与桌位资源管控等管理场景。"),
    ("body", "在功能实现方面，店长端完整覆盖餐厅管理者日常工作：营业模块提供按日营收趋势与菜品销量分析；菜品模块支持多菜系分类维护；会员模块打通充值、消费与积分流水；桌位模块与服务员端数据实时同步。界面采用卡片式首页与分 Tab 工作区，操作流程清晰，便于答辩演示与日常使用。"),
    ("body", "后续可在店长端增加数据导出、权限细粒度控制、移动端适配与打印小票等功能。总体而言，店长端实现充分展示了 Vue 框架在复杂表单、图表展示与多模块状态管理方面的应用能力，与服务端、服务员端共同构成完整的 Web 全栈餐厅管理解决方案。"),
]


def build_from_template(template_path, out_path, variant):
    shutil.copy2(template_path, out_path)
    doc = Document(out_path)
    styles = load_template_styles(doc)

    update_cover(doc)
    update_toc(doc, variant)

    ch1_idx = find_idx(doc, "第1章")
    ch2_idx = find_idx(doc, "第2章")
    ch3_idx = find_idx(doc, "第3章")
    conclusion_idx = find_idx(doc, "结论")
    attachment_idx = find_idx(doc, "附件")

    if min(ch1_idx, ch2_idx, ch3_idx, conclusion_idx, attachment_idx) < 0:
        raise RuntimeError("模板章节结构不完整，无法定位替换范围")

    ch1_content = [("Heading 1", "第1章  选题说明")] + CH1
    replace_range(doc, styles, ch1_idx, ch2_idx, ch1_content)

    ch2_idx = find_idx(doc, "第2章")
    ch3_idx = find_idx(doc, "第3章")
    replace_range(doc, styles, ch2_idx, ch3_idx, CH2)

    ch3_idx = find_idx(doc, "第3章")
    conclusion_idx = find_idx(doc, "结论")
    ch3_content = CH3_SERVER if variant == "server" else CH3_MANAGER
    replace_range(doc, styles, ch3_idx, conclusion_idx, ch3_content)

    conclusion_idx = find_idx(doc, "结论")
    attachment_idx = find_idx(doc, "附件")
    conclusion_content = CONCLUSION_SERVER if variant == "server" else CONCLUSION_MANAGER
    replace_range(doc, styles, conclusion_idx, attachment_idx, conclusion_content)

    doc.save(out_path)


def main():
    template = find_template()
    build_from_template(template, OUT_SERVER, "server")
    build_from_template(template, OUT_MANAGER, "manager")
    print(f"Generated: {OUT_SERVER}")
    print(f"Generated: {OUT_MANAGER}")


if __name__ == "__main__":
    main()
