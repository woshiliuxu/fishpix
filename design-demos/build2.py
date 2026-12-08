# -*- coding: utf-8 -*-
"""fishpiX 视觉重做 —— 严格对齐 Glasmio demo 的视觉语言。
纯平冷灰底 / 纯白大圆角卡片 / 零阴影 / 大字号 / 内容滚到玻璃栏下面被真实模糊。
"""
import io, os

BASE = os.path.dirname(os.path.abspath(__file__))

ICONS = {
    'chat':    '<path d="M4 6.5A2.5 2.5 0 0 1 6.5 4h11A2.5 2.5 0 0 1 20 6.5v7a2.5 2.5 0 0 1-2.5 2.5H11l-4.2 3.4c-.5.4-1.3 0-1.3-.6V16A2.5 2.5 0 0 1 4 13.5z"/>',
    'doc':     '<path d="M6.5 3.5h7.2L19 8.8v10.7a1.5 1.5 0 0 1-1.5 1.5H6.5A1.5 1.5 0 0 1 5 19.5V5a1.5 1.5 0 0 1 1.5-1.5z"/><path d="M13.5 3.8V9H18.6"/><path d="M8.5 13.5h7M8.5 17h4.5"/>',
    'bell':    '<path d="M6 16.5V11a6 6 0 1 1 12 0v5.5l1.6 2.2H4.4z"/><path d="M9.8 21.2a2.3 2.3 0 0 0 4.4 0"/>',
    'person':  '<circle cx="12" cy="8" r="3.6"/><path d="M4.8 20.2c.6-3.6 3.6-5.7 7.2-5.7s6.6 2.1 7.2 5.7"/>',
    'users':   '<circle cx="9" cy="8" r="3.2"/><path d="M2.8 19.8c.5-3.2 3-5 6.2-5s5.7 1.8 6.2 5"/><path d="M16.2 5.2a3.2 3.2 0 0 1 0 5.9"/><path d="M17.6 14.9c2 .5 3.3 2.1 3.7 4.9"/>',
    'refresh': '<path d="M19.5 12a7.5 7.5 0 1 1-2.3-5.4"/><path d="M19.6 4.2v3.9h-3.9"/>',
    'search':  '<circle cx="10.8" cy="10.8" r="6.3"/><path d="M15.6 15.6 20.5 20.5"/>',
    'moon':    '<path d="M20 14.2A8.2 8.2 0 0 1 9.8 4a8.2 8.2 0 1 0 10.2 10.2z"/>',
    'gear':    '<circle cx="12" cy="12" r="3.1"/><path d="M19.4 14.4a1.7 1.7 0 0 0 .34 1.87l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.7 1.7 0 0 0-1.87-.34 1.7 1.7 0 0 0-1.03 1.56V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.56 1.7 1.7 0 0 0-1.87.34l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.7 1.7 0 0 0 .34-1.87 1.7 1.7 0 0 0-1.56-1.03H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.56-1.1 1.7 1.7 0 0 0-.34-1.87l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.7 1.7 0 0 0 1.87.34H9a1.7 1.7 0 0 0 1-1.56V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1.03 1.56 1.7 1.7 0 0 0 1.87-.34l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.7 1.7 0 0 0-.34 1.87V9c.26.6.72 1.05 1.3 1.3H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1.1z"/>',
    'star':    '<path d="m12 3.6 2.6 5.3 5.9.85-4.25 4.15 1 5.85L12 17l-5.25 2.75 1-5.85L3.5 9.75l5.9-.85z"/>',
    'chev':    '<path d="m9.5 5.5 6.5 6.5-6.5 6.5"/>',
    'up':      '<path d="M12 19.5v-15"/><path d="m5.5 11 6.5-6.5 6.5 6.5"/>',
    'logout':  '<path d="M14.5 4.5h3A2.5 2.5 0 0 1 20 7v10a2.5 2.5 0 0 1-2.5 2.5h-3"/><path d="M9.5 16.5 4 12l5.5-4.5"/><path d="M4 12h10"/>',
    'lock':    '<rect x="5" y="10.5" width="14" height="9.5" rx="2.4"/><path d="M8.2 10.5V7.8a3.8 3.8 0 0 1 7.6 0v2.7"/>',
    'eye':     '<path d="M2.5 12S6 5.8 12 5.8 21.5 12 21.5 12 18 18.2 12 18.2 2.5 12 2.5 12z"/><circle cx="12" cy="12" r="2.9"/>',
    'bubble':  '<path d="M4 6.5A2.5 2.5 0 0 1 6.5 4h11A2.5 2.5 0 0 1 20 6.5v7a2.5 2.5 0 0 1-2.5 2.5H11l-4.2 3.4c-.5.4-1.3 0-1.3-.6V16A2.5 2.5 0 0 1 4 13.5z"/><path d="M8.5 8.5h7M8.5 11.8h4.5"/>',
}


