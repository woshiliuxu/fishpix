# -*- coding: utf-8 -*-
"""生成 fishpiX 三个设计方向的 HTML 初稿。真实 backdrop-filter 玻璃，图片 base64 内嵌。"""
import base64, io, os

BASE = os.path.dirname(os.path.abspath(__file__))
IMG = os.path.join(BASE, 'assets', 'img')

def b64(name):
    with open(os.path.join(IMG, name), 'rb') as f:
        return 'data:image/jpeg;base64,' + base64.b64encode(f.read()).decode()

A = {n: b64(n) for n in ['a1.jpg', 'a2.jpg', 'a3.jpg', 'a4.jpg', 'a5.jpg', 'a6.jpg']}
C = {n: b64(n) for n in ['c1.jpg', 'c2.jpg', 'c4.jpg', 'c6.jpg']}

ICONS = {
    'chat': '<path d="M3 5.5h18v11H9l-5 4v-4H3z"/>',
    'doc': '<path d="M6 3h8l5 5v13H6z"/><path d="M14 3v5h5"/>',
    'bell': '<path d="M6 17V11a6 6 0 1112 0v6l2 2H4z"/><path d="M10 21h4"/>',
    'person': '<circle cx="12" cy="8" r="4"/><path d="M4 21c0-4 4-6 8-6s8 2 8 6"/>',
    'search': '<circle cx="11" cy="11" r="6"/><path d="M20 20l-4.5-4.5"/>',
    'refresh': '<path d="M20 12a8 8 0 11-2.6-5.9"/><path d="M20 4v5h-5"/>',
    'users': '<circle cx="9" cy="8" r="3.4"/><path d="M2.5 20c0-3.4 3-5 6.5-5s6.5 1.6 6.5 5"/><path d="M17 5.2a3.4 3.4 0 010 5.6"/><path d="M18.5 14.6c1.8.7 3 2 3 5.4"/>',
    'back': '<path d="M15 5l-7 7 7 7"/>',
    'up': '<path d="M12 20V5"/><path d="M6 11l6-6 6 6"/>',
    'moon': '<path d="M20 14.5A8.5 8.5 0 019.5 4a7 7 0 1010.5 10.5z"/>',
    'sun': '<circle cx="12" cy="12" r="4.2"/><path d="M12 2v2.5M12 19.5V22M2 12h2.5M19.5 12H22M4.9 4.9l1.8 1.8M17.3 17.3l1.8 1.8M4.9 19.1l1.8-1.8M17.3 6.7l1.8-1.8"/>',
    'gear': '<circle cx="12" cy="12" r="3"/><path d="M12 2.5l1.6 2.7 3-.8.7 3 3 .7-.8 3 2.7 1.6-2.7 1.6.8 3-3 .7-.7 3-3-.8L12 21.5l-1.6-2.7-3 .8-.7-3-3-.7.8-3L1.8 12l2.7-1.6-.8-3 3-.7.7-3 3 .8z"/>',
    'eye': '<path d="M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>',
    'logout': '<path d="M14 4H6v16h8"/><path d="M11 12h10"/><path d="M17 8l4 4-4 4"/>',
    'plus': '<path d="M12 5v14M5 12h14"/>',
    'hash': '<path d="M5 9h14M5 15h14M10 4L8 20M16 4l-2 16"/>',
}

def icon(name, size=20, sw=1.7):
    return ('<svg class="ic" width="%d" height="%d" viewBox="0 0 24 24" fill="none" '
            'stroke="currentColor" stroke-width="%s" stroke-linecap="round" '
            'stroke-linejoin="round">%s</svg>') % (size, size, sw, ICONS[name])

