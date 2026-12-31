"""日志：每行带上时间；连接被对方强行断开时写明对方是谁。"""
import asyncio
import logging

from uvicorn.logging import AccessFormatter, DefaultFormatter

from . import tts
from .tools import java

log = logging.getLogger("uvicorn.error")

FORMATS = {
    "uvicorn": (DefaultFormatter, "%(asctime)s %(levelprefix)s %(message)s"),
    "uvicorn.access": (AccessFormatter, '%(asctime)s %(levelprefix)s %(client_addr)s - "%(request_line)s" %(status_code)s'),
}


def add_timestamps():
    """给 uvicorn 的日志加上时间，方便和 Java 的日志对照。"""
    for name, (formatter, fmt) in FORMATS.items():
        for handler in logging.getLogger(name).handlers:
            handler.setFormatter(formatter(fmt))


def report_reset(loop, context):
    """对方强行断开连接时，asyncio 默认打印一大段看不出对方是谁的堆栈，这里改成一行。其他异常照旧。"""
    transport = getattr(getattr(context.get("handle"), "_callback", None), "__self__", None)
    error = context.get("exception")
    if not isinstance(error, ConnectionResetError) or not isinstance(transport, asyncio.BaseTransport):
        loop.default_exception_handler(context)
        return
    host, port = (transport.get_extra_info("peername") or ("未知", 0))[:2]
    if getattr(transport, "_server", None):  # 别人连进来的连接
        kind = "调用本服务的连接"
    elif port == java.base_url.port:
        kind = "调用后端查询接口的连接"
    elif (transport.get_extra_info("sockname") or ())[:2] in tts.connections:
        kind = "调用云端语音合成的连接"
    else:
        kind = "调用云端 DeepSeek 的连接"
    log.warning("连接被对方强行断开。类型：%s，对方地址 %s:%s。%s", kind, host, port, error)