def icon(name, size=22, sw=1.7, cls=''):
    return ('<svg class="ic %s" width="%d" height="%d" viewBox="0 0 24 24" fill="none" '
            'stroke="currentColor" stroke-width="%s" stroke-linecap="round" '
            'stroke-linejoin="round">%s</svg>') % (cls, size, size, sw, ICONS[name])


CSS = """
*{margin:0;padding:0;box-sizing:border-box}
:root{
  --bg:#E9E9ED; --card:#FFFFFF;
  --ink:#1C1C1E; --ink2:#6E6E73; --ink3:#A1A1A6;
  --sep:rgba(60,60,67,.11);
  --accent:#F0D35E; --red:#FF3B30;
  --r-card:28px;
}
html,body{background:#F4F4F6}
body{font-family:-apple-system,BlinkMacSystemFont,"SF Pro Text","PingFang SC","Microsoft YaHei",
  "Helvetica Neue",Arial,sans-serif;-webkit-font-smoothing:antialiased;color:var(--ink)}
.wrap{max-width:1440px;margin:0 auto;padding:52px 40px 60px}
.head{margin-bottom:34px}
.head .k{font-size:12px;font-weight:600;letter-spacing:1.8px;color:var(--ink3);margin-bottom:12px}
.head h1{font-size:30px;font-weight:700;letter-spacing:-.4px;margin-bottom:10px}
.head p{font-size:15px;line-height:1.7;color:var(--ink2);max-width:760px}
.row{display:flex;gap:34px;align-items:flex-start}
.cell{width:320px;flex:none}
.cap{margin:0 0 12px 4px;font-size:13px;color:var(--ink2)}
.cap b{font-size:14px;font-weight:600;color:var(--ink);margin-right:7px}
.pw{width:320px;height:693px;position:relative}
.phone{width:390px;height:844px;position:absolute;top:0;left:0;transform:scale(.8205);
  transform-origin:top left;background:#0B0B0C;border-radius:58px;padding:11px;
  box-shadow:0 0 0 1.5px #2A2A2C inset,0 30px 60px -22px rgba(0,0,0,.34)}
.screen{width:100%;height:100%;border-radius:47px;background:var(--bg);position:relative;
  overflow:hidden}

/* 状态栏 */
.status{position:absolute;top:0;left:0;right:0;height:54px;display:flex;align-items:center;
  justify-content:space-between;padding:0 30px;font-size:16px;font-weight:600;z-index:6;
  pointer-events:none}
.status .r{display:flex;align-items:center;gap:6px}
.isl{width:118px;height:35px;background:#0B0B0C;border-radius:20px;position:absolute;
  left:50%;top:11px;transform:translateX(-50%);z-index:7}

/* 滚动内容：padding 让内容真的伸到玻璃栏底下 */
.scroll{position:absolute;inset:0;overflow:hidden;padding:126px 20px 156px}
.scroll::-webkit-scrollbar{display:none}

/* 玻璃 */
.glass{background:rgba(255,255,255,.58);
  -webkit-backdrop-filter:blur(26px) saturate(190%);backdrop-filter:blur(26px) saturate(190%);
  box-shadow:0 0 0 .5px rgba(255,255,255,.7) inset,0 10px 30px -8px rgba(0,0,0,.10)}
.topbar{position:absolute;top:0;left:0;right:0;height:112px;padding:54px 18px 0;
  display:flex;justify-content:flex-end;align-items:center;gap:10px;z-index:5;
  background:rgba(233,233,237,.62);
  -webkit-backdrop-filter:blur(28px) saturate(190%);backdrop-filter:blur(28px) saturate(190%);
  box-shadow:0 .5px 0 rgba(60,60,67,.13)}
.tbtn{width:46px;height:46px;border-radius:50%;display:flex;align-items:center;
  justify-content:center;color:var(--ink);background:rgba(120,120,128,.13)}
.tabbar{position:absolute;left:16px;right:16px;bottom:26px;height:66px;border-radius:33px;
  display:flex;align-items:center;padding:0 8px;z-index:5}
.tab{flex:1;height:52px;border-radius:26px;display:flex;flex-direction:column;
  align-items:center;justify-content:center;gap:2px;font-size:11px;font-weight:500;
  color:var(--ink2)}
.tab.on{background:rgba(120,120,128,.14);color:var(--ink)}
.tab.on .ic{color:#B8901A}
.homebar{position:absolute;left:50%;bottom:8px;width:138px;height:5px;border-radius:3px;
  background:var(--ink);opacity:.9;transform:translateX(-50%);z-index:6}

/* 卡片与行 —— demo 语言：纯白、28 圆角、无阴影 */
.card{background:var(--card);border-radius:var(--r-card);overflow:hidden}
.sect{font-size:20px;font-weight:600;letter-spacing:-.2px;margin:26px 6px 10px}
.sect:first-child{margin-top:0}
.foot{font-size:13px;line-height:1.5;color:var(--ink2);margin:10px 6px 0}
.rw{display:flex;align-items:center;gap:14px;padding:17px 18px;min-height:64px;position:relative}
.rw+.rw::before{content:"";position:absolute;left:18px;right:0;top:0;height:.5px;background:var(--sep)}
.rw .tx{flex:1;min-width:0}
.rw .t{font-size:17px;font-weight:500;line-height:1.3;letter-spacing:-.2px;
  display:-webkit-box;-webkit-line-clamp:1;-webkit-box-orient:vertical;overflow:hidden}
.rw .s{font-size:14px;line-height:1.4;color:var(--ink2);margin-top:3px;
  display:-webkit-box;-webkit-line-clamp:1;-webkit-box-orient:vertical;overflow:hidden}
.rw .d{font-size:14px;color:var(--ink3);flex:none;display:flex;align-items:center;gap:7px;
  font-variant-numeric:tabular-nums}
.rw .ic{color:var(--ink3);flex:none}
.av{border-radius:50%;object-fit:cover;flex:none;background:#D8D8DC}

/* 聊天 */
.msg{display:flex;gap:10px;margin-bottom:18px;align-items:flex-end}
.msg.me{flex-direction:row-reverse}
.msg .av{width:36px;height:36px}
.msg .col{max-width:252px;display:flex;flex-direction:column}
.msg.me .col{align-items:flex-end}
.msg .nm{font-size:12px;color:var(--ink2);margin:0 0 5px 4px}
.bub{background:var(--card);border-radius:22px;padding:11px 15px;font-size:16px;
  line-height:1.42;letter-spacing:-.1px}
.msg.me .bub{background:var(--ink);color:#fff}
.msg .av{width:36px;height:36px}

/* 底部输入栏玻璃 */
.composer{position:absolute;left:16px;right:16px;bottom:104px;height:54px;border-radius:27px;
  display:flex;align-items:center;padding:0 7px 0 20px;z-index:5}
.composer .ph{flex:1;font-size:16px;color:var(--ink3)}
.composer .go{width:40px;height:40px;border-radius:50%;background:var(--accent);
  display:flex;align-items:center;justify-content:center;color:#1C1C1E}

/* 文章分类 */
.seg{display:flex;background:var(--card);border-radius:22px;padding:5px;margin-bottom:16px}
.seg span{flex:1;text-align:center;font-size:15px;font-weight:500;padding:9px 0;
  border-radius:17px;color:var(--ink2)}
.seg span.on{background:var(--ink);color:#fff}

/* 空状态 */
.empty{padding:150px 0 0;text-align:center}
.empty .ring{width:76px;height:76px;border-radius:50%;background:var(--card);margin:0 auto 20px;
  display:flex;align-items:center;justify-content:center;color:var(--ink3)}
.empty h3{font-size:21px;font-weight:600;letter-spacing:-.2px;margin-bottom:8px}
.empty p{font-size:15px;line-height:1.6;color:var(--ink2);max-width:230px;margin:0 auto}

/* 我的 */
.me{display:flex;align-items:center;gap:15px;padding:20px 18px}
.me .av{width:60px;height:60px}
.me .t{font-size:21px;font-weight:600;letter-spacing:-.2px}
.me .s{font-size:14px;color:var(--ink2);margin-top:3px}
.tog{width:50px;height:30px;border-radius:15px;background:var(--accent);position:relative;flex:none}
.tog::after{content:"";position:absolute;right:3px;top:3px;width:24px;height:24px;
  border-radius:50%;background:#fff;box-shadow:0 1px 3px rgba(0,0,0,.2)}
.pill{background:#EFEFF2;border-radius:9px;padding:5px 10px;font-size:14px;color:var(--ink2)}
.red{color:var(--red)}
.red .ic{color:var(--red)}
"""


