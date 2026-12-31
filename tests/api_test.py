"""接口测试：覆盖接口文档的 47 个接口和主要业务规则。

需要先启动 Redis、AI 服务和后端（后端用短信演示模式，见 backend/后端说明.md）。
注意：会重置演示数据（开头和结尾各一次），并真实调用几次 DeepSeek 和阿里云语音合成（缓存过的语音不再合成）。
运行：backend\\ai-service\\.venv\\Scripts\\python.exe tests\\api_test.py
"""
import base64
import json
import random
import re
import sys
import threading

import httpx

BASE = "http://127.0.0.1:8080"
PNG = base64.b64decode(
    "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==")

http = httpx.Client(base_url=BASE, timeout=120, trust_env=False)
failures = []
passed = 0


def check(name, condition, info=""):
    global passed
    if condition:
        passed += 1
    else:
        failures.append(f"{name}  {info}")
        print("失败:", name, info)


def call(method, path, token=None, status=200, name=None, **kwargs):
    headers = {"Authorization": f"Bearer {token}"} if token else {}
    response = http.request(method, path, headers=headers, **kwargs)
    check(name or f"{method} {path}", response.status_code == status,
          f"状态 {response.status_code}（应为 {status}） {response.text[:200]}")
    if response.headers.get("content-type", "").startswith("application/json"):
        return response.json()
    return response


def code_of(body):
    return body.get("code") if isinstance(body, dict) else None


def admin_login(password="123456"):
    return call("POST", "/api/admin/login", json={"username": "admin", "password": password})["token"]


def visitor_login(phone):
    call("POST", "/api/auth/send-code", json={"phone": phone})
    return call("POST", "/api/auth/login", json={"phone": phone, "code": "123456"})


def random_phone():
    return "136" + "".join(random.choices("0123456789", k=8))


def balance(admin):
    return call("GET", "/api/admin/wallet", admin)["balance"]


def today_visits(admin):
    return call("GET", "/api/admin/dashboard/summary", admin)["todayVisits"]


def upload_image(admin):
    return call("POST", "/api/admin/uploads", admin, files={"file": ("a.png", PNG, "image/png")}, name="31 上传图片")["url"]


def status(url):
    """图片地址现在返回的状态码，已删除的是 404"""
    return http.get(url).status_code


def chat(token, question, history=None):
    """返回 (事件列表, 回答文字)"""
    events = []
    with http.stream("POST", "/api/ai/chat", headers={"Authorization": f"Bearer {token}"},
                     json={"question": question, "history": history or []}) as response:
        check("12 对话返回事件流", response.headers.get("content-type", "").startswith("text/event-stream"),
              f"{response.status_code} {response.headers.get('content-type')}")
        event = None
        for line in response.iter_lines():
            if line.startswith("event:"):
                event = line[6:].strip()
            elif line.startswith("data:"):
                events.append((event, json.loads(line[5:])))
    return events, "".join(data["text"] for event, data in events if event == "delta")


# 后端开着真短信时不能测试，否则会给随机手机号发短信。10 开头的号码不存在，用它探测不会打扰任何人
probe = http.post("/api/auth/send-code", json={"phone": "10" + "".join(random.choices("0123456789", k=9))})
if "123456" not in probe.text:
    sys.exit(f"后端不是短信演示模式，已停止测试（见 backend/后端说明.md 的“短信验证码”）。返回：{probe.text[:200]}")

# 45 重置演示数据（先登录管理员）
call("POST", "/api/admin/demo/reset", admin_login())
admin = admin_login()

# 1 发送验证码
phone = random_phone()
body = call("POST", "/api/auth/send-code", json={"phone": phone}, name="1 发送验证码")
check("1 演示模式返回验证码", body == {"demoCode": "123456"}, body)
check("1 60 秒内不能重发", code_of(call("POST", "/api/auth/send-code", status=400, json={"phone": phone})) == "TOO_FREQUENT")
call("POST", "/api/auth/send-code", status=400, json={"phone": "12345"}, name="1 手机号格式")

# 2 游客登录（自动注册）
before = balance(admin)
call("POST", "/api/auth/login", status=400, json={"phone": phone, "code": "000000"}, name="2 验证码错误")
me = call("POST", "/api/auth/login", json={"phone": phone, "code": "123456"}, name="2 注册登录")
token = me["token"]
check("2 返回字段", me["name"] == "游客 " + phone[-4:] and me["points"] == 10 and me["isManager"] is False
      and me["registered"] is True, me)
