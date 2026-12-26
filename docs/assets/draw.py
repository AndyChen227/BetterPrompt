"""Draws every illustration in this folder, once in English and once in Chinese.

Run from anywhere:  python docs/assets/draw.py
Needs only the Python standard library.
"""
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent

INK, SOFT, LINE, PANEL = "#1F2A44", "#5B6780", "#C9D3E3", "#F6F9FE"
BLUE, GREEN, ORANGE, RED, STEEL = "#2F80ED", "#27AE60", "#F2994A", "#E5484D", "#AEB9CB"
FONT = "'Segoe UI',Roboto,'Helvetica Neue',Arial,'PingFang SC','Microsoft YaHei','Noto Sans CJK SC',sans-serif"


# ---------------------------------------------------------------- basic shapes

def text(x, y, s, size=18, color=INK, anchor="middle", bold=False):
    weight = ' font-weight="700"' if bold else ""
    return f'<text x="{x}" y="{y}" font-size="{size}" fill="{color}" text-anchor="{anchor}"{weight}>{s}</text>'


def label(x, y, title, note, anchor="middle", color=INK):
    return text(x, y, title, 19, color, anchor, True) + text(x, y + 23, note, 16, SOFT, anchor)


def rect(x, y, w, h, fill, r=6, stroke="none", sw=2, extra=""):
    return f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{fill}" stroke="{stroke}" stroke-width="{sw}" {extra}/>'


def circle(x, y, r, fill="none", stroke="none", sw=2, extra=""):
    return f'<circle cx="{x}" cy="{y}" r="{r}" fill="{fill}" stroke="{stroke}" stroke-width="{sw}" {extra}/>'


def line(x1, y1, x2, y2, color=SOFT, sw=2, extra=""):
    return f'<line x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}" stroke="{color}" stroke-width="{sw}" stroke-linecap="round" {extra}/>'


def path(d, color=INK, sw=3, fill="none", extra=""):
    return f'<path d="{d}" fill="{fill}" stroke="{color}" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round" {extra}/>'


def tick(x, y, s=1.0, color=GREEN):
    return circle(x, y, 13 * s, color) + path(f"M{x-6*s} {y} l{4.5*s} {5*s} l{8*s} {-9*s}", "#fff", 3 * s)


def cross(x, y, s=1.0, color=RED):
    return circle(x, y, 13 * s, color) + path(f"M{x-5*s} {y-5*s} l{10*s} {10*s} M{x+5*s} {y-5*s} l{-10*s} {10*s}", "#fff", 3 * s)


def arrow(x1, y1, x2, y2, color, sw=6):
    a = math.atan2(y2 - y1, x2 - x1)
    h = sw * 2.4
    bx, by = x2 - h * math.cos(a), y2 - h * math.sin(a)
    px, py = h * 0.7 * math.sin(a), -h * 0.7 * math.cos(a)
    head = f'<polygon points="{x2:.1f},{y2:.1f} {bx+px:.1f},{by+py:.1f} {bx-px:.1f},{by-py:.1f}" fill="{color}"/>'
    return line(x1, y1, f"{bx:.1f}", f"{by:.1f}", color, sw) + head


def save(name, lang, w, h, title, body, panel=True):
    bg = rect(1, 1, w - 2, h - 2, PANEL, 18, LINE, 2) if panel else ""
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {w} {h}" width="{w}" height="{h}" role="img" '
           f'font-family="{FONT}"><title>{title}</title>{bg}{body}</svg>\n')
    out = HERE / (f"{name}.{lang}.svg" if lang else f"{name}.svg")
    out.write_text(svg, encoding="utf-8", newline="\n")
    print("wrote", out.name)