# ---------------------------------------------------------------- shared css
SHARED = """
*{margin:0;padding:0;box-sizing:border-box}
html,body{background:var(--board);color:var(--ink);
  font-family:"Roboto","Noto Sans SC","PingFang SC","Microsoft YaHei",system-ui,sans-serif;
  -webkit-font-smoothing:antialiased}
body{min-height:100vh;padding:56px 56px 72px}
.frame{display:inline-block;padding:10px;background:#1a1a1a;border-radius:44px;
  box-shadow:0 0 0 2px #2a2a2a,0 24px 70px rgba(0,0,0,.34);position:relative}
.screen{position:relative;border-radius:36px;overflow:hidden;width:412px;height:892px;
  background:var(--bg)}
.sbar{position:absolute;top:0;left:0;right:0;height:32px;display:flex;align-items:center;
  justify-content:space-between;padding:0 24px;font-size:14px;font-weight:500;z-index:40;
  color:var(--ink);pointer-events:none}
.sbar .ri{display:flex;align-items:center;gap:6px}
.punch{position:absolute;top:10px;left:50%;transform:translateX(-50%);width:14px;height:14px;
  background:#000;border-radius:50%;z-index:45}
.app{position:absolute;top:32px;left:0;right:0;bottom:24px;overflow:hidden}
.gesture{position:absolute;bottom:0;left:0;right:0;height:24px;display:flex;align-items:center;
  justify-content:center;z-index:30}
.gesture i{width:100px;height:4px;border-radius:999px;background:var(--gesture)}
.ic{display:block;flex:none}

/* 玻璃：真实采样背后像素 */
.gl{position:relative;background:var(--gl-bg);backdrop-filter:blur(26px) saturate(190%);
  -webkit-backdrop-filter:blur(26px) saturate(190%);
  box-shadow:0 0 0 .5px var(--gl-edge) inset,0 1px 0 0 var(--gl-hi) inset,
    0 14px 34px -10px var(--gl-shadow)}
.gl::after{content:"";position:absolute;inset:0;border-radius:inherit;pointer-events:none;
  background:linear-gradient(160deg,var(--gl-sheen) 0%,transparent 42%)}

.scroll{position:absolute;inset:0;overflow-y:auto;overflow-x:hidden;scrollbar-width:none}
.scroll::-webkit-scrollbar{display:none}
.amb{position:absolute;inset:0;pointer-events:none}

/* 顶栏：浮在内容之上 */
.top{position:absolute;top:8px;left:12px;right:12px;z-index:20;display:flex;gap:8px;
  align-items:center;justify-content:space-between}
.pill{border-radius:999px;height:46px;display:flex;align-items:center;gap:2px;padding:0 6px}
.pill.t{padding:0 18px;font-size:16px;font-weight:600;letter-spacing:.2px;white-space:nowrap}
.rbtn{width:38px;height:38px;border-radius:50%;display:flex;align-items:center;
  justify-content:center;cursor:pointer;color:var(--ink);transition:transform .16s}
.rbtn:active{transform:scale(.9)}

/* 底栏 */
.nav{position:absolute;left:12px;right:12px;bottom:10px;z-index:20;border-radius:999px;
  height:62px;display:flex;align-items:center;justify-content:space-around;padding:0 6px}
.tab{flex:1;display:flex;flex-direction:column;align-items:center;gap:3px;cursor:pointer;
  color:var(--ink-3);font-size:10.5px;font-weight:500;padding:7px 0;border-radius:999px;
  transition:color .18s,background .18s}
.tab.on{color:var(--ink)}
.tab.on .tb{background:var(--sel);box-shadow:0 0 0 .5px var(--gl-edge) inset}
.tb{width:46px;height:30px;border-radius:999px;display:flex;align-items:center;
  justify-content:center}

/* 内容 */
.pad{padding:74px 16px 96px}
.h1{font-size:32px;font-weight:700;letter-spacing:-.4px;line-height:1.14}
.sub{font-size:13px;color:var(--ink-2);margin-top:6px}
.sect{font-size:12px;font-weight:600;color:var(--ink-2);letter-spacing:.6px;margin:22px 4px 8px}
.card{background:var(--card);border-radius:18px;box-shadow:0 0 0 .5px var(--line) inset;
  overflow:hidden}
.row{display:flex;gap:12px;padding:13px 14px;align-items:flex-start;position:relative;cursor:pointer}
.row+.row::before{content:"";position:absolute;left:62px;right:0;top:0;height:.5px;background:var(--line)}
.av{border-radius:50%;object-fit:cover;flex:none;background:var(--chip)}
.rt{flex:1;min-width:0}
.ttl{font-size:15px;font-weight:600;line-height:1.36;display:-webkit-box;-webkit-line-clamp:2;
  -webkit-box-orient:vertical;overflow:hidden}
.pv{font-size:13px;color:var(--ink-2);line-height:1.5;margin-top:4px;display:-webkit-box;
  -webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.meta{font-size:11.5px;color:var(--ink-3);margin-top:7px;display:flex;gap:8px;align-items:center}
.foot{font-size:12px;color:var(--ink-3);padding:10px 6px 0;line-height:1.5}

/* 聊天 */
.msg{display:flex;gap:9px;margin-bottom:14px;align-items:flex-end}
.msg.me{flex-direction:row-reverse}
.bub{max-width:262px;padding:10px 13px;border-radius:20px;font-size:14.5px;line-height:1.48;
  box-shadow:0 1px 2px rgba(0,0,0,.05)}
.msg.me .bub{border-bottom-right-radius:6px;background:var(--me);color:var(--me-ink)}
.msg:not(.me) .bub{border-bottom-left-radius:6px;background:var(--you);color:var(--you-ink)}
.nm{font-size:11.5px;color:var(--ink-3);margin:0 0 4px 2px}
.day{text-align:center;font-size:11.5px;color:var(--ink-3);margin:2px 0 16px}
.composer{position:absolute;left:12px;right:12px;bottom:82px;z-index:20;height:50px;
  border-radius:999px;display:flex;align-items:center;gap:8px;padding:0 7px 0 18px}
.composer input{flex:1;background:none;border:0;outline:0;font-size:15px;color:var(--ink);
  font-family:inherit}
.composer input::placeholder{color:var(--ink-3)}
.send{width:36px;height:36px;border-radius:50%;background:var(--accent);color:#1b1608;
  display:flex;align-items:center;justify-content:center;cursor:pointer;flex:none}

/* 展示板 */
.bd{max-width:1700px;margin:0 auto}
.bh{margin-bottom:40px}
.bh .k{font-size:12px;letter-spacing:2.4px;color:var(--ink-2);font-weight:600}
.bh h2{font-size:40px;font-weight:700;letter-spacing:-1px;margin-top:10px;line-height:1.1}
.bh p{font-size:15px;color:var(--ink-2);margin-top:12px;max-width:640px;line-height:1.65}
.lab{font-size:12.5px;color:var(--ink-2);margin-bottom:10px;display:flex;gap:8px;align-items:baseline}
.lab b{color:var(--ink);font-weight:600;font-size:13px}
"""