# 60 秒内重复运行本脚本时，这个手机号还不能重发验证码，跳过
if http.post("/api/auth/send-code", json={"phone": "13800003721"}).status_code == 200:
    old = call("POST", "/api/auth/login", json={"phone": "13800003721", "code": "123456"}, name="2 老账号登录")
    check("2 老账号不算注册", old["registered"] is False, old)
check("2 注册扣钱包 0.02", round(before - balance(admin), 2) == 0.02)
call("POST", "/api/auth/login", status=400, json={"phone": phone, "code": "123456"}, name="2 验证码只能用一次")
locked = random_phone()
call("POST", "/api/auth/send-code", json={"phone": locked})
for _ in range(5):
    call("POST", "/api/auth/login", status=400, json={"phone": locked, "code": "000000"}, name="2 验证码错误")
body = call("POST", "/api/auth/login", status=400, json={"phone": locked, "code": "123456"}, name="2 输错 5 次作废")
check("2 输错次数提示", code_of(body) == "BAD_CODE" and "次数太多" in body["message"], body)

# 3、4 管理员登录与改密码
call("POST", "/api/admin/login", status=400, json={"username": "admin", "password": "bad"}, name="3 密码错误")
call("PUT", "/api/admin/password", admin, status=400, json={"oldPassword": "x", "newPassword": "abcdef"}, name="4 原密码错误")
call("PUT", "/api/admin/password", admin, status=400, json={"oldPassword": "123456", "newPassword": "1"}, name="4 新密码太短")
call("PUT", "/api/admin/password", admin, json={"oldPassword": "123456", "newPassword": "abcdef"}, name="4 改密码")
admin_login("abcdef")
call("PUT", "/api/admin/password", admin, json={"oldPassword": "abcdef", "newPassword": "123456"}, name="4 改回")
call("GET", "/api/admin/wallet", status=401, name="未登录访问管理接口")
call("GET", "/api/admin/wallet", token, status=403, name="游客访问管理接口")
call("GET", "/api/me", admin, status=403, name="管理员访问游客接口")
call("GET", "/api/me", "bad-token", status=401, name="无效令牌")

# 5、6、7 展厅与搜索
halls = call("GET", "/api/halls", name="5 展厅列表")["items"]
check("5 四个展厅带封面", len(halls) == 4 and all(h["coverUrl"] for h in halls), halls)
check("5 图片可访问", http.get(halls[0]["coverUrl"]).status_code == 200)
h2 = call("GET", "/api/halls/h2/exhibits", name="6 展厅藏品")
check("6 数量", h2["hall"]["name"] == "夏商周" and h2["hall"]["count"] == len(h2["items"]) > 0, h2["hall"])
filtered = call("GET", "/api/halls/h2/exhibits", params={"keyword": "鼎"})
check("6 关键词过滤", filtered["items"] and all("鼎" in i["name"] for i in filtered["items"])
      and filtered["hall"]["count"] == h2["hall"]["count"], filtered)
call("GET", "/api/halls/h9/exhibits", status=404, name="6 展厅不存在")
by_hall = call("GET", "/api/exhibits", params={"keyword": "夏商周"}, name="7 按展厅名搜索")["items"]
check("7 返回整个展厅", len(by_hall) == h2["hall"]["count"] and by_hall[0]["hallName"] == "夏商周", len(by_hall))
check("7 % 按普通字符处理", call("GET", "/api/exhibits", params={"keyword": "%"})["items"] == [])

# 8 藏品详情与点击量
count = today_visits(admin)
detail = call("GET", "/api/exhibits/houmuwu", name="8 藏品详情")
check("8 字段", detail["name"] == "后母戊鼎" and detail["hallId"] == "h2" and detail["guideEn"], detail.keys())
check("8 不带 visit 不计数", today_visits(admin) == count)
call("GET", "/api/exhibits/houmuwu", admin, params={"visit": 1})
check("8 管理员不计数", today_visits(admin) == count)
call("GET", "/api/exhibits/houmuwu", params={"visit": 1})
call("GET", "/api/exhibits/houmuwu", token, params={"visit": 1})
check("8 游客点击计数", today_visits(admin) == count + 2, f"{count} -> {today_visits(admin)}")
call("GET", "/api/exhibits/nothing", status=404, name="8 藏品不存在")