def progress(lang, title, stops, here, say):
    """A road of milestones. Each stop is (line 1, line 2, "done" | "doing" | "todo")."""
    gap = 840 / (len(stops) - 1)
    b = rect(30, 98, 940, 44, "#46536E", 22) + line(56, 120, 944, 120, "#fff", 3, 'stroke-dasharray="16 14" opacity="0.55"')
    for i, (one, two, state) in enumerate(stops):
        x = round(80 + i * gap, 1)
        color = {"done": GREEN, "doing": ORANGE, "todo": LINE}[state]
        b += circle(x, 120, 31, PANEL) + circle(x, 120, 23, GREEN if state == "done" else "#fff", color, 7)
        if state == "done":
            b += path(f"M{x-10} 120 l7 8 l14 -16", "#fff", 5)
        elif state == "doing":
            b += "".join(circle(x + dx, 120, 3.5, ORANGE) for dx in (-10, 0, 10))
        ink = SOFT if state == "todo" else INK
        b += text(x, 178, one, 17, ink, bold=True) + text(x, 200, two, 17, ink, bold=True)
    x = round(80 + here * gap, 1)
    b += line(x, 82, x, 30, INK, 4) + path(f"M{x} 30 l34 11 l-34 11 z", ORANGE, 2, ORANGE)
    left = here > len(stops) / 2
    b += text(x - 16 if left else x + 46, 56, say, 20, INK, "end" if left else "start", True)
    save("progress", lang, 1000, 226, title, b)


def folder(name, color, inner):
    b = path("M30 52 q0 -14 14 -14 h52 l16 18 h84 q14 0 14 14 v84 q0 14 -14 14 h-152 q-14 0 -14 -14 z", color, 0, color)
    save(f"folder-{name}", "", 240, 190, name, b + rect(30, 70, 180, 98, "#fff", 14, color, 5) + inner, panel=False)


# ---------------------------------------------------------------- the pictures

def card(x, y, w, h, title, lines, color, size=17):
    """A paper card with a coloured heading."""
    b = rect(x, y, w, h, "#fff", 12, color, 3) + text(x + 20, y + 32, title, 18, color, "start", True)
    return b + "".join(text(x + 20, y + 62 + 25 * i, s, size, INK, "start") for i, s in enumerate(lines))