# ---------------------------------------------------------------- 方向 A
A_CSS = """
:root{--board:#eceae4;--bg:#F2F2F7;--card:#FFFFFF;--line:rgba(60,60,67,.11);
  --ink:#1C1C1E;--ink-2:#6C6C70;--ink-3:#A0A0A6;--chip:#E5E5EA;
  --gl-bg:rgba(255,255,255,.46);--gl-edge:rgba(255,255,255,.75);--gl-hi:rgba(255,255,255,.9);
  --gl-shadow:rgba(40,34,20,.20);--gl-sheen:rgba(255,255,255,.42);
  --sel:rgba(240,211,94,.36);--accent:#F0D35E;--me:#1C1C1E;--me-ink:#fff;
  --you:#fff;--you-ink:#1C1C1E;--gesture:rgba(0,0,0,.42)}
.amb{background:
  radial-gradient(120% 62% at 8% 0%,rgba(240,211,94,.42),transparent 62%),
  radial-gradient(90% 54% at 100% 16%,rgba(255,168,120,.30),transparent 60%),
  radial-gradient(110% 58% at 30% 104%,rgba(120,170,255,.24),transparent 62%),
  var(--bg)}
.boardA{display:grid;grid-template-columns:auto auto auto;gap:26px 28px;align-items:start}
.hero{grid-row:span 2}
.anno{align-self:end;padding:22px 24px;border-radius:20px;background:rgba(255,255,255,.55);
  box-shadow:0 0 0 .5px rgba(60,60,67,.12) inset;font-size:13.5px;line-height:1.78;
  color:var(--ink-2);max-width:305px}
.anno b{color:var(--ink);font-weight:600}
.anno i{display:block;font-style:normal;font-size:11.5px;letter-spacing:1.6px;
  color:var(--ink-3);font-weight:600;margin-bottom:10px}
"""