# 47 讲解词语音（AI 服务要配置了 DASHSCOPE_API_KEY，首次运行会真实合成）
speech = "/api/exhibits/houmuwu/speech/kids/0"
audio = call("GET", speech, name="47 讲解语音")
check("47 返回 mp3", audio.headers["content-type"] == "audio/mpeg" and len(audio.content) > 1000, audio.headers)
part = http.get(speech, headers={"Range": "bytes=0-1"})
check("47 分段请求", part.status_code == 206 and part.content == audio.content[:2], part.headers)
call("GET", "/api/exhibits/houmuwu/speech/fast/0", status=400, name="47 风格错误")
call("GET", "/api/exhibits/houmuwu/speech/kids/99", status=404, name="47 没有这一句")
call("GET", "/api/exhibits/nothing/speech/kids/0", status=404, name="47 藏品不存在")

# 9、10 评论
listed = call("GET", "/api/exhibits/houmuwu/comments", name="9 评论列表")
check("9 内容", listed["total"] == 1 and listed["items"][0]["userName"] == "游客 3721"
      and listed["items"][0]["createdAt"] == "2026-12-26 10:12" and listed["items"][0]["mine"] is False, listed)
call("POST", "/api/exhibits/houmuwu/comments", status=401, json={"content": "好"}, name="10 未登录")
call("POST", "/api/exhibits/houmuwu/comments", token, status=400, json={"content": "  "}, name="10 空内容")
call("POST", "/api/exhibits/houmuwu/comments", token, status=400, json={"content": "字" * 201}, name="10 超过 200 字")
mine = call("POST", "/api/exhibits/houmuwu/comments", token, json={"content": "很震撼"}, name="10 发表评论")
check("10 返回", mine["content"] == "很震撼" and mine["mine"] is True, mine)
listed = call("GET", "/api/exhibits/houmuwu/comments", token)
check("9 新评论在前且标记 mine", listed["items"][0]["id"] == mine["id"] and listed["items"][0]["mine"] is True, listed)

# 15、16 个人信息
profile = call("GET", "/api/me", token, name="15 当前游客")
check("15 字段", profile["maskedPhone"] == phone[:3] + "****" + phone[7:]
      and profile["signedToday"] is False and profile["inviteUsed"] is False and profile["points"] == 10, profile)
check("15 邀请码是随机的", re.fullmatch(r"MU\d{6}", profile["inviteCode"]) and profile["inviteCode"] != "MU" + phone[5:], profile)
call("PUT", "/api/me/name", token, status=400, json={"name": "一二三四五六七八九十一二三"}, name="16 超长")
call("PUT", "/api/me/name", token, status=400, json={"name": " "}, name="16 空")
call("PUT", "/api/me/name", token, json={"name": " 测试员 "}, name="16 改名")
check("16 评论里的名字同步", call("GET", "/api/exhibits/houmuwu/comments")["items"][0]["userName"] == "测试员")

# 17 头像
avatar = call("POST", "/api/me/avatar", token, files={"file": ("a.png", PNG, "image/png")}, name="17 上传头像")
check("17 头像可访问", http.get(avatar["avatarUrl"]).content == PNG, avatar)
replaced = call("POST", "/api/me/avatar", token, files={"file": ("a.png", PNG, "image/png")}, name="17 换头像")
check("17 换头像后旧图删除", status(avatar["avatarUrl"]) == 404 and status(replaced["avatarUrl"]) == 200)
call("POST", "/api/me/avatar", token, status=400, files={"file": ("a.png", b"not image", "image/png")}, name="17 非图片")
call("POST", "/api/me/avatar", token, status=400, files={"file": ("a.png", PNG + bytes(6 * 1024 * 1024), "image/png")},
     name="17 超过 5MB")

# 18 签到
before = balance(admin)
check("18 签到 +5", call("POST", "/api/me/sign-in", token, name="18 签到")["points"] == 15)
check("18 扣钱包 0.01", round(before - balance(admin), 2) == 0.01)
check("18 重复签到", code_of(call("POST", "/api/me/sign-in", token, status=400)) == "ALREADY_SIGNED")

# 19 邀请码
def redeem(code, status=200):
    return call("POST", "/api/me/invite/redeem", token, status=status, json={"code": code}, name=f"19 兑换 {code}")


