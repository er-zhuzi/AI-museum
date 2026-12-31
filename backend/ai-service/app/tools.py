"""模型可调用的只读查询功能，只开放展厅、藏品和宣传内容，数据来自 Java 的公开接口。"""
import json
import os

import httpx

# trust_env=False：调用本机的 Java 服务时不走系统代理
java = httpx.AsyncClient(base_url=os.getenv("JAVA_BASE_URL", "http://127.0.0.1:8080"), timeout=10, trust_env=False)


async def _get(path: str, **params):
    response = await java.get(path, params=params)
    response.raise_for_status()
    return response.json()


async def list_halls():
    return [hall["name"] for hall in (await _get("/api/halls"))["items"]]


async def search_exhibits(keyword: str = ""):
    items = (await _get("/api/exhibits", keyword=keyword))["items"]
    return [{"name": item["name"], "hall": item["hallName"]} for item in items]


async def get_exhibit(name: str):
    items = (await _get("/api/exhibits", keyword=name))["items"]
    matches = [i for i in items if i["name"] == name] or [i for i in items if name in i["name"]]
    if len(matches) != 1:
        return {"found": False, "candidates": [i["name"] for i in matches]}
    # 不带 visit=1，AI 查询不计点击量
    detail = await _get(f"/api/exhibits/{matches[0]['id']}")
    return {
        "name": detail["name"],
        "hall": detail["hallName"],
        "普通讲解": detail["guideNormal"],
        "少儿讲解": detail["guideKids"],
        "英语讲解": detail["guideEn"],
    }


async def list_news():
    items = (await _get("/api/news"))["items"]
    return [{"id": n["id"], "title": n["title"], "summary": n["summary"], "date": n["publishedDate"]} for n in items]


async def get_news(id: int):
    news = await _get(f"/api/news/{int(id)}")
    return {"title": news["title"], "date": news["publishedDate"], "content": "\n".join(news["content"])}


def _function(function, description: str, properties: dict | None = None):
    properties = properties or {}
    return {
        "type": "function",
        "function": {
            "name": function.__name__,
            "description": description,
            "parameters": {"type": "object", "properties": properties, "required": list(properties)},
        },
    }


TOOLS = [
    _function(list_halls, "列出博物馆的全部展厅"),
    _function(search_exhibits, "按藏品名称或展厅名称查藏品列表，keyword 传空字符串返回全部藏品",
              {"keyword": {"type": "string", "description": "藏品名称的一部分，或展厅名称"}}),
    _function(get_exhibit, "查一件藏品的讲解（普通、少儿、英语）和所在展厅",
              {"name": {"type": "string", "description": "藏品名称"}}),
    _function(list_news, "查博物馆发布的宣传内容（活动、公告），返回标题、摘要和日期"),
    _function(get_news, "查一条宣传内容的正文", {"id": {"type": "integer", "description": "宣传内容编号"}}),
]

_HANDLERS = {f.__name__: f for f in (list_halls, search_exhibits, get_exhibit, list_news, get_news)}


async def run_tool(name: str, arguments: str) -> str:
    try:
        result = await _HANDLERS[name](**json.loads(arguments or "{}"))
    except (KeyError, TypeError, ValueError) as error:  # 模型给出了不存在的功能或错误的参数
        result = {"error": str(error)}
    except httpx.HTTPStatusError as error:
        if error.response.status_code != 404:
            raise
        result = {"error": "没有找到"}
    return json.dumps(result, ensure_ascii=False)
