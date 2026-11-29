#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""生成实验五报告 DOCX。

用法：
    python scripts/build_report.py

说明：
- 以模板的封面信息表为基础，保留页眉/页面设置；
- 删除模板中第三、四部分的“要求文字”与最后的填写说明；
- 按模板 1-13 点生成正文，并插入 docs/figures、docs/shots 中的配图。
"""

from __future__ import annotations

from pathlib import Path

from docx import Document
from docx.enum.table import WD_ALIGN_VERTICAL, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
DOCS = ROOT / "docs"
SHOTS = DOCS / "shots"
FIGS = DOCS / "figures"
ASSETS = DOCS / "report-assets"
ASSETS.mkdir(parents=True, exist_ok=True)

TEMPLATE = DOCS / "实验题目5（实验报告模板） - 2026秋版.docx"
OUTPUT = DOCS / "5-20240648-张豪杰-基于网络爬虫的新闻网站.docx"

RED = "A6192E"
INK = "1B1714"
MUTED = "6F6558"
LIGHT = "F7F2E9"
CODE_BG = "F3EFE6"


# ---------------------------------------------------------------------------
# 基础排版工具
# ---------------------------------------------------------------------------
def set_run_font(run, name="宋体", size=10.5, bold=False, color=None, italic=False):
    run.font.name = name
    run._element.get_or_add_rPr().rFonts.set(qn("w:eastAsia"), name)
    run.font.size = Pt(size)
    run.font.bold = bold
    run.font.italic = italic
    if color:
        run.font.color.rgb = RGBColor.from_string(color)


def add_body(text, indent=True, bold_lead=None, size=10.5, color=INK, space_after=3):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.line_spacing = 1.5
    pf.space_before = Pt(0)
    pf.space_after = Pt(space_after)
    if indent:
        pf.first_line_indent = Pt(size * 2)
    if bold_lead:
        r = p.add_run(bold_lead)
        set_run_font(r, "宋体", size, True, RED)
    r = p.add_run(text)
    set_run_font(r, "宋体", size, False, color)
    return p


def add_h1(text):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(12)
    p.paragraph_format.space_after = Pt(8)
    p.paragraph_format.keep_with_next = True
    r = p.add_run(text)
    set_run_font(r, "黑体", 16, True, RED)
    return p


def add_h2(text):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(10)
    p.paragraph_format.space_after = Pt(4)
    p.paragraph_format.keep_with_next = True
    r = p.add_run(text)
    set_run_font(r, "黑体", 13, True, INK)
    return p


def add_h3(text):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(6)
    p.paragraph_format.space_after = Pt(2)
    p.paragraph_format.keep_with_next = True
    r = p.add_run(text)
    set_run_font(r, "黑体", 11.5, True, INK)
    return p


def add_bullet(text, size=10.5):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.line_spacing = 1.5
    pf.space_before = Pt(0)
    pf.space_after = Pt(2)
    pf.left_indent = Pt(size * 2)
    pf.first_line_indent = Pt(-size)
    r = p.add_run("· ")
    set_run_font(r, "宋体", size, True, RED)
    r = p.add_run(text)
    set_run_font(r, "宋体", size, False, INK)
    return p


def add_caption(text, size=10, color=MUTED, keep_next=False):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(2)
    p.paragraph_format.space_after = Pt(8)
    p.paragraph_format.keep_with_next = keep_next
    r = p.add_run(text)
    set_run_font(r, "宋体", size, False, color)
    return p


def add_figure(path: Path, width_cm: float, caption: str):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(4)
    p.paragraph_format.space_after = Pt(0)
    p.paragraph_format.keep_with_next = True
    p.add_run().add_picture(str(path), width=Cm(width_cm))
    add_caption(caption)


def shade_cell(cell, fill: str):
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:fill"), fill)
    tc_pr.append(shd)


def set_cell_margins(cell, top=40, start=70, bottom=40, end=70):
    tc_pr = cell._tc.get_or_add_tcPr()
    mar = OxmlElement("w:tcMar")
    for tag, value in (("top", top), ("start", start), ("bottom", bottom), ("end", end)):
        node = OxmlElement(f"w:{tag}")
        node.set(qn("w:w"), str(value))
        node.set(qn("w:type"), "dxa")
        mar.append(node)
    tc_pr.append(mar)


def set_cell_text(cell, text, bold=False, size=9, color=INK, align=WD_ALIGN_PARAGRAPH.LEFT):
    cell.text = ""
    p = cell.paragraphs[0]
    p.alignment = align
    p.paragraph_format.space_before = Pt(0)
    p.paragraph_format.space_after = Pt(0)
    p.paragraph_format.line_spacing = 1.15
    r = p.add_run(str(text))
    set_run_font(r, "宋体", size, bold, color)


def set_table_borders(table, color="B9AB98"):
    tbl_pr = table._tbl.tblPr
    borders = OxmlElement("w:tblBorders")
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        element = OxmlElement(f"w:{edge}")
        element.set(qn("w:val"), "single")
        element.set(qn("w:sz"), "4")
        element.set(qn("w:space"), "0")
        element.set(qn("w:color"), color)
        borders.append(element)
    tbl_pr.append(borders)


def prevent_row_split(row):
    tr_pr = row._tr.get_or_add_trPr()
    cant_split = OxmlElement("w:cantSplit")
    tr_pr.append(cant_split)


def add_table(headers, rows, widths, caption=None, font_size=9, header_fill=RED):
    if caption:
        add_caption(caption, keep_next=True)
    table = doc.add_table(rows=1, cols=len(headers))
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    table.autofit = False
    set_table_borders(table)
    tbl_pr = table._tbl.tblPr
    layout = OxmlElement("w:tblLayout")
    layout.set(qn("w:type"), "fixed")
    tbl_pr.append(layout)

    hdr = table.rows[0]
    prevent_row_split(hdr)
    tr_pr = hdr._tr.get_or_add_trPr()
    tbl_header = OxmlElement("w:tblHeader")
    tbl_header.set(qn("w:val"), "true")
    tr_pr.append(tbl_header)
    for i, head in enumerate(headers):
        cell = hdr.cells[i]
        cell.width = Cm(widths[i])
        shade_cell(cell, header_fill)
        set_cell_margins(cell)
        cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
        set_cell_text(cell, head, bold=True, size=font_size, color="FFFDF8",
                      align=WD_ALIGN_PARAGRAPH.CENTER)

    for ri, row in enumerate(rows):
        table_row = table.add_row()
        prevent_row_split(table_row)
        cells = table_row.cells
        for ci, value in enumerate(row):
            cell = cells[ci]
            cell.width = Cm(widths[ci])
            set_cell_margins(cell)
            cell.vertical_alignment = WD_ALIGN_VERTICAL.CENTER
            set_cell_text(cell, value, size=font_size, color=INK,
                          align=WD_ALIGN_PARAGRAPH.LEFT if ci > 0 else WD_ALIGN_PARAGRAPH.CENTER)
            if ri % 2 == 1:
                shade_cell(cell, "FBF7EF")
    doc.add_paragraph().paragraph_format.space_after = Pt(2)
    return table


def add_code(text, size=8.5):
    table = doc.add_table(rows=1, cols=1)
    table.alignment = WD_TABLE_ALIGNMENT.CENTER
    set_table_borders(table, "D8CDBB")
    cell = table.rows[0].cells[0]
    shade_cell(cell, CODE_BG)
    set_cell_margins(cell, top=70, start=100, bottom=70, end=100)
    cell.text = ""
    lines = text.strip("\n").split("\n")
    first = True
    for line in lines:
        p = cell.paragraphs[0] if first else cell.add_paragraph()
        first = False
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(0)
        p.paragraph_format.line_spacing = 1.0
        r = p.add_run(line if line else " ")
        set_run_font(r, "Consolas", size, False, "2F2A24")
    doc.add_paragraph().paragraph_format.space_after = Pt(2)


def add_page_number_footer():
    footer = doc.sections[0].footer
    p = footer.paragraphs[0]
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run("第 ")
    set_run_font(r, "宋体", 9, False, MUTED)
    run = p.add_run()
    fld_begin = OxmlElement("w:fldChar")
    fld_begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = "PAGE"
    fld_end = OxmlElement("w:fldChar")
    fld_end.set(qn("w:fldCharType"), "end")
    run._r.append(fld_begin)
    run._r.append(instr)
    run._r.append(fld_end)
    set_run_font(run, "宋体", 9, False, MUTED)
    r = p.add_run(" 页")
    set_run_font(r, "宋体", 9, False, MUTED)


def crop_copy(src: Path, dst: Path, box=None, max_width=None):
    image = Image.open(src)
    if box:
        image = image.crop(box)
    if max_width and image.width > max_width:
        ratio = max_width / image.width
        image = image.resize((max_width, int(image.height * ratio)), Image.LANCZOS)
    image.convert("RGB").save(dst, "JPEG", quality=88, optimize=True)
    return dst


# ---------------------------------------------------------------------------
# 1. 处理模板
# ---------------------------------------------------------------------------
doc = Document(str(TEMPLATE))

# 页眉：模板来自实验四，把“实验报告4”改为“实验报告5”
for p in doc.sections[0].header.paragraphs:
    for r in p.runs:
        if r.text.strip() == "4":
            r.text = "5"
        elif r.text.strip() == "4 ":
            r.text = "5 "

# 正常样式：中文宋体 10.5pt，1.5 倍行距
normal = doc.styles["Normal"]
normal.font.name = "宋体"
normal._element.get_or_add_rPr().rFonts.set(qn("w:eastAsia"), "宋体")
normal.font.size = Pt(10.5)
normal.paragraph_format.line_spacing = 1.5

# 删除模板的最后两行（第三、四部分的要求说明）
table = doc.tables[0]
for row in list(table.rows)[7:]:
    table._tbl.remove(row._tr)

# 封面“实验项目内容/要求”行字号略小一点，避免表格溢出到第 2 页
for cell in table.rows[6].cells:
    for p in cell.paragraphs:
        p.paragraph_format.line_spacing = 1.15
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(0)
        for r in p.runs:
            r.font.size = Pt(10.5)

# 删除表格后的“实验报告填写说明”
for p in list(doc.paragraphs)[3:]:
    p._element.getparent().remove(p._element)

add_page_number_footer()

# 准备报告截图（裁剪到适合 Word 的比例）
home_img = crop_copy(SHOTS / "home-final.png", ASSETS / "home-report.jpg", (0, 0, 1440, 1550))
detail_img = crop_copy(SHOTS / "news-detail-final.png", ASSETS / "detail-report.jpg", (0, 0, 1440, 1780))
mobile_img = crop_copy(SHOTS / "mobile-home.png", ASSETS / "mobile-report.jpg", (0, 0, 780, 1500))
login_img = crop_copy(SHOTS / "login-clean.png", ASSETS / "login-report.jpg", max_width=1440)
dashboard_img = crop_copy(SHOTS / "admin-dashboard-live.png", ASSETS / "dashboard-report.jpg", max_width=1440)
source_test_img = crop_copy(SHOTS / "admin-source-test.png", ASSETS / "source-test-report.jpg", (360, 120, 1080, 620))
task_img = crop_copy(SHOTS / "admin-task-detail.png", ASSETS / "task-report.jpg", max_width=1440)
monitor_img = crop_copy(SHOTS / "admin-monitor-live.png", ASSETS / "monitor-report.jpg", max_width=1440)
schedule_img = crop_copy(SHOTS / "admin-schedules.png", ASSETS / "schedule-report.jpg", max_width=1440)
category_img = crop_copy(SHOTS / "admin-categories.png", ASSETS / "category-report.jpg", max_width=1440)
ai_img = crop_copy(SHOTS / "ai-collab-window.png", ASSETS / "ai-report.jpg", max_width=1721)

# ---------------------------------------------------------------------------
# 2. 第三部分：实验过程或算法
# ---------------------------------------------------------------------------
doc.add_page_break()
add_h1("三、实验过程或算法")

add_body("本实验按“需求分析 → 数据建模 → 抓取核心 → REST 接口 → Vue 前端 → 联调与测试 → 文档与报告”的顺序推进。"
         "项目名为 NewsHub（重大新闻聚合平台），代码位于 F:\\Code\\java-ee-course\\exp5-newshub，"
         "数据库为 MySQL 8 的 exp5_news，后端 Spring Boot 3.3.5 + Java 21，前端 Vue 3.5 + Vite 5。"
         "默认抓取重庆大学官网“重大新闻”下的焦点新闻、综合新闻、媒体重大三个公开栏目，"
         "并提供参数化 HTML 新闻源配置；其能力边界是“可直接取得服务端 HTML、分页可表达、无需登录/WAF”的同类站点，"
         "不是任意站点只改配置即可接入。")

# 1 软件功能
add_h2("1. 软件功能")
add_body("NewsHub 分为前台阅读、账号体系、后台抓取控制台三部分。前台面向普通读者，"
         "提供首页头条、分类浏览、搜索、新闻详情、热榜、收藏与公开的抓取动态；"
         "后台面向管理员，提供新闻源配置、测试解析、抓取任务、条目级进度、日志与线程池监控。"
         "功能组织如图 1 所示。")
add_figure(FIGS / "01-功能组织图.png", 14.4, "图 1 功能组织图")
add_body("前台的具体功能包括：")
add_bullet("首页：大字 Hero 展示最新焦点新闻，按分类切换，展示最新聚合、热榜、抓取动态。")
add_bullet("搜索：在标题与摘要中检索，支持分页；搜索参数走 MyBatis 参数绑定，不做 SQL 拼接。")
add_bullet("详情：分类、标题、发布时间、来源、阅读量、封面、正文、相关阅读；正文经过 XSS 白名单清洗。")
add_bullet("收藏：登录后收藏/取消收藏，收藏数原子更新，重复点击幂等。")
add_bullet("热榜：按阅读量、收藏量、发布时间综合排序，60 秒 Caffeine 缓存。")
add_bullet("抓取动态：公开累计新闻、今日新增、本地图片、累计阅读与最近任务，不暴露内部线程池细节。")
add_body("后台的具体功能包括：")
add_bullet("新闻源配置：名称、编码、分类、列表 URL、列表项/标题/链接/日期选择器、下一页选择器、"
           "详情标题/日期/正文选择器、来源正则、编码、QPS、最大页数等全部参数化；"
           "仅适用于服务端 HTML 站点，JS 渲染、JSON API、WAF/412、登录/验证码页面不在此列。")
add_bullet("测试解析：保存前真实抓取列表第一页与第一条详情，返回命中条数、样例、正文长度与 warnings。")
add_bullet("抓取任务：全量/增量、新建、取消、断点续爬、失败重试；任务详情展示每个 URL 的状态、HTTP 状态、耗时与错误。")
add_bullet("定时任务：每个新闻源配置独立 cron，后台可启停、修改最大页数、立即运行；调度器扫描到期策略并创建增量任务。")
add_bullet("分类管理：分类编码、名称、颜色、排序与启停；前台顶部导航与页脚从接口加载，不再写死三个分类；无引用的分类可删除，有引用时拒绝并提示。")
add_bullet("线程池监控：5 个池的 core/max/active/queue/completed、实时曲线、JVM Heap、CPU、Prometheus 指标。")
add_bullet("操作审计：新闻源与任务的写操作写入 sys_audit_log，记录操作者、目标、IP。")

# 2 创新点
add_h2("2. 创新点或特色")
add_bullet("参数化 HTML 新闻源：抓取器不认识任何具体站点，只执行 news_source 中的 CSS 选择器与分页规则；"
           "对“服务端 HTML、分页为链接/模板、无需登录/WAF”的同类站点，新增一行配置并经“测试解析”通过后接入。"
           "JS 动态渲染、JSON API、WAF/412、无限滚动站点需要新增浏览器/API 连接器，不能只改配置。")
add_bullet("两级生产者-消费者流水线：列表发现 → 有界 fetch 队列 → 详情抓取（IO 池）→ 有界 parse 队列 → "
           "解析入库（CPU 池）→ image 池；队列满时 CallerRunsPolicy 让提交者执行，形成反压，避免无界队列 OOM。")
add_bullet("增量去重与断点续爬：URL MD5 唯一索引 + INSERT ... ON DUPLICATE KEY UPDATE 幂等；"
           "增量模式连续 15 条已存在自动停止；取消/进程强杀后只处理 PENDING/FAILED 条目。")
add_bullet("图片本地化：正文图片按 URL MD5 去重、限速下载、JPEG/PNG 压缩、原子写入，并改写正文 img src；"
           "源站外链失效后新闻仍可展示。")
add_bullet("全链路可观测：taskId 贯穿 crawl_task/crawl_item/crawl_log；5 个线程池的自定义 Micrometer Gauge；"
           "后台 2 秒轮询，Prometheus 可长期采集。")
add_bullet("定时策略产品化：crawl_schedule 按源保存 cron、max_pages、next_run_time；调度器每 30 秒扫描到期策略，"
           "任务创建成功后才推进 next_run_time，启动失败保留本次到期时间重试，重启不丢计划；同源任务互斥，避免重复抓取。")
add_bullet("工程安全：SSRF 防护（只允许公网 http(s)，拒绝回环/内网/CGNAT）、Jsoup + DOMPurify 双层 XSS 清洗、"
           "JWT 黑名单、BCrypt、登录失败限流、审计日志。")

# 3 总体设计思想
add_h2("3. 总体设计思想")
add_h3("（1）前后端分离与契约优先")
add_body("前端是独立 Vue SPA，通过 /api 访问后端；开发期 Vite 代理，生产可 Nginx 托管。"
         "后端统一返回 {code,message,data,traceId}，HTTP 状态码只表达传输层结果，业务结果一律看 code；"
         "traceId 同时写入响应头与日志 MDC，便于用户报错时定位日志。分页统一为 total/page/size/pages/list。")
add_h3("（2）配置驱动而不是硬编码")
add_body("抓取层的核心是 SourceParser + NewsSource 配置。列表项、标题、链接、日期、下一页、正文、来源正则、"
         "编码、QPS、最大页数都保存在数据库。对同样是服务端渲染 HTML、分页可表达的同类站点，"
         "通常不需要修改 Java 代码，通常只需把选择器写入配置、在后台点“测试解析”验证，然后启动增量任务；"
         "但这不是“任意站点通用”：JS/WAF/API/登录站点需要额外连接器，配置前必须先确认页面结构。")
add_h3("（3）并发与反压")
add_body("抓取是 IO 密集，解析是 CPU 密集，两者必须隔离，否则解析慢会拖住抓取。"
         "项目将任务拆成 5 个显式线程池：list、fetch、parse、image、task。所有队列有界，"
         "拒绝策略使用 CallerRunsPolicy：池满时提交者自己执行，生产端自然降速。"
         "任务线程只负责“发现 + 提交”，不等待每条详情，pending 计数归零后再结算任务。")
add_h3("（4）幂等、可恢复与可观测")
add_body("任何“先查后写”的并发逻辑都可能漏，因此去重依赖数据库唯一索引与原子 SQL；"
         "收藏计数依赖影响行数；任务恢复依赖 crawl_item 的 URL 级状态；观测依赖 LongAdder 计数 + "
         "每 2 秒刷库 + Micrometer。最终做到“重复抓取不重复、进程崩溃可续爬、任何失败可追溯”。")

# 4 设计模式
add_h2("4. 设计模式的使用")
add_table(
    ["模式", "落点", "作用"],
    [
        ["策略 Strategy", "SourceParser + NewsSource 配置；PasswordEncoder；RejectedExecutionHandler",
         "同一套抓取代码适配不同站点、不同限速与不同密码算法"],
        ["工厂方法 Factory Method", "Result.ok/fail；Jwts.builder()；HttpRequest.newBuilder()",
         "统一对象创建入口，减少散落的构造逻辑"],
        ["建造者 Builder", "JJWT、HttpRequest、ThreadPoolTaskExecutor 配置",
         "复杂对象分步构造，参数可读"],
        ["模板方法 Template Method", "CrawlTaskRunner 的发现→抓取→解析→入库流程",
         "固定流水线骨架，站点差异下沉到配置与解析器"],
        ["代理 Proxy", "Spring AOP 的 @Transactional、@PreAuthorize",
         "事务与权限横切，不污染业务代码"],
        ["观察者 Observer", "ApplicationReadyEvent → CrawlRecovery",
         "启动时恢复中断任务，不阻塞主启动流程"],
        ["责任链 Chain", "Spring Security FilterChain（TraceId→JWT→授权）",
         "请求逐层处理，认证/授权可组合"],
        ["单例 Singleton", "Spring Bean、线程池、限速器",
         "全局共享资源，避免重复创建"],
        ["值对象 / DTO", "NewsListVO、NewsDetailVO、SourceVO 等",
         "隔离 PO 与接口契约，避免 Controller 暴露实体"]
    ],
    widths=[3.0, 7.0, 4.6],
    caption="表 1 项目中使用的设计模式"
)

# 5 程序结构
add_h2("5. 程序的结构或者架构")
add_h3("（1）代码组织结构")
add_body("后端按 common/config/security/entity/mapper/crawler/service/controller/dto 分层。"
         "crawler 内部再按 fetch、parse、image、store 拆分，抓取编排由 CrawlTaskRunner、CrawlTaskContext、"
         "CrawlTaskManager、CrawlProgressReporter、CrawlRecovery、CrawlScheduleDispatcher 协作完成。")
add_code("""
com.zhj.newshub
├── common        Result / ResultCode / PageResult / TraceId / GlobalExceptionHandler
├── config        NewsHubProperties / 线程池 / Security / MyBatis / Jackson / OpenAPI
├── security      JwtUtil / JwtAuthenticationFilter / LoginUser / TokenBlacklist
├── entity        11 个表实体
├── mapper        MyBatis-Plus Mapper + NewsMapper.xml
├── crawler
│   ├── fetch     HttpPageFetcher / HostRateLimiter / UrlNormalizer / UrlSafetyValidator
│   ├── parse     SourceParser / ListPageResult / ArticleResult
│   ├── image     ImageLocalizer
│   ├── store     NewsStoreService
│   └── 任务编排  Runner / Context / Manager / ProgressReporter / Recovery / ScheduleDispatcher
├── service       业务接口与实现
├── controller    前台 + controller.admin
└── dto           request / response
""")
add_h3("（2）软件设计架构")
add_body("整体架构如图 2 所示。前端负责阅读与后台交互；后端负责 REST、JWT、抓取流水线、解析、入库；"
         "MySQL 存业务数据；图片存本地目录并通过 /uploads/news/** 映射；抓取目标为重庆大学官网。"
         "抓取与 Web 在同一个 Spring Boot 进程中，但通过线程池隔离，默认关闭启动自动抓取，避免开发时打满线程。")
add_figure(FIGS / "02-总体架构图.png", 14.4, "图 2 总体架构图")
add_h3("（3）部署架构")
add_body("开发环境：前端 Vite 5173，后端 Spring Boot 8080，MySQL Docker 3306。"
         "生产环境可将 frontend/dist 交给 Nginx，/api 与 /uploads 反向代理到后端；后端打成可执行 jar，"
         "通过环境变量覆盖 DB_HOST/DB_USER/DB_PASSWORD/JWT_SECRET/IMAGE_STORE_DIR，"
         "不把密码和密钥写死在镜像里。")

# 6 流程图
add_h2("6. 程序主要执行流程图")
add_body("抓取任务的核心是“发现—抓取—解析—入库”四级流水线，线程模型如图 3 所示。"
         "任务线程发现列表页，把详情 URL 写入 crawl_item(PENDING) 并提交到 fetch 池；"
         "fetch 池按域名令牌桶限速、失败指数退避重试，成功后把 HTML 交给 parse 池；"
         "parse 池做 Jsoup 解析、XSS 清洗、图片本地化，最后用 INSERT ... ON DUPLICATE KEY UPDATE 幂等入库。"
         "任何阶段失败都写 crawl_log，解析失败额外保存 HTML 快照。")
add_figure(FIGS / "03-线程模型图.png", 14.4, "图 3 抓取流水线线程模型")
add_body("任务从创建到结束的时序如图 4 所示。任务状态为 PENDING/RUNNING/SUCCESS/PARTIAL/FAILED/CANCELED/STOPPED；"
         "条目状态为 PENDING/FETCHING/PARSING/SUCCESS/SKIPPED/FAILED。取消时未处理条目不记为 SKIPPED，"
         "而是回退 PENDING；应用重启时把遗留 RUNNING/PENDING 任务标记 STOPPED，恢复后只处理未完成条目。")
add_figure(FIGS / "05-抓取任务时序图.png", 14.4, "图 4 抓取任务时序图")

# 7 接口
add_h2("7. 前后端交互接口设计")
add_body("接口统一以 /api 为前缀，除登录/注册/公开 GET 外均需 Authorization: Bearer <JWT>。"
         "成功 code=0；1xxx 为请求/认证，2xxx 为业务，3xxx 为抓取，5xxx 为系统。"
         "分页参数 page 从 1 开始，size 最大 50；返回 {total,page,size,pages,list}。")
add_table(
    ["方法", "路径", "权限", "说明"],
    [
        ["POST", "/api/auth/login", "公开", "登录，返回 JWT + 用户"],
        ["POST", "/api/auth/register", "公开", "注册并自动登录"],
        ["POST", "/api/auth/logout", "登录", "令牌加入黑名单"],
        ["GET", "/api/news", "公开", "列表：分类、关键词、分页、排序"],
        ["GET", "/api/news/{id}", "公开", "详情，10 分钟内同 IP 只计一次浏览"],
        ["GET", "/api/news/hot", "公开", "热榜"],
        ["GET", "/api/news/{id}/related", "公开", "相关阅读"],
        ["GET", "/api/categories", "公开", "分类 + 各分类新闻数"],
        ["GET", "/api/stats/crawl", "公开", "公开抓取动态"],
        ["GET/POST/DELETE", "/api/favorites/**", "登录", "收藏列表、收藏、取消收藏"],
        ["GET", "/api/admin/dashboard", "ADMIN", "仪表盘"],
        ["GET", "/api/admin/metrics", "ADMIN", "线程池 + JVM 指标"],
        ["GET/POST/PUT/DELETE", "/api/admin/sources/**", "ADMIN", "新闻源 CRUD + 测试解析"],
        ["GET/POST", "/api/admin/tasks/**", "ADMIN", "任务列表、新建、取消、续爬、条目、日志"]
    ],
    widths=[3.2, 6.4, 2.2, 3.0],
    caption="表 2 主要 REST 接口"
)
add_body("以“新建抓取任务”为例，前端提交 {sourceId,mode,maxPages}，后端在同一个事务中插入 crawl_task(PENDING)，"
         "再把任务提交到 task 线程池；接口立即返回任务编号，前端轮询任务详情和 /api/admin/metrics。"
         "这样 HTTP 请求不会被抓取阻塞，任务进度通过 crawl_task 的计数与监控页实时展示。")
add_body("统一响应示例：")
add_code("""
{
  "code": 0,
  "message": "ok",
  "data": { "total": 133, "page": 1, "size": 10, "pages": 14, "list": [ ... ] },
  "traceId": "5c4809701f2f49bb"
}
""")

# 8 安全
add_h2("8. 安全设计")
add_table(
    ["风险", "措施"],
    [
        ["密码泄露", "BCrypt(10) 加盐存储；接口不返回密码字段"],
        ["会话劫持", "无状态 JWT；注销进 Caffeine 黑名单；默认 2 小时过期"],
        ["越权", "/api/admin/** 路径 + @PreAuthorize 双重保护；收藏按 userId 隔离"],
        ["SQL 注入", "MyBatis #{} 参数绑定；排序字段白名单；分页 size 上限 50"],
        ["XSS", "后端 Jsoup Safelist 白名单；前端 DOMPurify 二次清洗；CSP 类响应头"],
        ["SSRF", "只允许公网 http(s)；拒绝回环/内网/链路本地/CGNAT；DNS 结果缓存 10 分钟"],
        ["暴力登录", "同 IP+用户名 5 次/5 分钟失败限流"],
        ["抓取滥用", "单域名页面 QPS≤1；同源任务互斥；失败退避；只抓公开页面"],
        ["误操作", "新闻源与任务写操作审计；删除为逻辑删除；参数校验"],
        ["信息泄露", "统一异常不返回堆栈；公开抓取状态不暴露线程池与失败 URL"]
    ],
    widths=[3.0, 11.2],
    caption="表 3 安全设计"
)
add_body("SSRF 是爬虫系统容易被忽视的风险：新闻源 URL 由管理员配置，如果不校验，"
         "攻击者可以把 listUrl 指向 http://127.0.0.1:8080/actuator 或云厂商 metadata 地址。"
         "UrlSafetyValidator 在发请求前解析 DNS，遇到回环、站点本地、链路本地、CGNAT、IPv6 唯一本地地址直接拒绝；"
         "实测 http://127.0.0.1:8080/actuator 被拒绝，错误信息写入测试解析结果。")

# 9 Spring Boot
add_h2("9. SpringBoot 的详细使用说明")
add_body("后端使用 Spring Boot 3.3.5，依赖 Spring Web、Security、AOP、Validation、Actuator、"
         "MyBatis-Plus 3.5.9、MySQL Connector/J、Caffeine、JJWT、springdoc-openapi。"
         "主要使用方式如下：")
add_table(
    ["能力", "用法"],
    [
        ["自动配置", "spring-boot-starter-web/security/aop/validation/actuator，减少 XML 与手工 Bean"],
        ["外部化配置", "@ConfigurationProperties(prefix=\"newshub\") 绑定线程池、JWT、图片、限速；环境变量覆盖 DB_*、JWT_SECRET"],
        ["依赖注入", "构造器注入 + @Qualifier 指定 5 个线程池；lombok.config 复制 @Qualifier 注解"],
        ["事务", "@Transactional 用于入库、收藏、新闻源写操作；单条新闻入库与图片记录同事务"],
        ["AOP", "方法级权限、事务代理；统一异常处理与 traceId 过滤器"],
        ["定时任务", "crawl_schedule 按源保存 cron；CrawlScheduleDispatcher 每 30 秒扫描到期策略并创建增量任务"],
        ["异步", "ThreadPoolTaskExecutor 显式命名线程，MdcTaskDecorator 传播 traceId"],
        ["健康与指标", "Actuator + Micrometer + Prometheus registry；自定义 newshub.crawl.pool.* Gauge"],
        ["接口文档", "springdoc-openapi，/swagger-ui.html"],
        ["测试", "spring-boot-starter-test + JUnit 5 + AssertJ，22 个纯单元测试不依赖 MySQL"]
    ],
    widths=[3.2, 11.0],
    caption="表 4 Spring Boot 使用方式"
)
add_body("配置示例（application.yml 节选）：")
add_code("""
newshub:
  jwt:
    secret: ${JWT_SECRET:newshub-cqu-news-crawler-jwt-secret-key-change-me-2026}
    expire-seconds: 7200
  crawl:
    page-qps: 1.0
    asset-qps: 4.0
    max-images-per-article: 4
    image-store-dir: ${IMAGE_STORE_DIR:./data/news-images}
    pools:
      fetch: { core-size: 4, max-size: 8, queue-capacity: 200 }
      parse: { core-size: 0, max-size: 0, queue-capacity: 500 }   # 0 = CPU 核数