check("19 自己的码", code_of(redeem(profile["inviteCode"], 400)) == "OWN_CODE")
check("19 无效码", code_of(redeem("MU999999", 400)) == "INVALID_CODE")
check("19 已被使用", code_of(redeem("MU001024", 400)) == "CODE_USED")
before = balance(admin)
check("19 自己 +5", redeem("mu003721")["points"] == 20)
check("19 扣钱包 0.02", round(before - balance(admin), 2) == 0.02)
check("19 只能用一次", code_of(redeem("MU003721", 400)) == "CODE_USED")

# 20 积分充值
before = balance(admin)
recharge = {"amount": 0.1, "channel": "微信支付"}
check("20 到账 50", call("POST", "/api/me/points/recharge", token, json=recharge, name="20 积分充值")["points"] == 70)
check("20 不动钱包", balance(admin) == before)
call("POST", "/api/me/points/recharge", token, status=400, json={"amount": 0.3, "channel": "微信支付"}, name="20 金额档位")
call("POST", "/api/me/points/recharge", token, status=400, json={"amount": 1, "channel": "支付宝"}, name="20 只支持微信支付")

# 21 我的评论
comments = call("GET", "/api/me/comments", token, name="21 我的评论")["items"]
check("21 内容", len(comments) == 1 and comments[0]["exhibitName"] == "后母戊鼎" and comments[0]["exhibitId"] == "houmuwu", comments)

# 11 删除评论
other = call("GET", "/api/exhibits/siyang/comments")["items"][0]["id"]
call("DELETE", f"/api/comments/{other}", token, status=403, name="11 不能删别人的")
call("DELETE", f"/api/comments/{mine['id']}", token, name="11 删自己的")
call("DELETE", f"/api/comments/{mine['id']}", token, status=404, name="11 已删除")

# 22、36 反馈
call("POST", "/api/feedback", json={"type": "建议", "content": "测试反馈", "contact": ""}, name="22 提交反馈")
call("POST", "/api/feedback", status=400, json={"type": "其它", "content": "x"}, name="22 类型错误")
call("POST", "/api/feedback", status=400, json={"type": "其他", "content": "字" * 301}, name="22 超长")
feedback = call("GET", "/api/admin/feedback", admin, name="36 反馈列表")["items"]
check("36 倒序", len(feedback) == 3 and feedback[0]["content"] == "测试反馈" and feedback[0]["contact"] is None, feedback[:1])

# 13、14、32–34 宣传内容
news = call("GET", "/api/news", name="13 宣传列表")["items"]
check("13 按日期倒序", [n["publishedDate"] for n in news] == ["2026-12-28", "2026-12-24", "2026-12-20"], news)
check("13 搜索摘要", len(call("GET", "/api/news", params={"keyword": "二维码"})["items"]) == 1)
article = call("GET", f"/api/news/{news[0]['id']}", name="14 详情")
check("14 段落数组", len(article["content"]) == 2 and article["title"].startswith("寒假"), article)
call("GET", "/api/news/999", status=404, name="14 不存在")
form = {"title": "测试标题", "summary": "测试摘要", "content": "第一段\n\n  第二段  ", "coverImageUrl": "/images/exhibits/hufu.jpg"}
call("POST", "/api/admin/news", admin, status=400, json={**form, "coverImageUrl": ""}, name="32 缺封面")
call("POST", "/api/admin/news", admin, status=400, json={**form, "title": "字" * 41}, name="32 标题超长")
created = call("POST", "/api/admin/news", admin, json=form, name="32 发布")["id"]
check("32 正文分段", call("GET", f"/api/news/{created}")["content"] == ["第一段", "第二段"])
published = call("GET", f"/api/news/{news[2]['id']}")["publishedDate"]
call("PUT", f"/api/admin/news/{news[2]['id']}", admin, json=form, name="33 编辑")
edited = call("GET", f"/api/news/{news[2]['id']}")
check("33 日期不变", edited["publishedDate"] == published and edited["title"] == "测试标题", edited)
old_cover, new_cover = upload_image(admin), upload_image(admin)
call("PUT", f"/api/admin/news/{created}", admin, json={**form, "coverImageUrl": old_cover}, name="33 换封面")
call("PUT", f"/api/admin/news/{created}", admin, json={**form, "coverImageUrl": new_cover}, name="33 再换封面")
check("33 换封面后旧图删除", status(old_cover) == 404 and status(new_cover) == 200)
call("DELETE", f"/api/admin/news/{created}", admin, name="34 删除")
check("34 删除后封面删除", status(new_cover) == 404)
call("DELETE", f"/api/admin/news/{created}", admin, status=404, name="34 重复删除")