# ---------------------------------------------------------------- 方向 B
B_CSS = """
:root{--board:#0d0c0a;--bg:#000;--card:rgba(255,255,255,.07);--line:rgba(255,255,255,.10);
  --ink:#F5F3EE;--ink-2:#A9A49A;--ink-3:#6E6A62;--chip:#2A2925;
  --gl-bg:rgba(48,44,34,.42);--gl-edge:rgba(255,244,214,.24);--gl-hi:rgba(255,246,220,.30);
  --gl-shadow:rgba(0,0,0,.60);--gl-sheen:rgba(255,240,200,.16);
  --sel:rgba(240,211,94,.22);--accent:#F0D35E;--me:#F0D35E;--me-ink:#191500;
  --you:rgba(255,255,255,.11);--you-ink:#F5F3EE;--gesture:rgba(255,255,255,.55)}
.amb{background:
  radial-gradient(130% 70% at 14% -6%,rgba(240,211,94,.50),transparent 58%),
  radial-gradient(100% 60% at 108% 30%,rgba(255,120,70,.34),transparent 60%),
  radial-gradient(120% 66% at 40% 108%,rgba(86,120,255,.34),transparent 62%),
  #000}
.bh .k{color:var(--accent)}
.boardB{display:flex;gap:26px;align-items:flex-start;flex-wrap:wrap}
.boardB>div:nth-child(2){margin-top:56px}
.boardB>div:nth-child(3){margin-top:18px}
.boardB>div:nth-child(4){margin-top:86px}
"""

# ---------------------------------------------------------------- 方向 C
C_CSS = """
:root{--board:#f7f6f2;--bg:#FBFAF7;--card:#FFFFFF;--line:rgba(28,28,30,.10);
  --ink:#141414;--ink-2:#5E5E5E;--ink-3:#9A9A9A;--chip:#E8E7E2;
  --gl-bg:rgba(255,255,255,.58);--gl-edge:rgba(20,20,20,.10);--gl-hi:rgba(255,255,255,.95);
  --gl-shadow:rgba(20,20,20,.16);--gl-sheen:rgba(255,255,255,.55);
  --sel:rgba(20,20,20,.92);--accent:#141414;--me:#141414;--me-ink:#fff;
  --you:#fff;--you-ink:#141414;--gesture:rgba(0,0,0,.42)}
.amb{background:
  radial-gradient(100% 46% at 50% -8%,rgba(240,211,94,.30),transparent 64%),
  var(--bg)}
.boardC{display:grid;grid-template-columns:auto auto auto;gap:34px;align-items:center}
.close{background:var(--card);border-radius:26px;box-shadow:0 0 0 .5px var(--line) inset,
  0 30px 70px -30px rgba(20,20,20,.28);padding:34px;width:430px}
.close h4{font-size:12px;letter-spacing:2px;color:var(--ink-2);font-weight:600;margin-bottom:20px}
.demo{position:relative;height:210px;border-radius:20px;overflow:hidden;margin-bottom:26px}
.demo img{position:absolute;inset:0;width:100%;height:100%;object-fit:cover}
.demo .cap{position:absolute;left:12px;right:12px;bottom:12px;height:58px;border-radius:999px;
  display:flex;align-items:center;gap:10px;padding:0 8px 0 18px;color:#fff;
  background:rgba(30,28,22,.38);backdrop-filter:blur(22px) saturate(180%);
  -webkit-backdrop-filter:blur(22px) saturate(180%);
  box-shadow:0 0 0 .5px rgba(255,255,255,.34) inset,0 1px 0 rgba(255,255,255,.4) inset,
    0 12px 30px -8px rgba(0,0,0,.45)}
.demo .cap span{flex:1;font-size:14.5px}
.demo .cap .go{width:40px;height:40px;border-radius:50%;background:#F0D35E;color:#1b1608;
  display:flex;align-items:center;justify-content:center}
.note{font-size:13.5px;line-height:1.75;color:var(--ink-2)}
.note b{color:var(--ink);font-weight:600}
"""

