"""Report duplicate structural masks under horizontal isometries and grid replication."""
import argparse
from collections import defaultdict
from functools import reduce
from math import gcd
from pathlib import Path
import json


def mask(layers):
    if not isinstance(layers, list) or not layers:
        raise ValueError("需要非空的切片数组")
    points = set()
    dims = None
    for y, layer in enumerate(layers):
        if not isinstance(layer, list) or not layer or not all(isinstance(row, str) for row in layer):
            raise ValueError("每层需要一组非空行")
        dims = dims or (len(layer), len(layer[0]))
        if len(layer) != dims[0] or not dims[1]:
            raise ValueError("所有层需等高等宽")
        for z, row in enumerate(layer):
            if len(row) != dims[1] or set(row) - {"#", "."}:
                raise ValueError("行宽不一致或出现 . 和 # 之外的字符")
            points.update((x, y, z) for x, char in enumerate(row) if char == "#")
    if not points:
        raise ValueError("切片内没有主体占用")
    axes = list(zip(*points))
    a, b, c = map(min, axes)
    cropped = {(x - a, y - b, z - c) for x, y, z in points}
    return cropped, [max(v)-min(v)+1 for v in axes]


def repetition(points, axis):
    # Common divisor of all occupied run boundaries gives exact grid replication.
    boundaries = set()
    for p in points:
        for delta in (-1, 1):
            q = list(p)
            q[axis] += delta
            if tuple(q) not in points:
                boundaries.add(p[axis] + int(delta == 1))
    return reduce(gcd, boundaries)


def canonical(points):
    sx, sy, sz = (repetition(points, i) for i in range(3))
    shape = {(x//sx, y//sy, z//sz) for x, y, z in points}
    best = None
    for _ in range(4):
        xmax = max(x for x, _, _ in shape)
        for mirror in (False, True):
            k = tuple(sorted((xmax-x if mirror else x, y, z) for x, y, z in shape))
            if best is None or k < best:
                best = k
        shape = {(z, y, xmax-x) for x, y, z in shape}
    return best


def compare(layouts):
    if not isinstance(layouts, dict) or len(layouts) < 2:
        raise ValueError("至少提供两个名称各异的布局")
    groups = defaultdict(list)
    for name, layers in layouts.items():
        try:
            points, bbox = mask(layers)
        except ValueError as err:
            raise ValueError(f"{name} — {err}") from err
        groups[canonical(points)].append({"name": name, "size_xyz": bbox})
    return [members for members in groups.values() if len(members) > 1]


def unique(items):
    result = {}
    for name, value in items:
        if name in result or not name.strip():
            raise ValueError("布局名称重复或为空")
        result[name] = value
    return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("layouts", type=Path)
    args = parser.parse_args()
    try:
        layouts = json.loads(args.layouts.read_text(encoding="utf-8-sig"), object_pairs_hook=unique)
        print(json.dumps({"candidates": compare(layouts),
                          "note": "只列同形候选，须结合使用和视线复核。空列表也不代表合格。"},
                         ensure_ascii=False, indent=2))
    except (ValueError, OSError) as err:
        parser.error(str(err))