# 23–25 数据板
summary = call("GET", "/api/admin/dashboard/summary", admin, name="23 统计卡片")
check("23 数值", 0 < summary["todayVisits"] <= summary["monthVisits"] <= summary["yearVisits"]
      and summary["visitorCount"] == 4, summary)
for range_ in ("day", "month", "year"):
    share = call("GET", "/api/admin/dashboard/hall-share", admin, params={"range": range_}, name=f"24 占比 {range_}")["items"]
    check(f"24 {range_} 合计 100%", len(share) == 4 and abs(sum(s["percent"] for s in share) - 100) < 0.5, share)
call("GET", "/api/admin/dashboard/hall-share", admin, status=400, params={"range": "week"}, name="24 参数错误")
day = call("GET", "/api/admin/dashboard/trend", admin, name="25 趋势按日")["items"]
month = call("GET", "/api/admin/dashboard/trend", admin, params={"granularity": "month"}, name="25 趋势按月")["items"]
year = call("GET", "/api/admin/dashboard/trend", admin, params={"granularity": "year"}, name="25 趋势按年")["items"]
check("25 条数", len(day) == 30 and len(month) == 12 and len(year) >= 5, (len(day), len(month), len(year)))
check("25 与卡片一致", day[-1]["count"] == summary["todayVisits"] and month[-1]["count"] == summary["monthVisits"]
      and year[-1]["count"] == summary["yearVisits"], (day[-1], month[-1], year[-1]))

# 26–28、31 展品管理
page = call("GET", "/api/admin/exhibits", admin, name="26 展品列表")
check("26 分页", page["total"] == 24 and len(page["items"]) == 12 and page["items"][0]["id"] == "renmian", page["total"])
check("26 第二页", len(call("GET", "/api/admin/exhibits", admin, params={"page": 2})["items"]) == 12)
filtered = call("GET", "/api/admin/exhibits", admin, params={"hallId": "h2", "keyword": "鼎"})
check("26 筛选", filtered["total"] == 2, filtered)
upload = call("POST", "/api/admin/uploads", admin, files={"file": ("a.png", PNG, "image/png")}, name="31 上传图片")
check("31 图片可访问", http.get(upload["url"]).status_code == 200, upload)
call("POST", "/api/admin/uploads", admin, status=400, files={"file": ("a.txt", b"hello", "text/plain")}, name="31 非图片")
exhibit = {"name": "测试藏品", "hallId": "h3", "guideNormal": "普通", "guideKids": "少儿", "guideEn": "english",
           "imageUrl": upload["url"]}
call("POST", "/api/admin/exhibits", admin, status=400, json={**exhibit, "guideEn": ""}, name="27 缺字段")
call("POST", "/api/admin/exhibits", admin, status=400, json={**exhibit, "hallId": "h9"}, name="27 展厅不存在")
new_id = call("POST", "/api/admin/exhibits", admin, json=exhibit, name="27 添加展品")["id"]
check("27 游客端可见", call("GET", "/api/exhibits", params={"keyword": "测试藏品"})["items"][0]["id"] == new_id)
call("PUT", f"/api/admin/exhibits/{new_id}", admin, json={"name": "改名藏品"}, name="28 修改展品")
changed = call("GET", f"/api/exhibits/{new_id}")
check("28 只改提交的字段", changed["name"] == "改名藏品" and changed["guideKids"] == "少儿" and changed["imageUrl"] == upload["url"], changed)
call("PUT", f"/api/admin/exhibits/{new_id}", admin, status=400, json={"imageUrl": ""}, name="28 图片不能置空")
call("PUT", "/api/admin/exhibits/nothing", admin, status=404, json={"name": "a"}, name="28 不存在")
twin = call("POST", "/api/admin/exhibits", admin, json={**exhibit, "name": "同图藏品"}, name="27 添加同图藏品")["id"]
second_image = upload_image(admin)
call("PUT", f"/api/admin/exhibits/{new_id}", admin, json={"imageUrl": second_image}, name="28 换图片")
check("28 别的藏品在用的图不删", status(upload["url"]) == 200)
call("DELETE", f"/api/admin/exhibits/{twin}", admin, name="29 删除同图藏品")
check("29 没有藏品用了才删图", status(upload["url"]) == 404 and status(second_image) == 200)