def status():
    return ('<div class="status"><span>9:41</span><span class="r">'
            '<svg width="18" height="12" viewBox="0 0 18 12" fill="currentColor">'
            '<rect x="0" y="8" width="3" height="4" rx="1"/><rect x="4.5" y="5.5" width="3" height="6.5" rx="1"/>'
            '<rect x="9" y="3" width="3" height="9" rx="1"/><rect x="13.5" y="0" width="3" height="12" rx="1"/></svg>'
            '<svg width="27" height="13" viewBox="0 0 27 13" fill="none">'
            '<rect x=".7" y=".7" width="21.6" height="11.6" rx="3.6" stroke="currentColor" stroke-opacity=".4"/>'
            '<rect x="2.4" y="2.4" width="18.2" height="8.2" rx="2.2" fill="currentColor"/>'
            '<path d="M24 4.2v4.6a2.4 2.4 0 0 0 0-4.6z" fill="currentColor" fill-opacity=".45"/></svg>'
            '</span></div>')


def topbar(icons):
    return '<div class="topbar">%s</div>' % ''.join(
        '<div class="tbtn glass">%s</div>' % icon(i, 22, 1.8) for i in icons)


def tabbar(active):
    tabs = [('chat', '聊天室'), ('doc', '文章'), ('bell', '通知'), ('person', '我的')]
    out = []
    for key, label in tabs:
        out.append('<div class="tab%s">%s<span>%s</span></div>'
                   % (' on' if key == active else '', icon(key, 23, 1.8), label))
    return '<div class="tabbar glass">%s</div>' % ''.join(out)