""")

# 10 数据库
add_h2("10. 实体类和数据库表的详细设计")
add_body("数据库共 11 张表：sys_user、news_category、news_source、news、news_image、crawl_task、"
         "crawl_item、crawl_log、crawl_schedule、favorite、sys_audit_log。核心关系如图 5 所示。")
add_figure(FIGS / "04-数据库ER图.png", 13.8, "图 5 核心数据模型（ER 图）")
add_table(
    ["表", "作用", "关键字段 / 索引"],
    [
        ["sys_user", "用户与角色", "username UK、password(BCrypt)、role、status、deleted"],
        ["news_category", "新闻分类", "code UK、name、color、sort_order、enabled"],
        ["news_source", "参数化新闻源", "code UK、list_url、各选择器、qps、max_pages、config_version"],
        ["news", "新闻主表", "url_md5 UK、title、content_html、publish_time、view_count、status"],
        ["news_image", "图片本地化", "url_md5 UK、news_id、local_path、file_size"],
        ["crawl_task", "抓取任务", "task_no UK、mode、status、total_urls、各计数、checkpoint_page"],
        ["crawl_item", "URL 级条目", "task_id+url_md5 UK、status、http_status、error_msg"],
        ["crawl_log", "抓取日志", "task_id、level、stage、message、duration_ms"],
        ["crawl_schedule", "按源定时策略", "source_id UK、cron、max_pages、enabled、next_run_time、last_task_id"],
        ["favorite", "收藏", "user_id+news_id UK"],
        ["sys_audit_log", "管理端审计", "user_id、action、target、ip"]
    ],
    widths=[3.3, 3.5, 7.4],
    caption="表 5 数据库表清单"
)
add_body("关键设计说明：")
add_bullet("news.url_md5 是规范化 URL 的 MD5，唯一索引是去重最终防线；即使内存去重失效、多线程并发写入，"
           "同一 URL 也只入库一次。")
add_bullet("news 表不存 JSON，正文 HTML 与纯文本分列，列表查询不查 content_html，避免大字段拖慢列表。")
add_bullet("crawl_item(task_id,url_md5) 唯一，每个 URL 一行；它是断点续爬与失败重试的最小单位。")
add_bullet("所有业务时间由 Java 显式写入（Asia/Shanghai）；容器 MySQL 默认 UTC，种子 SQL 显式 SET time_zone='+08:00'，"
           "避免后台时间少 8 小时。")
add_bullet("favorite 先 INSERT 再原子更新 news.favorite_count；删除按影响行数决定是否 -1。")

# 11 核心技术
add_h2("11. 核心技术、源代码及说明")
add_body("抓取核心类与职责如下表：")
add_table(
    ["类 / 包", "职责"],
    [
        ["HttpPageFetcher", "JDK HttpClient；连接/读取超时、重定向、编码探测、GBK 回退、失败重试"],
        ["SourceParser", "配置驱动的列表/详情解析；相对链接、懒加载图片、日期、来源、XSS 清洗"],
        ["UrlNormalizer / UrlSafetyValidator", "URL 规范化、MD5；SSRF 防护"],
        ["HostRateLimiter", "Guava RateLimiter 按 host 共享，页面 1 QPS / 图片 4 QPS"],
        ["ImageLocalizer", "图片下载、压缩、去重、原子写入、正文 src 改写"],
        ["NewsStoreService", "幂等入库；新闻 + 图片记录同事务"],
        ["CrawlTaskRunner", "任务编排、增量停止、取消检查、失败快照、结果结算"],
        ["CrawlTaskContext / Manager", "pending/LongAdder 计数；同源任务互斥与运行上下文"],
        ["CrawlProgressReporter / Recovery", "每 2 秒刷库；启动恢复 STOPPED"],
        ["CrawlScheduleService / Dispatcher", "按源 cron 策略；每 30 秒扫描到期任务；状态回写"],
        ["CrawlMetrics / Binder", "线程池指标 + Micrometer Gauge"]
    ],
    widths=[5.4, 8.8],
    caption="表 6 抓取核心类"
)
add_body("线程池配置（节选）：")
add_code("""
@Bean("crawlFetchExecutor")
public ThreadPoolTaskExecutor crawlFetchExecutor() {
    return build("fetch", "crawl-fetch-", properties.getCrawl().getPools().getFetch());
}