# 29 删除展品
call("POST", f"/api/exhibits/{new_id}/comments", token, json={"content": "待级联删除"})
call("DELETE", f"/api/admin/exhibits/{new_id}", admin, name="29 删除展品")
check("29 删除展品后图片删除", status(second_image) == 404)
check("29 评论级联删除", all(c["content"] != "待级联删除" for c in call("GET", "/api/me/comments", token)["items"]))
call("DELETE", "/api/admin/exhibits/yulong", admin, name="29 删除封面藏品")
check("29 展厅封面置空", call("GET", "/api/halls")["items"][0]["coverUrl"] is None)

# 35 管理端评论
rows = call("GET", "/api/admin/comments", admin, name="35 评论列表")["items"]
check("35 字段", len(rows) == 3 and rows[0]["exhibitName"] and rows[0]["exhibitImageUrl"], rows[:1])
check("35 按用户名搜", len(call("GET", "/api/admin/comments", admin, params={"keyword": "小满"})["items"]) == 1)
check("35 按展品名搜", len(call("GET", "/api/admin/comments", admin, params={"keyword": "后母戊"})["items"]) == 1)
call("DELETE", f"/api/comments/{rows[0]['id']}", admin, name="11 管理员删除")

# 42–44 管理者
call("POST", "/api/admin/managers", admin, status=400, json={"phone": "19999999999"}, name="43 未注册")
call("POST", "/api/admin/managers", admin, json={"phone": phone}, name="43 设为管理者")
call("POST", "/api/admin/managers", admin, status=400, json={"phone": phone}, name="43 已是管理者")
managers = call("GET", "/api/admin/managers", admin, name="42 管理者列表")["items"]
check("42 内容", len(managers) == 1 and managers[0]["maskedPhone"].endswith(phone[-4:]), managers)
remaining = call("GET", "/api/admin/comments", admin)["items"][0]["id"]
call("DELETE", f"/api/comments/{remaining}", token, name="11 游客管理者删别人的")
call("DELETE", f"/api/admin/managers/{managers[0]['visitorId']}", admin, name="44 取消管理者")
check("44 已取消", call("GET", "/api/me", token)["isManager"] is False)

# 37–40 钱包
wallet = call("GET", "/api/admin/wallet", admin, name="37 钱包概况")
check("37 字段", wallet["allocatablePoints"] == round(wallet["balance"] * 500)
      and wallet["prices"] == {"register": 0.02, "invite": 0.02, "signIn": 0.01, "generate": 0.5}, wallet)
after = call("POST", "/api/admin/wallet/recharge", admin, json={"amount": 100, "channel": "微信支付"}, name="38 账户充值")["balance"]
check("38 余额", round(after - wallet["balance"], 2) == 100)
call("POST", "/api/admin/wallet/recharge", admin, status=400, json={"amount": 0.001, "channel": "微信支付"}, name="38 三位小数")
call("POST", "/api/admin/wallet/recharge", admin, status=400, json={"amount": 100001, "channel": "微信支付"}, name="38 超上限")
call("POST", "/api/admin/wallet/recharge", admin, status=400, json={"amount": 100, "channel": "支付宝"}, name="38 只支持微信支付")
bills = call("GET", "/api/admin/wallet/bills", admin, name="39 消费记录")
check("39 分页倒序", len(bills["items"]) == 10 and bills["total"] > 39 and bills["items"][0]["type"] == "账户充值"
      and bills["items"][0]["detail"] == "微信支付" and bills["items"][0]["balanceAfter"] == after, bills["items"][:1])
export = call("GET", "/api/admin/wallet/bills/export", admin, name="40 导出")
text = export.content.decode("utf-8")
check("40 CSV", export.content.startswith(b"\xef\xbb\xbf") and '"时间","类型","说明","金额（元）","余额（元）"' in text
      and len(text.split("\r\n")) == bills["total"] + 1 and "filename*" in export.headers["content-disposition"], text[:200])

# 41 添加积分
grant = lambda p, points, status=200: call("POST", "/api/admin/points/grant", admin, status=status,
                                           json={"phone": p, "points": points}, name=f"41 添加积分 {points}")
grant(phone, 3, 400)
grant(phone, 7, 400)
grant("19999999999", 100, 400)
points = call("GET", "/api/me", token)["points"]
granted = grant(phone, 100)
check("41 扣款", round(after - granted["balance"], 2) == 0.2)
check("41 返回用户名", granted["name"] == "测试员", granted)
check("41 加积分", call("GET", "/api/me", token)["points"] == points + 100)

