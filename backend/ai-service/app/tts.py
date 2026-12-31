"""调用阿里云百炼的语音合成（CosyVoice），把一句讲解词变成 mp3。"""
import os

import httpx

MODEL = os.getenv("TTS_MODEL", "cosyvoice-v3-flash")
BASE_URL = os.getenv("DASHSCOPE_BASE_URL", "https://dashscope.aliyuncs.com")
API_KEY = os.getenv("DASHSCOPE_API_KEY", "")

# 语音合成用过的连接（本机地址和端口），断开日志靠它和 DeepSeek 的连接区分开
connections = set()


async def remember(response):
    connections.add(response.extensions["network_stream"].get_extra_info("client_addr"))


client = httpx.AsyncClient(timeout=30, event_hooks={"response": [remember]})


async def synthesize(text: str, voice: str) -> bytes:
    if not API_KEY:
        raise RuntimeError("没有设置环境变量 DASHSCOPE_API_KEY")
    response = await client.post(
        f"{BASE_URL}/api/v1/services/audio/tts/SpeechSynthesizer",
        headers={"Authorization": f"Bearer {API_KEY}"},
        json={"model": MODEL, "input": {"text": text, "voice": voice, "format": "mp3"}},
    )
    if response.status_code != 200:
        raise RuntimeError(f"语音合成返回 {response.status_code}：{response.text}")
    url = response.json()["output"]["audio"]["url"]
    # 返回的下载链接是 http 的，阿里云的地址改用 https
    if ".aliyuncs.com/" in url:
        url = url.replace("http://", "https://", 1)
    audio = await client.get(url)
    audio.raise_for_status()
    return audio.content