private ThreadPoolTaskExecutor build(String key, String prefix, Pool pool) {
    ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
    executor.setCorePoolSize(pool.getCoreSize());       // 4
    executor.setMaxPoolSize(pool.getMaxSize());         // 8
    executor.setQueueCapacity(pool.getQueueCapacity()); // 200
    executor.setThreadNamePrefix(prefix);
    executor.setTaskDecorator(new MdcTaskDecorator());
    executor.setRejectedExecutionHandler(new CountingCallerRunsPolicy(key, registry));
    return executor;
}
""")
add_body("幂等入库 SQL（节选）：")
add_code("""
INSERT INTO news (source_id, category_id, title, url, url_md5, content_html, ...)
VALUES (...)
ON DUPLICATE KEY UPDATE
    title = VALUES(title),
    content_html = VALUES(content_html),
    content_hash = VALUES(content_hash),
    status = 1,
    updated_at = VALUES(updated_at);
-- 不更新 view_count / favorite_count，避免覆盖用户产生的数据
""")
add_body("限速与 SSRF 校验（节选）：")
add_code("""
// 单域名页面令牌桶；已存在的限速器只允许调低，避免一个宽松的源打满整个域名
RateLimiter limiter = limiters.computeIfAbsent(host, h -> RateLimiter.create(qps));
if (limiter.getRate() > qps) limiter.setRate(qps);
limiter.acquire();