# 30 AI 生成讲解（真实调用）
before = balance(admin)
for style in ("kids", "en"):
    body = call("POST", "/api/admin/exhibits/ai-guides", admin, name=f"30 生成 {style}",
                json={"name": "后母戊鼎", "guideNormal": detail["guideNormal"], "style": style})
    check(f"30 {style} 有内容", len(body.get("guide", "")) > 20, body)
    print(f"  生成 {style}: {body.get('guide')}")
check("30 每次扣 0.50", round(before - balance(admin), 2) == 1.0)

# 12 AI 对话（真实调用）
asker = visitor_login(random_phone())["token"]
events, answer = chat(asker, "后母戊鼎有多重？")
print("  回答:", answer)
check("12 回答完整并扣 5 分", events[-1][0] == "done" and events[-1][1]["points"] == 5 and "832" in answer, events[-1:])

results = []
threads = [threading.Thread(target=lambda: results.append(http.post(
    "/api/ai/chat", headers={"Authorization": f"Bearer {asker}"}, json={"question": "利簋是什么？"}).text))
    for _ in range(2)]
for thread in threads:
    thread.start()
for thread in threads:
    thread.join()
check("12 同时只能问一个", sum("QUESTION_IN_PROGRESS" in r for r in results) == 1, [r[:100] for r in results])
check("12 只扣一次", call("GET", "/api/me", asker)["points"] == 0)
body = call("POST", "/api/ai/chat", asker, status=400, json={"question": "再问一个"}, name="12 积分不足")
check("12 积分不足提示", code_of(body) == "POINTS_NOT_ENOUGH" and "每次提问需要 5 积分" in body["message"], body)
call("POST", "/api/ai/chat", token, status=400, json={"question": "字" * 201}, name="12 问题超长")
call("POST", "/api/ai/chat", status=401, json={"question": "你好"}, name="12 未登录")

# 钱包余额不足时的规则
remaining_points = int(balance(admin) * 500) // 5 * 5
grant(phone, remaining_points)
check("钱包清空", balance(admin) < 0.01, balance(admin))
grant(phone, 5, 400)
poor = visitor_login(random_phone())
check("余额不足仍可注册，不送积分", poor["points"] == 0, poor)
check("余额不足签到不发积分", call("POST", "/api/me/sign-in", poor["token"])["points"] == 0)
check("仍记为已签到", call("GET", "/api/me", poor["token"])["signedToday"] is True)
poor_code = call("GET", "/api/me", poor["token"])["inviteCode"]
asker_redeem = call("POST", "/api/me/invite/redeem", asker, status=400, json={"code": poor_code})
check("余额不足不能兑换", code_of(asker_redeem) == "BALANCE_NOT_ENOUGH", asker_redeem)
check("兑换回滚", call("GET", "/api/me", poor["token"])["inviteUsed"] is False
      and call("GET", "/api/me", asker)["points"] == 0)
body = call("POST", "/api/admin/exhibits/ai-guides", admin, status=400,
            json={"name": "后母戊鼎", "guideNormal": "x", "style": "en"}, name="30 余额不足")
check("30 余额不足提示", code_of(body) == "BALANCE_NOT_ENOUGH", body)

# 46 微信扫一扫签名（后端要配置了微信账号，真实调用微信）
body = call("GET", "/api/wechat/signature", params={"url": "http://127.0.0.1:5173/"}, name="46 微信签名")
check("46 返回字段", len(body.get("signature", "")) == 40 and body.get("appId") and body.get("nonceStr")
      and body.get("timestamp"), body)
call("GET", "/api/wechat/signature", status=400, name="46 缺少网址")

# 45 重置
call("POST", "/api/admin/demo/reset", admin, name="45 重置演示数据")
check("45 重置后上传的图片删除", status(replaced["avatarUrl"]) == 404)
call("GET", "/api/me", token, status=401, name="45 重置后新注册账号的令牌失效")
admin = admin_login()
check("45 恢复初始数据", balance(admin) == 196.52 and call("GET", "/api/admin/exhibits", admin)["total"] == 24
      and call("GET", "/api/admin/dashboard/summary", admin)["visitorCount"] == 3)

print(f"\n通过 {passed} 项，失败 {len(failures)} 项")
sys.exit(1 if failures else 0)