def phone(inner, cap_title, cap_sub):
    return ('<div class="cell"><div class="cap"><b>%s</b>%s</div>'
            '<div class="pw"><div class="phone"><div class="screen">%s<div class="isl"></div>'
            '%s<div class="homebar"></div></div></div></div></div>'
            % (cap_title, cap_sub, status(), inner))


def avatar(key, size=36):
    return '<img class="av" src="assets/img/%s.jpg" width="%d" height="%d">' % (key, size, size)


# ---------------------------------------------------------------- 聊天室
def chat_body():
    msgs = [
        ('a4', '老周', '有人试过 Compose 的 graphicsLayer 录屏吗，想做聊天背景虚化', 0),
        ('a2', '阿泽', '试过，API 33 以上才有 RenderEffect，低版本得降级', 0),
        ('a3', '摸鱼小队长', '下午来拼单，差一杯免配送费，有人上车吗', 0),
        ('me', '', '给我来一杯冰美式', 1),
        ('a1', '晚风', 'Kotlin 2.4 的 K2 编译器终于不卡了，编译快了近一半', 0),
        ('a6', 'Nico', '那我把 CI 镜像也升一下', 0),
        ('a5', '阿泽', '玻璃那块呢，模糊出来没有', 0),
        ('a3', '摸鱼小队长', '之前那版没有，采样层是纯色，模糊完还是纯色', 0),
        ('me', '', '正在重做，把内容登记成采样源', 1),
        ('a1', '晚风', '改完记得发个包，我手机上装一下', 0),
    ]
    out = []
    for key, name, text, mine in msgs:
        if mine:
            out.append('<div class="msg me"><div class="col"><div class="bub">%s</div></div></div>' % text)
        else:
            out.append('<div class="msg">%s<div class="col"><div class="nm">%s</div>'
                       '<div class="bub">%s</div></div></div>' % (avatar(key), name, text))
    return ''.join(out)


def chat_screen():
    return (topbar(['users', 'refresh'])
            + '<div class="scroll" data-scroll="330">%s</div>' % chat_body()
            + '<div class="composer glass"><span class="ph">说点什么…</span>'
              '<div class="go">%s</div></div>' % icon('up', 20, 2.2)
            + tabbar('chat'))


# ---------------------------------------------------------------- 文章
ARTICLES = [
    ('a4', '老周', 'Gradle 9 + AGP 9 迁移清单',
     '内置 Kotlin 之后不能再单独 apply kotlin-android 插件，jvmTarget 会自动跟随 compileOptions。', '工具链', '77'),
    ('a5', '阿泽', '把 73MB 的 SF Symbols 裁到 0.75MB',
     '按源码里引用到的符号名生成 keep 列表，packager 只打包这些，其余全部不进 assets。', 'Android', '164'),
    ('a3', '摸鱼小队长', '摸鱼派客户端第一版开发日志',
     '登录、聊天室、文章三条主线先跑通，通知和我的只做骨架，等接口稳定再补。', '日志', '38'),
    ('a1', '晚风', '为什么我不再用 WebView 包壳',
     '滚动惯性、输入法避让、系统返回栈三件事，WebView 没有一件能做得像原生。', '随笔', '95'),
    ('a2', '林深见鹿', 'Glasmio 0.1.6 组件速查',
     '顶栏、分组列表、底部胶囊、消息气泡、底部弹层，五个组件覆盖了大部分页面。', 'Android', '52'),
    ('a6', 'Nico', '无线调试比数据线舒服太多',
     '配对一次之后端口会变，重新从无线调试页复制一次 IP 和端口就行。', '工具链', '21'),
]