def statusbar():
    return ('<div class="sbar"><span>9:41</span><div class="ri">'
            '<svg width="14" height="10" viewBox="0 0 14 10" fill="currentColor">'
            '<rect x="0" y="6" width="2" height="4" rx=".5"/><rect x="4" y="4" width="2" height="6" rx=".5"/>'
            '<rect x="8" y="2" width="2" height="8" rx=".5"/><rect x="12" y="0" width="2" height="10" rx=".5"/></svg>'
            '<svg width="14" height="10" viewBox="0 0 14 10" fill="none">'
            '<path d="M7 9a1 1 0 100-2 1 1 0 000 2z" fill="currentColor"/>'
            '<path d="M3 6a5 5 0 018 0" stroke="currentColor" stroke-width="1.2"/>'
            '<path d="M.5 3.5a11 11 0 0113 0" stroke="currentColor" stroke-width="1.2" opacity=".6"/></svg>'
            '<div style="width:22px;height:10px;border:1.5px solid currentColor;border-radius:2px;padding:1px">'
            '<div style="width:86%;height:100%;background:currentColor;border-radius:1px"></div></div>'
            '<span style="font-size:11px;font-weight:600;margin-left:2px">86%</span>'
            '</div></div>')

def phone(inner, scale=1.0, scroll=0):
    s = 'transform:scale(%s);transform-origin:top left;margin-right:%dpx;margin-bottom:%dpx' % (
        scale, int(412 * (scale - 1)), int(892 * (scale - 1)))
    inner = inner.replace('<div class="scroll">',
                          '<div class="scroll" data-scroll="%d">' % scroll, 1)
    return ('<div class="frame" style="%s"><div class="screen">%s<div class="punch"></div>'
            '<div class="app"><div class="amb"></div>%s</div>'
            '<div class="gesture"><i></i></div></div></div>') % (s, statusbar(), inner)

def topbar(title, icons):
    btns = ''.join('<div class="rbtn">%s</div>' % icon(i, 19) for i in icons)
    return ('<div class="top"><div class="pill gl t">%s</div>'
            '<div class="pill gl">%s</div></div>') % (title, btns)

def navbar(active):
    items = [('chat', '聊天室'), ('doc', '文章'), ('bell', '通知'), ('person', '我的')]
    out = []
    for k, name in items:
        on = ' on' if k == active else ''
        out.append('<div class="tab%s"><div class="tb">%s</div>%s</div>' % (on, icon(k, 21), name))
    return '<div class="nav gl">%s</div>' % ''.join(out)

CHAT = [
    ('day', '今天 09:12'),
    ('a2', '林深见鹿', '有人试过 Compose 的 graphicsLayer 录屏吗，想做聊天背景虚化'),
    ('a5', '阿泽', '试过，API 33 以上才有 RenderEffect，低版本得降级'),
    ('a3', '摸鱼小队长', '下午茶拼单，差一杯免配送费，有人上车吗'),
    ('me', '', '给我来一杯冰美式'),
    ('a1', '晚风', 'Kotlin 2.4 的 K2 编译器终于不卡了，编译快了快一半'),
    ('a4', '老周', '那我把 CI 镜像也升一下'),
    ('me', '', '顺便把 detekt 也更新了'),
    ('a6', 'Nico', '有人一起看今晚的发布吗'),
]

