package com.museum.common;

import java.util.List;

/** 列表接口的返回结构 */
public record Items<T>(List<T> items) {
}