def articles_body():
    rows = []
    for i, (av, name, title, prev, tag, cmt) in enumerate(ARTICLES):
        rows.append(
            '<div class="rw">%s<div class="tx"><div class="t">%s</div><div class="s">%s</div></div>'
            '<div class="d">%s</div></div>' % (avatar(av, 44), title, prev, cmt))
    return ('<div class="seg"><span class="on">最新</span><span>精华</span><span>问答</span>'
            '<span>长文</span></div>'
            '<div class="card">%s</div>'
            '<div class="foot">共 %d 篇 · 点击查看详情</div>' % (''.join(rows), len(ARTICLES)))


def articles_screen():
    return (topbar(['search', 'refresh'])
            + '<div class="scroll" data-scroll="300">%s</div>' % articles_body()
            + tabbar('doc'))


# ---------------------------------------------------------------- 通知
def notif_screen():
    return (topbar(['moon'])
            + '<div class="scroll"><div class="empty"><div class="ring">%s</div>'
              '<h3>还没有通知</h3><p>有人回复你的文章或私信你时，会出现在这里。</p></div></div>'
              % icon('bell', 32, 1.6)
            + tabbar('bell'))


# ---------------------------------------------------------------- 我的
def profile_screen():
    return (topbar(['moon'])
            + '<div class="scroll">'
              '<div class="card"><div class="me">%s<div><div class="t">未登录</div>'
              '<div class="s">登录后可以发言、收藏和同步数据</div></div></div>'
              '<div class="rw"><div class="ic">%s</div><div class="tx"><div class="t">登录摸鱼派</div></div>'
              '<div class="d">%s</div></div></div>'
              '<div class="foot">登录状态加密保存在本机，不会明文落盘。</div>'
              '<div class="sect">外观</div>'
              '<div class="card">'
              '<div class="rw"><div class="ic">%s</div><div class="tx"><div class="t">深色模式</div></div>'
              '<div class="tog"></div></div>'
              '<div class="rw"><div class="ic">%s</div><div class="tx"><div class="t">字号</div></div>'
              '<div class="d"><span class="pill">标准</span></div></div>'
              '</div>'
              '<div class="sect">关于</div>'
              '<div class="card">'
              '<div class="rw"><div class="ic">%s</div><div class="tx"><div class="t">版本</div></div>'
              '<div class="d">0.1.0</div></div>'
              '</div>'
              '</div>' % (avatar('a3', 60), icon('person', 22, 1.8), icon('chev', 16, 2.2),
                          icon('moon', 22, 1.8), icon('gear', 22, 1.8), icon('star', 22, 1.8))
            + tabbar('person'))


SCROLL_JS = """<script>
document.querySelectorAll('.scroll').forEach(function(el){
  var v = parseInt(el.getAttribute('data-scroll')||'0',10);
  if (v) el.scrollTop = v;
});
</script>"""

BODY = ('<div class="wrap"><div class="head">'
        '<div class="k">FISHPIX · 视觉重做</div>'
        '<h1>按 Glasmio demo 的语言重画</h1>'
        '<p>纯平冷灰底、纯白大圆角卡片、零阴影、17px 正文。'
        '顶栏和底栏是浮在内容之上的玻璃，内容滚到栏底会被真实模糊——'
        '你可以看每个屏幕顶部，文字和卡片边缘在玻璃后面化开了。</p></div>'
        '<div class="row">%s%s%s%s</div></div>' % (
            phone(chat_screen(), '聊天室', '主屏'),
            phone(articles_screen(), '文章', '列表'),
            phone(notif_screen(), '通知', '空状态'),
            phone(profile_screen(), '我的', '设置'),
        ))

HTML = ('<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8">'
        '<meta name="viewport" content="width=device-width,initial-scale=1">'
        '<title>fishpiX 视觉重做</title><style>%s</style></head><body>%s%s</body></html>'
        % (CSS, BODY, SCROLL_JS))

path = os.path.join(BASE, 'fishpiX-redesign.html')
io.open(path, 'w', encoding='utf-8', newline='').write(HTML)
print('written', path, len(HTML) // 1024, 'KB')