def chat_body():
    out = ['<div class="pad" style="padding-bottom:150px">',
           '<div class="h1">聊天室</div><div class="sub">在线 128 人 · 已连接</div>',
           '<div style="height:18px"></div>']
    for kind, who, *rest in CHAT:
        if kind == 'day':
            out.append('<div class="day">%s</div>' % who)
            continue
        if kind == 'me':
            out.append('<div class="msg me"><div class="bub">%s</div></div>' % rest[0])
        else:
            out.append('<div class="msg"><img class="av" src="%s" width="34" height="34">'
                       '<div><div class="nm">%s</div><div class="bub">%s</div></div></div>'
                       % (A[kind + '.jpg'], who, rest[0]))
    out.append('</div>')
    out.append('<div class="composer gl"><input placeholder="说点什么…">'
               '<div class="send">%s</div></div>' % icon('up', 19, 2.2))
    return ''.join(out)

ARTICLES = [
    ('a1', '晚风', '用 Compose 复刻 iOS 27 液态玻璃：一次踩坑记录',
     '玻璃控件必须放在 overlay 层，采样层只能是纯色或真实内容，否则会自己采自己。', '前端', '86'),
    ('a3', '摸鱼小队长', '为什么我把 side project 从 Electron 换回了原生',
     '包体积从 140MB 降到 6.6MB，启动时间从 2.4 秒降到 0.3 秒，值了。', '随笔', '142'),
    ('a2', '林深见鹿', '聊聊 Android 13 上的 RenderEffect 性能边界',
     '实测模糊半径超过 40dp 后帧率明显下滑，滚动中的玻璃要单独降采样。', 'Android', '53'),
    ('a6', 'Nico', '写给后端同学的 Kotlin 协程速成',
     'suspend 不是线程，structured concurrency 才是关键，launch 和 async 别混用。', 'Kotlin', '219'),
    ('a4', '老周', 'Gradle 9 + AGP 9 迁移清单',
     '内置 Kotlin 之后不能再单独 apply kotlin-android 插件，jvmTarget 会自动跟随。', '工具链', '77'),
]

def articles_body():
    out = ['<div class="pad"><div class="h1">文章</div>'
           '<div class="sub">游客浏览 · 公开文章</div>',
           '<div class="sect">分类</div>',
           '<div class="card" style="padding:5px;display:flex;gap:4px;border-radius:14px">']
    for i, t in enumerate(['最新', '长文', '问答', '精粹']):
        on = 'background:var(--sel);font-weight:600;color:var(--ink)' if i == 0 else 'color:var(--ink-2)'
        out.append('<div style="flex:1;text-align:center;font-size:13px;padding:8px 0;'
                   'border-radius:10px;%s">%s</div>' % (on, t))
    out.append('</div><div class="sect">最新文章</div><div class="card">')
    for av, who, title, pv, tag, cm in ARTICLES:
        out.append('<div class="row"><img class="av" src="%s" width="40" height="40">'
                   '<div class="rt"><div class="ttl">%s</div><div class="pv">%s</div>'
                   '<div class="meta"><span>%s</span><span>·</span><span>%s</span>'
                   '<span style="margin-left:auto">%s 评论</span></div></div></div>'
                   % (A[av + '.jpg'], title, pv, who, tag, cm))
    out.append('</div><div class="foot">共 5 篇 · 点击查看详情</div></div>')
    return ''.join(out)

def notif_body():
    return ('<div class="pad"><div class="h1">通知</div><div class="sub">暂无未读</div></div>'
            '<div style="position:absolute;inset:0;display:flex;flex-direction:column;'
            'align-items:center;justify-content:center;padding:0 40px;text-align:center">'
            '<div style="width:66px;height:66px;border-radius:50%%;display:flex;align-items:center;'
            'justify-content:center;background:var(--card);box-shadow:0 0 0 .5px var(--line) inset;'
            'color:var(--ink-3)">%s</div>'
            '<div style="font-size:17px;font-weight:600;margin-top:18px">还没有通知</div>'
            '<div style="font-size:13.5px;color:var(--ink-2);margin-top:8px;line-height:1.6">'
            '有人回复你的文章、在聊天室提到你，<br>都会出现在这里</div></div>'
            % icon('bell', 27, 1.5))

