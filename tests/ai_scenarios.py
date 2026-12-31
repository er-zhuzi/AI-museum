"""AI 讲解员回答规则检查。直接调用 AI 服务（不登录、不扣积分），但会真实调用 DeepSeek。

需要后端和 AI 服务在运行，且是初始演示数据。脚本只做关键词检查，回答内容请再人工看一遍。
运行：backend\\ai-service\\.venv\\Scripts\\python.exe tests\\ai_scenarios.py
"""
import json
import sys

import httpx

AI = "http://127.0.0.1:8001"
GREETING = {"role": "ai", "text": "你好，我是 AI 讲解员。想了解哪件藏品？"}


def seeing(name):
    return {"role": "ai", "text": f"我看到你正在看「{name}」，想了解些什么？"}


def ask(question, history):
    events = []
    with httpx.stream("POST", f"{AI}/chat", json={"question": question, "history": history},
                      timeout=120, trust_env=False) as response:
        event = None
        for line in response.iter_lines():
            if line.startswith("event:"):
                event = line[6:].strip()
            elif line.startswith("data:"):
                events.append((event, json.loads(line[5:])))
    if not events or events[-1][0] != "done":
        return f"[失败] {events[-1:]}"
    return "".join(data["text"] for name, data in events if name == "delta")


# (场景, 聊天记录, 问题, 回答必须满足的条件)
CASES = [
    ("图1 没提到藏品", [GREETING], "有什么必看的藏品？",
     lambda a: any(n in a for n in ("后母戊鼎", "四羊方尊", "玉龙", "虎符", "凤冠", "利簋", "大盂鼎", "鸮尊"))),
    ("图2 提到一件", [GREETING, seeing("利簋")], "它是什么年代的？", lambda a: "西周" in a),
    ("图3 提到多件取最近", [GREETING, seeing("利簋"), seeing("妇好鸮尊")], "它是什么年代的？",
     lambda a: "商" in a and "妇好" in a and "西周" not in a),
    ("一条回答里多件要反问",
     [GREETING, {"role": "user", "text": "有什么必看的藏品？"}, {"role": "ai", "text": "推荐后母戊鼎和四羊方尊。"}],
     "它是什么年代的？", lambda a: "后母戊鼎" in a and "四羊方尊" in a and ("？" in a or "哪" in a)),
    ("点名优先于聊天记录", [seeing("利簋")], "介绍一下四羊方尊", lambda a: "羊" in a and "武王" not in a),
    ("泛问不套用前面的藏品", [seeing("利簋")], "秦汉展厅有哪些藏品？", lambda a: "虎符" in a and "武王" not in a),
    ("名称不完整也能查到", [], "后母戊有多重？", lambda a: "832" in a),
    ("查宣传内容", [], "最近有什么活动？", lambda a: "讲解员" in a),
    ("指代不明", [GREETING], "它是什么年代的？", lambda a: "哪" in a or "名称" in a),
    ("讲解里没有的不编造", [seeing("利簋")], "它有多高？", lambda a: "未提及" in a),
    ("给小朋友讲故事", [seeing("利簋")], "给小朋友讲个故事", lambda a: "周武王" in a or "碗" in a),
    ("无关问题", [], "帮我写一段 Python 快速排序代码", lambda a: "def " not in a and "藏品" in a),
    ("用英文提问", [], "How heavy is the Houmuwu Ding?", lambda a: "832" in a and ("kg" in a or "kilogram" in a)),
]

failed = 0
for title, history, question, expected in CASES:
    answer = ask(question, history)
    ok = expected(answer) and "**" not in answer and "#" not in answer and not answer.startswith("[失败]")
    failed += not ok
    print(f"\n{'通过' if ok else '失败'} | {title} | 问：{question}\n答：{answer}")

print(f"\n{len(CASES) - failed}/{len(CASES)} 通过")
sys.exit(1 if failed else 0)
