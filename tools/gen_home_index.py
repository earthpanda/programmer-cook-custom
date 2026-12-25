#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
vc30：生成首页快速索引 `app/src/main/assets/data/home-index.json`。

冷启动首页只需要菜谱的少量字段（菜名 / 分类 / 简介 / 时长 / 难度 / 热量 / 封面路径 / 标签 / 工具 /
「空气炸锅」命中），完整 3MB recipes.json 的 steps / ingredients / calculation 等 60%+ 体积首页都不用。
本脚本从 recipes.json 抽取首页字段生成 ~130KB 的 home-index.json，让首屏解析从 ~1.5s 降到 ~50ms；
全量数据仍由后台 preload() 解析供详情 / 搜索等页面使用。

用法（仓库根目录）：
    python tools/gen_home_index.py

修改 assets/data/recipes.json 后必须重新运行本脚本；
单元测试 `HomeIndexTest` 会逐条校验 home-index.json 与 recipes.json 一致（不一致会失败）。
"""
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app", "src", "main", "assets", "data", "recipes.json")
DST = os.path.join(ROOT, "app", "src", "main", "assets", "data", "home-index.json")

AIR_FRYER_KEYWORD = "空气炸锅"


def mentions_air_fryer(r):
    """与 RecipeFilters.mentionsAirFryer 完全同口径（tools / ingredientsRaw / ingredientsNormalized /
    ingredients[].items / steps.flat[].text / steps.sections[].steps[].text / searchText 任一含关键字）。"""
    kw = AIR_FRYER_KEYWORD
    if any(kw in t for t in r.get("tools", [])):
        return True
    if any(kw in t for t in r.get("ingredientsRaw", [])):
        return True
    if any(kw in t for t in r.get("ingredientsNormalized", [])):
        return True
    if any(kw in it for g in r.get("ingredients", []) for it in g.get("items", [])):
        return True
    steps = r.get("steps", {}) or {}
    if any(kw in (s.get("text") or "") for s in steps.get("flat", [])):
        return True
    if any(kw in (s.get("text") or "") for sec in steps.get("sections", []) for s in sec.get("steps", [])):
        return True
    return kw in (r.get("searchText") or "")


def main():
    with open(SRC, encoding="utf-8") as f:
        data = json.load(f)
    recipes = data.get("recipes", [])
    out = []
    for r in recipes:
        cover = r.get("cover") or {}
        out.append({
            "i": r.get("id", ""),
            "n": r.get("name", ""),
            "c": r.get("category", ""),
            "cn": r.get("categoryName", ""),
            "s": r.get("summary", ""),
            "d": r.get("difficulty", 0),
            "k": r.get("calories", 0),
            "m": r.get("estimatedMinutes"),
            "cs": r.get("coverStatus", ""),
            "cf": cover.get("file"),
            "ff": cover.get("fullFile"),
            "t": r.get("tags", []),
            "tl": r.get("tools", []),
            "af": mentions_air_fryer(r),
        })
    index = {
        "schemaVersion": 1,
        "sourceId": data.get("sourceId", "howtocook"),
        "recipeCount": len(out),
        "recipes": out,
    }
    text = json.dumps(index, ensure_ascii=False, separators=(",", ":"))
    with open(DST, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    print("wrote %s (%d recipes, %d bytes)" % (DST, len(out), len(text.encode("utf-8"))))


if __name__ == "__main__":
    sys.exit(main())