def profile_body():
    return ('<div class="pad"><div class="h1">我的</div><div class="sub">未登录</div>'
            '<div class="sect">账号</div><div class="card">'
            '<div class="row" style="align-items:center">'
            '<div class="av" style="width:52px;height:52px;display:flex;align-items:center;'
            'justify-content:center;color:var(--ink-3)">%s</div>'
            '<div class="rt"><div class="ttl" style="font-size:17px">未登录</div>'
            '<div class="pv">登录后可以发言、收藏和同步阅读进度</div></div>'
            '<div style="color:var(--ink-3);align-self:center">%s</div></div></div>'
            '<div class="sect">外观</div><div class="card">'
            '<div class="row" style="align-items:center"><div style="color:var(--ink-2)">%s</div>'
            '<div class="rt"><div class="ttl" style="font-size:15px">深色外观</div></div>'
            '<div style="width:46px;height:28px;border-radius:999px;background:var(--chip);'
            'position:relative;align-self:center"><i style="position:absolute;top:3px;left:3px;'
            'width:22px;height:22px;border-radius:50%%;background:#fff;box-shadow:0 1px 3px rgba(0,0,0,.2)"></i></div>'
            '</div></div>'
            '<div class="sect">关于</div><div class="card">'
            '<div class="row" style="align-items:center"><div style="color:var(--ink-2)">%s</div>'
            '<div class="rt"><div class="ttl" style="font-size:15px">版本</div></div>'
            '<div style="color:var(--ink-3);font-size:14px;align-self:center">0.1.0</div></div>'
            '</div>'
            '<div class="card" style="margin-top:22px"><div class="row" style="align-items:center;'
            'justify-content:center;color:#E5484D;font-weight:600;font-size:15px">%s 退出登录</div></div>'
            '<div class="foot">摸鱼派客户端 · 第一版框架</div></div>'
            % (icon('person', 24, 1.6), icon('back', 18, 2.2), icon('moon', 20),
               icon('gear', 20), icon('logout', 19)))

SCROLL_JS = """<script>
document.querySelectorAll('.scroll').forEach(function(el){
  var v = parseInt(el.getAttribute('data-scroll') || '0', 10);
  if (v) el.scrollTop = v;
});
</script>"""