// 解析 DNS，拒绝回环/内网/CGNAT，防管理员把 listUrl 写成内网探测
if (address.isLoopbackAddress() || address.isSiteLocalAddress()
        || address.isLinkLocalAddress() || isCgnat(address)) {
    throw new FetchException("目标地址解析到内网/保留地址，已拒绝访问", 0, false);
}
""")

# 12 AI
add_h2("12. 人工智能应用情况")
add_body("本项目在开发过程中使用 DeepSeek Harness（DeepSeek 模型）作为 AI 结对工具，主要用在以下环节：")
add_bullet("需求拆解与方案对比：梳理实验要求、确定前后端分离、参数化新闻源、两级线程池、断点续爬等方案。")
add_bullet("数据库与接口设计：生成 11 张表的字段草案、REST 路径与统一响应/错误码，再由开发者按真实站点调整。")
add_bullet("样板代码生成：实体、Mapper、Controller、Vue 页面骨架、CSS 设计系统，减少重复劳动。")
add_bullet("调试与审查：定位编译错误、MyBatis only_full_group_by、取消条目状态、时区差 8 小时、"
           "详情封面重复等问题，并补充单元测试。")
add_bullet("文档与配图：把设计/测试内容整理为 Markdown，生成报告所需的功能组织、架构、线程模型、ER、时序图。")
add_body("AI 的输出全部经过本地 mvn test、真实站点抓取、接口冒烟测试与 Playwright 截图验证，"
         "并没有直接复制不可运行的代码；关键并发逻辑（pending 计数、取消回退、幂等 SQL）由开发者逐行检查并跑通。"
         "图 6 为 DeepSeek Harness 中本次实验的协作界面截图，记录了需求拆解、模板检查与报告生成过程。")
add_figure(ai_img, 14.0, "图 6 AI 协作界面截图（DeepSeek Harness）")

# 13 其他
add_h2("13. 其他需要论述和补充的内容")
add_body("可扩展性：当前聚焦重庆大学官网 HTML 抓取，新增同结构服务端 HTML 学院站点时，在后台新增 news_source，填写列表项、标题、链接、日期、"
         "详情正文选择器与 QPS，测试解析通过后即可启动增量任务；分类已可在后台维护，前台导航自动同步。"
         "这只是“同类 HTML 站点可配置接入”，不是任意站点通用：JS 动态渲染、JSON API、WAF/412、登录/验证码页面仍需新增连接器。"
         "图片存储可替换为 OSS/S3；搜索可从 LIKE 升级为 Elasticsearch；多实例部署可把令牌黑名单、限速器、任务互斥迁移到 Redis。")
add_body("礼貌抓取与合规：只抓公开新闻页面，不绕过登录、不抓个人数据；单域名 QPS≤1，图片独立限速，失败退避；"
         "新闻版权归重庆大学及原作者所有，本项目仅用于课程实验。")
add_body("已知限制：只支持服务端渲染 HTML，纯 JS 动态站点需额外浏览器渲染层；搜索使用 MySQL LIKE；"
         "图片本地化默认只取正文前 4 张（其余保留源站外链），占磁盘（当前约 54 MB）；"
         "令牌黑名单与任务互斥为单机实现；管理端暂未提供新闻编辑/下线页面。")

# ---------------------------------------------------------------------------
# 3. 第四部分：实验结果、调试过程、总结
# ---------------------------------------------------------------------------
doc.add_page_break()
add_h1("四、实验结果及分析和（或）源程序调试过程")

add_h2("（一）实验结果")
add_body("测试环境：Windows 11 amd64、JDK 21.0.12.1、Maven 3.9.16、MySQL 8.0.46（Docker mysql-rbac）、"
         "Node 24.19、Edge 158（Playwright 驱动）。后端 8080，前端 5173，数据库 exp5_news。")
add_table(
    ["指标", "结果"],
    [
        ["新闻总量", "133 条（焦点 43 / 综合 45 / 媒体 45）"],
        ["本地化图片", "295 张，约 53.7 MB；详情实测 25 个 img，23 个加载成功、0 失败"],
        ["新闻源", "3 个重庆大学栏目，全部参数化配置"],
        ["抓取任务", "14 个（含全量、增量、取消、断点续爬、强杀恢复、定时触发）"],
        ["分类管理", "分类可在后台改名称/颜色/排序/启停；无引用可删除，有引用拒绝"],
        ["定时策略", "3 条按源策略；实测启用后自动创建 SCHEDULED 任务并成功"],
        ["单元测试", "22/22 通过（解析 / URL / SSRF / 重定向 / 调度 / 分类删除）"],
        ["API 冒烟", "7/7 通过（登录、新闻、分类、热榜、抓取动态、仪表盘、线程池）"],
        ["前端构建", "2276 modules，npm run build 通过"],
        ["浏览器联调", "Playwright 全流程 0 pageerror / 0 console error"]
    ],
    widths=[3.6, 10.6],
    caption="表 7 实验结果汇总"
)
add_body("前台首页如图 7 所示：大字 Hero、分类标签、最新聚合、热榜、抓取动态，视觉上采用“学术纸张 + 重大红 + "
         "衬线标题”的编辑化风格；新闻详情如图 8，正文为宋体长文排版，图片已本地化，收藏按钮按登录态显示。")
add_figure(home_img, 13.8, "图 7 前台首页")
add_figure(detail_img, 13.5, "图 8 新闻详情页")
add_body("管理后台仪表盘如图 9：新闻总量、累计阅读、新闻源/用户、运行任务、7 日入库趋势、分类分布、"
         "最近任务与各源入库量。新闻源测试解析如图 10，保存前就能看到列表命中 14 条、详情标题、日期与正文长度。"
         "任务详情如图 11，条目级显示 URL、状态、HTTP、耗时、重试与错误；线程监控如图 12，"
         "展示 5 个线程池的活跃/线程/排队/完成数与实时曲线。")
add_figure(dashboard_img, 12.5, "图 9 管理后台仪表盘")
add_figure(source_test_img, 10.0, "图 10 新闻源测试解析")
add_figure(task_img, 13.5, "图 11 抓取任务详情")
add_figure(monitor_img, 13.0, "图 12 线程池实时监控")
add_body("移动端适配如图 13 所示，390×844 下 Hero、标题、元信息、图片与按钮均正常，无横向滚动。")
add_figure(mobile_img, 6.2, "图 13 移动端首页")
add_body("定时任务如图 14：每个源一条策略，展示 cron、最大页数、启停状态、下次运行、上次运行与上次结果；"
         "调度器每 30 秒扫描到期策略，任务创建成功后才推进 next_run_time，启动失败保留到期时间重试，避免重复触发。")
add_figure(schedule_img, 12.8, "图 14 按新闻源配置定时任务")
add_body("分类管理如图 15：分类编码用于路由，名称/颜色/排序用于展示；无新闻源/新闻引用的分类可以删除，"
         "有引用时后端拒绝并提示先迁移或停用；前台顶部导航与页脚从 /api/categories 动态加载。")
add_figure(category_img, 12.8, "图 15 分类管理")

add_h2("（二）主要问题与调试过程")
add_body("实验过程中遇到并解决了以下问题，均可在提交的代码与测试记录中追溯：")
add_table(
    ["问题", "现象", "修复"],
    [
        ["仪表盘趋势 SQL", "MySQL only_full_group_by 报错，仪表盘 500",
         "GROUP BY DATE_FORMAT(created_at,'%Y-%m-%d')"],
        ["取消任务无法续爬", "未处理条目被标记 SKIPPED，续爬误认为已完成",
         "回退 PENDING，清空 finished_at/duration（deferItem）"],
        ["增量 totalUrls=0", "只统计已提交条目，跳过项未计入",
         "createItem 时 incrementDiscovered()"],
        ["详情首图重复", "封面与正文第一张图重复展示",
         "前端 DOMParser 移除与 coverImage 相同的第一张图"],
        ["种子时间少 8 小时", "容器 UTC，CURRENT_TIMESTAMP 写入 13:52",
         "种子 SET time_zone='+08:00'，显式 updated_at=NOW()"],
        ["进程强杀后任务卡 RUNNING", "重启后状态永远 RUNNING",
         "CrawlRecovery 标记 STOPPED，只续爬未完成条目"],
        ["监控拒绝次数恒 0", "CallerRuns 未统计",
         "CountingCallerRunsPolicy + PoolMetricsRegistry"],
        ["详情 title 为空", "doc.title() 偶发为空",
         "title 元素 + <title> 正则兜底"],
        ["详情图片 404", "数据库是 /uploads/news/...，接口却返回 1004 资源不存在",
         "新增 StoragePathResolver：IDE/项目根与 backend 工作目录统一解析到 backend/data；"
         "WebMvcConfig、ImageLocalizer、HtmlSnapshotService 共用"],
        ["定时状态停在 PENDING", "任务成功后 crawl_schedule.last_status 仍是 PENDING",
         "扫描器每轮 refreshLastStatuses()，按 last_task_id 同步任务最终状态"],
        ["禁用策略 next_run_time 不清空", "MyBatis-Plus 默认忽略 null 字段",
         "@TableField(updateStrategy = ALWAYS) 允许写 null"],
        ["分类导航写死", "SiteHeader/Footer 固定 focus/comprehensive/media",
         "新增分类管理 API/页面，导航改为 /api/categories 动态加载"]
    ],
    widths=[3.4, 5.4, 5.4],
    caption="表 8 主要问题与修复"
)
add_body("其中“取消任务”问题最有代表性：第一版把取消时未处理的条目标记为 SKIPPED，"
         "而 SKIPPED 的语义是“增量模式已存在、无需处理”，续爬查询 PENDING/FAILED 时自然查不到，"
         "用户会以为任务无法恢复。修复后取消只把条目回退 PENDING，并显式清空 finished_at 与 duration；"
         "实测取消后 11 条 PENDING，续爬任务处理 11 条成功。")
add_body("“进程强杀恢复”进一步验证了可靠性：任务 #12 运行中直接结束后端进程，数据库中留下 RUNNING、"
         "4 条 FETCHING、18 条 PENDING；重启后 CrawlRecovery 把任务标记 STOPPED，续爬任务 #13 只处理 22 条"
         "未完成条目，全部成功，6 条已成功条目没有重复抓取。这说明 crawl_item 的 URL 级状态设计是有效的。")

add_h2("（三）实验总结与体会")
add_body("这次实验最大的收获不是“把网页抓下来”，而是把抓取做成一个可运行、可解释、可恢复的工程系统。"
         "一开始最容易犯的错误是把抓取写成一个大循环：请求、解析、入库全在一个线程里，速度慢且一处失败全批失败。"
         "改成生产者-消费者流水线后，列表发现、详情抓取、解析入库、图片下载各自独立，"
         "再配合有界队列和 CallerRunsPolicy，系统在压力下会自然降速而不是 OOM。")
add_body("第二点体会是“配置比代码更值得设计”。重庆大学三个栏目的结构相同，但学院站点往往不同；"
         "如果把选择器写死在 Java 里，每加一个源就要改代码、重新打包。把选择器、分页、编码、QPS 放进 news_source，"
         "再提供测试解析，对结构兼容的服务端 HTML 站点，新增源就变成了一个可验收的配置动作。"
         "但这不是“所有站点通用”：JS 动态渲染、JSON API、WAF/412、登录/验证码页面仍需新增连接器。")
add_body("第三点是对“并发安全”的理解。去重不能只靠内存 Set，最终要靠数据库唯一索引；"
         "收藏不能先查再改，要靠 INSERT 的影响行数；任务恢复不能只看任务状态，要靠 crawl_item 的 URL 级状态。"
         "这些设计让系统在重复抓取、取消、进程崩溃等异常场景下仍然保持一致。")
add_body("不足也很明确：只支持服务端渲染页面，搜索仍是 LIKE，图片占磁盘，任务互斥与令牌黑名单是单机实现。"
         "后续可以接入 Playwright 渲染动态站点、Elasticsearch 做全文检索、对象存储保存图片，"
         "并把分布式锁/Redis 用于多实例部署。")
add_body("最后，感谢课程提供的实验环境与真实校园站点。抓取校外公开新闻时必须保持克制："
         "限制 QPS、失败退避、只抓公开页面、尊重版权；技术能力越强，越要注意工程伦理与合规边界。")

# 文档属性
doc.core_properties.title = "基于网络爬虫的新闻网站（NewsHub）实验报告"
doc.core_properties.author = "张豪杰"
doc.core_properties.subject = "Java企业级应用 实验五"
doc.core_properties.comments = "NewsHub：Vue3 + Spring Boot 3 + MySQL"

doc.save(str(OUTPUT))
print("saved", OUTPUT)
print("size", OUTPUT.stat().st_size)
