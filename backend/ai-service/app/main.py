"""内部 AI 服务，只供 Java 后端调用，监听 127.0.0.1。登录校验和扣费都在 Java 完成。"""
import asyncio
import json
import logging
from contextlib import asynccontextmanager
from typing import Literal

from fastapi import FastAPI, HTTPException
from fastapi.responses import Response, StreamingResponse
from pydantic import BaseModel

from . import tts
from .llm import stream_answer, write_guide
from .logs import add_timestamps, report_reset


@asynccontextmanager
async def lifespan(app):
    asyncio.get_running_loop().set_exception_handler(report_reset)
    log.info("朗读语音合成：%s", tts.MODEL if tts.API_KEY else "没有设置 DASHSCOPE_API_KEY，游客端朗读不可用")
    yield


add_timestamps()
log = logging.getLogger("uvicorn.error")
app = FastAPI(title="博物馆 AI 服务", lifespan=lifespan)


class Message(BaseModel):
    role: str
    text: str


class ChatRequest(BaseModel):
    question: str
    history: list[Message] = []


class GuideRequest(BaseModel):
    name: str
    guideNormal: str
    style: Literal["kids", "en"]


class SpeechRequest(BaseModel):
    text: str
    voice: str


def sse(event: str, data: dict) -> str:
    return f"event: {event}\ndata: {json.dumps(data, ensure_ascii=False)}\n\n"


@app.post("/chat")
async def chat(request: ChatRequest):
    async def events():
        try:
            async for piece in stream_answer(request.question, request.history):
                yield sse("delta", {"text": piece})
            yield sse("done", {})
        except Exception:
            log.exception("回答失败")
            yield sse("error", {"message": "AI 暂时无法回答，本次不扣积分"})

    return StreamingResponse(events(), media_type="text/event-stream")


@app.post("/guide")
async def guide(request: GuideRequest):
    try:
        return {"guide": await write_guide(request.name, request.guideNormal, request.style)}
    except Exception:
        log.exception("生成讲解失败")
        raise HTTPException(status_code=502, detail="生成失败")


@app.post("/speech")
async def speech(request: SpeechRequest):
    try:
        return Response(await tts.synthesize(request.text, request.voice), media_type="audio/mpeg")
    except Exception:
        log.exception("语音合成失败")
        raise HTTPException(status_code=502, detail="语音合成失败")