def build(path, css, head, body):
    body = body + SCROLL_JS
    html = ('<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8">'
            '<meta name="viewport" content="width=device-width,initial-scale=1">'
            '<title>%s</title><style>%s%s</style></head><body>%s</body></html>'
            % (head[0], SHARED, css, body))
    with open(path, 'w', encoding='utf-8') as f:
        f.write(html)
    print('wrote', path, len(html) // 1024, 'KB')

# ---------------------------------------------------------------- 组装
def dirA():
    hero = phone(topbar('聊天室', ['users', 'refresh'])
                 + '<div class="scroll">%s</div>' % chat_body() + navbar('chat'), 1.42, 210)
    p2 = phone(topbar('文章', ['search', 'refresh'])
               + '<div class="scroll">%s</div>' % articles_body() + navbar('doc'), 0.74, 330)
    p3 = phone(topbar('通知', ['moon'])
               + '<div class="scroll">%s</div>' % notif_body() + navbar('bell'), 0.74)
    p4 = phone(topbar('我的', ['moon'])
               + '<div class="scroll">%s</div>' % profile_body() + navbar('person'), 0.74)
    anno = ('<div class="anno"><i>玻璃为什么这次看得见</i>'
            '顶栏和底栏<b>不是</b>把内容推开，而是浮在内容之上。'
            '列表滚到栏底时会被真实模糊，所以你能看到气泡和文字在玻璃后面化开。'
            '页面底下那层很淡的暖色场，是给玻璃边缘折射用的——'
            '背后是纯色，玻璃就只是一块灰板。</div>')
    body = ('<div class="bd"><div class="bh"><div class="k">方向 A · 原生玻璃</div>'
            '<h2>内容滚到玻璃下面</h2>'
            '<p>顶栏和底栏是浮在内容之上的玻璃胶囊，页面内容被登记成采样源。'
            '聊天气泡、文章行从栏底滑过时会被真实模糊，这是 iOS 27 液态玻璃最核心的那一下。'
            '页面底加了一层很淡的氛围色场，让玻璃边缘有明暗可折射。</p></div>'
            '<div class="boardA">'
            '<div class="hero"><div class="lab"><b>聊天室</b>主屏 · 顶栏正在模糊滚上来的气泡</div>%s</div>'
            '<div><div class="lab"><b>文章</b>列表</div>%s</div>'
            '<div><div class="lab"><b>通知</b>空状态</div>%s</div>'
            '<div><div class="lab"><b>我的</b>设置</div>%s</div>'
            '%s</div></div>') % (hero, p2, p3, p4, anno)
    build(os.path.join(BASE, 'A-原生玻璃.html'), A_CSS,
          ('方向 A · 原生玻璃 — fishpiX',), body)

def dirB():
    ph = []
    for title, icons, content, tab, lab, sub, sc in [
        ('聊天室', ['users', 'refresh'], chat_body(), 'chat', '聊天室', '主屏', 210),
        ('文章', ['search', 'refresh'], articles_body(), 'doc', '文章', '列表', 330),
        ('通知', ['sun'], notif_body(), 'bell', '通知', '空状态', 0),
        ('我的', ['sun'], profile_body(), 'person', '我的', '设置', 0),
    ]:
        ph.append('<div><div class="lab"><b>%s</b>%s</div>%s</div>' % (
            lab, sub, phone(topbar(title, icons) + '<div class="scroll">%s</div>' % content
                            + navbar(tab), 0.74, sc)))
    body = ('<div class="bd"><div class="bh"><div class="k">方向 B · 深色沉浸</div>'
            '<h2>玻璃浮在氛围层上</h2>'
            '<p>整屏深色，背景是一层随品牌黄推出来的氛围色场。玻璃控件不再只是"半透明灰板"，'
            '它会把这层色场的明暗折射出来，边缘高光和内阴影都读得出来。'
            '聊天气泡用品牌黄做自己发的消息，其余全部压成中性灰。</p></div>'
            '<div class="boardB">%s</div></div>') % ''.join(ph)
    build(os.path.join(BASE, 'B-深色沉浸.html'), B_CSS,
          ('方向 B · 深色沉浸 — fishpiX',), body)

def dirC():
    p1 = phone(topbar('文章', ['search', 'refresh'])
               + '<div class="scroll">%s</div>' % articles_body() + navbar('doc'), 0.92, 330)
    p2 = phone(topbar('聊天室', ['users', 'refresh'])
               + '<div class="scroll">%s</div>' % chat_body() + navbar('chat'), 0.92, 210)
    close = ('<div class="close"><h4>局部特写 · 玻璃输入栏</h4>'
             '<div class="demo"><img src="%s"><div class="cap"><span>说点什么…</span>'
             '<div class="go">%s</div></div></div>'
             '<div class="note">玻璃只用在<b>内容真的会从下面经过</b>的地方：底部导航胶囊和输入栏。'
             '列表本身不加任何玻璃，层级全靠字重和留白。'
             '品牌黄在这套里只出现一次——发送键。</div></div>'
             % (C['c2.jpg'], icon('up', 20, 2.2)))
    body = ('<div class="bd"><div class="bh"><div class="k">方向 C · 墨白纸感</div>'
            '<h2>只在必要处放玻璃</h2>'
            '<p>黑白灰到底，玻璃克制到两处：底部胶囊和输入栏。'
            '信息层级交给字号和字重，不靠卡片材质。'
            '如果你要的是"干净"而不是"炫技"，这版最接近。</p></div>'
            '<div class="boardC"><div><div class="lab"><b>文章</b>列表</div>%s</div>'
            '<div><div class="lab"><b>聊天室</b>主屏</div>%s</div>%s</div></div>') % (p1, p2, close)
    build(os.path.join(BASE, 'C-墨白纸感.html'), C_CSS,
          ('方向 C · 墨白纸感 — fishpiX',), body)

dirA(); dirB(); dirC()
