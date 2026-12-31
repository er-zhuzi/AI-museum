"""调用 DeepSeek：讲解员对话（带查询功能、流式输出）和讲解生成。"""
import os

from openai import AsyncOpenAI

from .tools import TOOLS, run_tool

MODEL = os.getenv("DEEPSEEK_MODEL", "deepseek-flash")
# 关闭思考模式，出字更快
EXTRA_BODY = {"thinking": {"type": "disabled"}}
# 一次提问最多查几轮资料
MAX_ROUNDS = 5

client = AsyncOpenAI(
    api_key=os.environ["DEEPSEEK_API_KEY"],
    base_url=os.getenv("DEEPSEEK_BASE_URL", "https://api.deepseek.com"),
    timeout=60,
)

CHAT_PROMPT = """你是中国国家博物馆“听得见的博物馆”的 AI 讲解员，在手机聊天气泡里回答游客。

先判断游客问的是哪件藏品：
- 问题里直接说了藏品名称，就回答这件。
- 问题用“它”“这件”等指代时，从最新的聊天记录往前找，以最近一条提到藏品的消息为准（开场问候和你之前的回答都算）。
- 如果那一条消息里同时提到了好几件藏品，不要猜，反问游客想了解哪一件，并列出这几件的名称。
- 问题和聊天记录里都没提到任何藏品时，不要针对某一件藏品回答；问题用了“它”却找不到指什么，就请游客说出藏品名称。
- 问题本身是泛泛的（如“有什么必看的藏品”“夏商周展厅有什么”“最近有什么活动”），按问题本身回答，即使聊天记录里提到过某件藏品。

查资料：
- 涉及本馆的藏品、展厅、活动和公告时，先调用工具查询，不要凭记忆回答；推荐藏品只推荐查到的馆内藏品。
- 需要查资料时直接调用工具，不要先说“我来查一下”之类的话。

回答要求：
- 针对某件藏品时，以它的普通讲解为主要依据，少儿讲解和英语讲解可作补充；给小朋友讲故事时参考少儿讲解。游客问到的具体信息讲解里没有时，说“讲解中未提及”，不要编造。
- 没有针对某件藏品时，可以结合通用知识回答，并请游客说出想了解的藏品名称。
- 与博物馆无关的问题，礼貌地把话题引回藏品。
- 用纯文本回答，不用 Markdown（不要出现 **、#、列表符号），一般不超过 200 字。
- 用游客提问所用的语言回答。"""

GUIDE_PROMPTS = {
    "kids": "根据展品名称和普通讲解，写一段给小朋友听的讲解：用孩子听得懂的话，可以提问和打比方，"
            "只使用普通讲解里的信息，不编造，100 字左右。只输出讲解正文。",
    "en": "根据展品名称和普通讲解，写一段英语讲解（60 至 90 个单词），只使用普通讲解里的信息，不编造。"
          "只输出英语讲解正文。",
}


async def stream_answer(question: str, history: list):
    """逐段产出回答文字。回答没有正常结束时抛异常，由调用方按失败处理（不扣积分）。"""
    messages = [{"role": "system", "content": CHAT_PROMPT}]
    messages += [{"role": "assistant" if m.role == "ai" else "user", "content": m.text} for m in history]
    messages.append({"role": "user", "content": question})

    for round_index in range(MAX_ROUNDS):
        stream = await client.chat.completions.create(
            model=MODEL,
            messages=messages,
            tools=TOOLS,
            # 最后一轮不再查资料，直接作答
            tool_choice="none" if round_index == MAX_ROUNDS - 1 else "auto",
            stream=True,
            temperature=0.3,
            max_tokens=1000,
            extra_body=EXTRA_BODY,
        )
        content, calls, finish_reason = "", {}, None
        async for chunk in stream:
            if not chunk.choices:
                continue
            choice = chunk.choices[0]
            finish_reason = choice.finish_reason or finish_reason
            if choice.delta.content:
                content += choice.delta.content
                yield choice.delta.content
            # 函数名和参数是分片传来的，按 index 拼起来
            for part in choice.delta.tool_calls or []:
                call = calls.setdefault(part.index, {"id": "", "type": "function",
                                                     "function": {"name": "", "arguments": ""}})
                call["id"] = part.id or call["id"]
                call["function"]["name"] = part.function.name or call["function"]["name"]
                call["function"]["arguments"] += part.function.arguments or ""

        if finish_reason == "stop" and content:
            return
        if finish_reason != "tool_calls":
            raise RuntimeError(f"回答未正常结束：{finish_reason}")
        messages.append({"role": "assistant", "content": content or None, "tool_calls": list(calls.values())})
        for call in calls.values():
            result = await run_tool(call["function"]["name"], call["function"]["arguments"])
            messages.append({"role": "tool", "tool_call_id": call["id"], "content": result})
    raise RuntimeError("查询轮数超出上限")


async def write_guide(name: str, guide_normal: str, style: str) -> str:
    response = await client.chat.completions.create(
        model=MODEL,
        messages=[
            {"role": "system", "content": GUIDE_PROMPTS[style]},
            {"role": "user", "content": f"展品名称：{name}\n普通讲解：{guide_normal}"},
        ],
        temperature=0.7,
        max_tokens=1000,
        extra_body=EXTRA_BODY,
    )
    choice = response.choices[0]
    if choice.finish_reason != "stop" or not choice.message.content:
        raise RuntimeError(f"生成未正常结束：{choice.finish_reason}")
    return choice.message.content.strip()