def overview(lang):
    t = {
        "en": ["A long prompt goes in, sixteen small rules clean it, a short prompt comes out",
               "What you typed: 60 tokens", ["Hello! Could you please explain", "what recursion is?? I need this", "in order to prepare for my exam.", "I need this in order to prepare", "for my exam. Please use bullet", "points. Answer as a list. …"],
               "16 rules, one after another", "Level 1: clean the text", ["greetings", "wordy phrases", "repeats", "punctuation"], "Level 2: control the answer", ["repeated format requests", "conflicts, length limits"],
               "What gets sent: 27 tokens", ["Explain what recursion is? I need", "this to prepare for my exam.", "Please use bullet points.", "Be concise. Include 25 examples."], "55% shorter", "Every change is written down, so you can check it."],
        "zh": ["长提示词进去，十六条小规则逐条清理，短提示词出来",
               "你输入的：60 个 token", ["Hello! Could you please explain", "what recursion is?? I need this", "in order to prepare for my exam.", "I need this in order to prepare", "for my exam. Please use bullet", "points. Answer as a list. …"],
               "16 条规则，依次执行", "第一级：清理文字", ["寒暄客套", "啰嗦短语", "重复内容", "标点空格"], "第二级：控制输出要求", ["重复的格式要求", "互相矛盾、长度上限"],
               "真正发出的：27 个 token", ["Explain what recursion is? I need", "this to prepare for my exam.", "Please use bullet points.", "Be concise. Include 25 examples."], "缩短 55%", "每一处改动都有记录，可以逐条核对。"],
    }[lang]
    b = card(24, 60, 296, 224, t[1], t[2], RED) + arrow(328, 172, 366, 172, SOFT, 5)
    b += rect(374, 30, 256, 290, "#EAF2FE", 16, BLUE, 3) + text(502, 60, t[3], 18, BLUE, bold=True)
    b += rect(390, 76, 224, 132, "#fff", 10) + text(502, 100, t[4], 16, INK, bold=True)
    for i, s in enumerate(t[5]):
        x, y = 394 + 110 * (i % 2), 112 + 46 * (i // 2)
        b += rect(x, y, 106, 38, "#DCE9FD", 8) + text(x + 53, y + 24, s, 14, INK)
    b += rect(390, 218, 224, 92, "#fff", 10) + text(502, 240, t[6], 16, INK, bold=True)
    b += "".join(text(502, 266 + 23 * i, s, 15, SOFT) for i, s in enumerate(t[7]))
    b += arrow(638, 172, 676, 172, SOFT, 5) + card(684, 84, 292, 176, t[8], t[9], GREEN)
    b += text(830, 300, t[10], 26, GREEN, bold=True) + text(500, 358, t[11], 18, SOFT)
    save("overview", lang, 1000, 380, t[0], b)


def protected(lang):
    t = {"en": ["Quotes and code are locked before any rule runs", "Your prompt", "Please fix", "`in order to`", "in this text", "outside: rules may edit", "inside quotes or code: locked, never touched"],
         "zh": ["规则执行之前，先把引号和代码锁住", "你的提示词", "Please fix", "`in order to`", "in this text", "外面：规则可以修改", "引号或代码里面：上锁，一个字都不动"]}[lang]
    b = text(40, 44, t[1], 18, SOFT, "start", True)
    b += rect(40, 60, 250, 64, "#E4F6EB", 10, GREEN, 3) + text(165, 99, t[2], 20)
    b += rect(306, 60, 330, 64, "#FDE6CF", 10, ORANGE, 4) + text(490, 99, t[3], 20)
    b += rect(328, 86, 26, 22, ORANGE, 4) + path("M333 86 v-6 a8 8 0 0 1 16 0 v6", ORANGE, 4)
    b += rect(652, 60, 308, 64, "#E4F6EB", 10, GREEN, 3) + text(806, 99, t[4], 20)
    b += rect(40, 150, 20, 20, "#E4F6EB", 4, GREEN, 3) + text(72, 166, t[5], 17, INK, "start")
    b += rect(430, 150, 20, 20, "#FDE6CF", 4, ORANGE, 3) + text(462, 166, t[6], 17, INK, "start")
    save("protected-text", lang, 1000, 190, t[0], b)


def benchmark(lang):
    t = {"en": ["Average shortening in the offline test", "20 Chinese questions", "4 made-up English samples", "16 real ones, 4 added later", "only checks that the rules fire", "4.3%", "38.0%"],
         "zh": ["离线测试里平均缩短了多少", "20 条中文提问", "4 条特意编写的英文样本", "16 条真实提问，4 条后来补写", "只用来检查规则会不会触发", "4.3%", "38.0%"]}[lang]
    b = text(40, 44, t[0], 20, INK, "start", True)
    for y, name, note, value, color, v in ((84, t[1], t[3], t[5], BLUE, 4.3), (158, t[2], t[4], t[6], STEEL, 38.0)):
        b += text(300, y + 14, name, 18, INK, "end", True) + text(300, y + 37, note, 15, SOFT, "end")
        b += rect(320, y, 560, 40, "#E9EEF6", 6) + rect(320, y, round(560 * v / 50, 1), 40, color, 6) + text(320 + 560 * v / 50 + 14, y + 28, value, 22, INK, "start", True)
    b += "".join(text(320 + 112 * i, 228, f"{10*i}%", 15, SOFT) for i in range(6))
    save("benchmark", lang, 1000, 246, t[0], b)


def roads(lang):
    s = {"en": [("Cleaning", "rules"), ("Web page", "with steps"), ("Real token", "counting"), ("Safety for", "quotes, code"), ("Offline", "test set"), ("Chinese", "prompts"), ("Longer", "chats")],
         "zh": [("清理", "规则"), ("分步展示的", "网页"), ("真实", "token 计数"), ("保护", "引号和代码"), ("离线", "测试集"), ("支持", "中文提示词"), ("处理", "长对话")]}[lang]
    state = ["done"] * 5 + ["doing", "todo"]
    progress(lang, {"en": "Milestones of BetterPrompt", "zh": "BetterPrompt 的进度"}[lang], [(*a, b) for a, b in zip(s, state)], 5,
             {"en": "Here now: version 1.9.1, 5 milestones done", "zh": "现在在这里：1.9.1 版，已完成 5 个里程碑"}[lang])


def folders():
    folder("docs", BLUE, rect(62, 88, 52, 62, "#DCE9FD", 5) + rect(126, 88, 52, 62, "#DCE9FD", 5) + "".join(line(x, y, x + 32, y, BLUE, 4) for x in (72, 136) for y in (103, 118, 133)))
    folder("src", GREEN, path("M90 98 l-22 21 l22 21 M150 98 l22 21 l-22 21 M130 92 l-20 54", GREEN, 8))
    folder("benchmark", ORANGE, line(66, 152, 174, 152, ORANGE, 5) + rect(78, 122, 20, 28, ORANGE, 3) + rect(110, 104, 20, 46, ORANGE, 3) + rect(142, 88, 20, 62, ORANGE, 3))


if __name__ == "__main__":
    for language in ("en", "zh"):
        for picture in (overview, protected, benchmark, roads):
            picture(language)
    folders()
