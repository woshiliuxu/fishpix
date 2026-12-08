# -*- coding: utf-8 -*-
"""fishpiX 视觉重做 v3 —— 全部内容与字段来自《摸鱼派-api-v3-开发文档.json》。

设计依据：
1. 文章列表走「信息流式」而非气泡/阴影卡。三级层次：标题(19px/650/最深) →
   摘要(15px/中灰) → 元信息(13px/最浅)。靠字号、颜色、留白拉开层次，不靠边框底色。
2. 头像不作为列表项的引导元素（那是聊天布局），下沉到元信息行并缩到 22px。
3. 置顶文章(stick.active)作为列表上方唯一主位，字号更大。
4. 我的页面是「个人主页」不是设置页：cardBg 封面 + 头像 + 昵称(VIP 样式) +
   角色 + 简介 + 城市 + 积分/在线/签到三指标 + 签到卡 + 会员卡 + 勋章 + 内容入口。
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
    'gear':    '<circle cx="12" cy="12" r="3.1"/><path d="M12 2.8v2.4M12 18.8v2.4M4.6 4.6l1.7 1.7M17.7 17.7l1.7 1.7M2.8 12h2.4M18.8 12h2.4M4.6 19.4l1.7-1.7M17.7 6.3l1.7-1.7"/>',
    'star':    '<path d="m12 3.6 2.6 5.3 5.9.85-4.25 4.15 1 5.85L12 17l-5.25 2.75 1-5.85L3.5 9.75l5.9-.85z"/>',
    'chev':    '<path d="m9.5 5.5 6.5 6.5-6.5 6.5"/>',
    'up':      '<path d="M12 19.5v-15"/><path d="m5.5 11 6.5-6.5 6.5 6.5"/>',
    'eye':     '<path d="M2.5 12S6 5.8 12 5.8 21.5 12 21.5 12 18 18.2 12 18.2 2.5 12 2.5 12z"/><circle cx="12" cy="12" r="2.9"/>',
    'msg':     '<path d="M4 6.5A2.5 2.5 0 0 1 6.5 4h11A2.5 2.5 0 0 1 20 6.5v7a2.5 2.5 0 0 1-2.5 2.5H11l-4.2 3.4c-.5.4-1.3 0-1.3-.6V16A2.5 2.5 0 0 1 4 13.5z"/>',
    'pin':     '<path d="M8.5 3.5h7l-.8 5.2 2.8 2.6v1.7H6.5v-1.7l2.8-2.6z"/><path d="M12 13v7.5"/>',
    'check':   '<path d="m5 12.5 4.5 4.5L19 7.5"/>',
    'flame':   '<path d="M12 3.5c.6 3.2 4.2 4.4 4.2 8.4a4.2 4.2 0 0 1-8.4 0c0-1.6.7-2.6 1.5-3.4.2 1.5 1 2.3 1.8 2.4.2-2.6.3-5 .9-7.4z"/>',
    'coin':    '<circle cx="12" cy="12" r="8.2"/><path d="M12 7.5v9M9.6 9.8h3.6a1.7 1.7 0 0 1 0 3.4h-2.4"/>',
    'clock':   '<circle cx="12" cy="12" r="8.2"/><path d="M12 7.5V12l3 2"/>',
    'box':     '<path d="M4 8.2 12 4l8 4.2v7.6L12 20l-8-4.2z"/><path d="m4 8.2 8 4.3 8-4.3M12 12.5V20"/>',
    'book':    '<path d="M5 4.5h5.5A2.5 2.5 0 0 1 13 7v12a2 2 0 0 0-2-2H5z"/><path d="M19 4.5h-5.5A2.5 2.5 0 0 0 11 7v12a2 2 0 0 1 2-2h6z"/>',
    'draft':   '<path d="M6 19.5h4L19.5 10 14 4.5 4.5 14z"/><path d="m12.5 6 5.5 5.5"/>',
    'tag':     '<path d="M3.8 12.6V5.2a1.4 1.4 0 0 1 1.4-1.4h7.4l8 8a1.4 1.4 0 0 1 0 2l-7.4 7.4a1.4 1.4 0 0 1-2 0z"/><circle cx="7.6" cy="7.6" r="1.3"/>',
    'col':     '<rect x="4" y="4.5" width="16" height="15" rx="2.4"/><path d="M9 4.5v15M4 9.5h5"/>',
    'music':   '<path d="M9 17.5V6.2l10-2v11.3"/><circle cx="6.6" cy="17.5" r="2.4"/><circle cx="16.6" cy="15.5" r="2.4"/>',
    'gift':    '<rect x="3.8" y="9" width="16.4" height="4" rx="1.2"/><path d="M5.5 13v6.2h13V13M12 9v10.2"/><path d="M12 9C10.4 6.4 8.6 5 7.2 5.6 6 6.1 6.4 8 8 9zM12 9c1.6-2.6 3.4-4 4.8-3.4C18 6.1 17.6 8 16 9z"/>',
    'at':      '<circle cx="12" cy="12" r="3.4"/><path d="M15.4 8.6v4.9a2.4 2.4 0 0 0 4.8 0V12a8.2 8.2 0 1 0-3.2 6.5"/>',
    'heart':   '<path d="M12 19.5S4.5 15 4.5 9.6A3.9 3.9 0 0 1 12 7.6a3.9 3.9 0 0 1 7.5 2c0 5.4-7.5 9.9-7.5 9.9z"/>',
    'logout':  '<path d="M14.5 4.5h3A2.5 2.5 0 0 1 20 7v10a2.5 2.5 0 0 1-2.5 2.5h-3"/><path d="M9.5 16.5 4 12l5.5-4.5"/><path d="M4 12h10"/>',
    'loc':     '<path d="M12 21s6.5-5.6 6.5-10.4a6.5 6.5 0 0 0-13 0C5.5 15.4 12 21 12 21z"/><circle cx="12" cy="10.4" r="2.4"/>',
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
  --accent:#F0D35E; --accent-ink:#8A6A00; --red:#FF3B30; --green:#34C759;
  --r:24px;
}
html,body{background:#F4F4F6}
body{font-family:-apple-system,BlinkMacSystemFont,"SF Pro Text","PingFang SC","Microsoft YaHei",
  "Helvetica Neue",Arial,sans-serif;-webkit-font-smoothing:antialiased;color:var(--ink)}
.wrap{max-width:1460px;margin:0 auto;padding:50px 38px 56px}
.head{margin-bottom:30px}
.head .k{font-size:12px;font-weight:600;letter-spacing:1.8px;color:var(--ink3);margin-bottom:12px}
.head h1{font-size:30px;font-weight:700;letter-spacing:-.4px;margin-bottom:10px}
.head p{font-size:15px;line-height:1.72;color:var(--ink2);max-width:820px}
.head code{font-family:ui-monospace,Menlo,Consolas,monospace;font-size:13px;
  background:#E7E7EB;padding:1px 6px;border-radius:5px;color:#3A3A3C}
.row{display:flex;gap:32px;align-items:flex-start}
.cell{width:320px;flex:none}
.cap{margin:0 0 10px 4px}
.cap b{font-size:14px;font-weight:600;margin-right:7px}
.cap span{font-size:12.5px;color:var(--ink2)}
.cap em{display:block;font-style:normal;font-family:ui-monospace,Menlo,Consolas,monospace;
  font-size:11px;color:var(--ink3);margin-top:3px}
.pw{width:320px;height:693px;position:relative}
.phone{width:390px;height:844px;position:absolute;top:0;left:0;transform:scale(.8205);
  transform-origin:top left;background:#0B0B0C;border-radius:58px;padding:11px;
  box-shadow:0 0 0 1.5px #2A2A2C inset,0 30px 60px -22px rgba(0,0,0,.32)}
.screen{width:100%;height:100%;border-radius:47px;background:var(--bg);position:relative;overflow:hidden}
.status{position:absolute;top:0;left:0;right:0;height:54px;display:flex;align-items:center;
  justify-content:space-between;padding:0 30px;font-size:16px;font-weight:600;z-index:6;pointer-events:none}
.status .r{display:flex;align-items:center;gap:6px}
.isl{width:118px;height:35px;background:#0B0B0C;border-radius:20px;position:absolute;
  left:50%;top:11px;transform:translateX(-50%);z-index:7}
.scroll{position:absolute;inset:0;overflow:hidden;padding:126px 16px 156px}
.scroll::-webkit-scrollbar{display:none}
.topbar{position:absolute;top:0;left:0;right:0;height:112px;padding:54px 16px 0;
  display:flex;justify-content:flex-end;align-items:center;gap:10px;z-index:5;
  background:rgba(233,233,237,.6);
  -webkit-backdrop-filter:blur(28px) saturate(190%);backdrop-filter:blur(28px) saturate(190%);
  box-shadow:0 .5px 0 rgba(60,60,67,.13)}
.tbtn{width:46px;height:46px;border-radius:50%;display:flex;align-items:center;
  justify-content:center;background:rgba(120,120,128,.13)}
.glass{background:rgba(255,255,255,.58);
  -webkit-backdrop-filter:blur(26px) saturate(190%);backdrop-filter:blur(26px) saturate(190%);
  box-shadow:0 0 0 .5px rgba(255,255,255,.7) inset,0 10px 30px -8px rgba(0,0,0,.10)}
.tabbar{position:absolute;left:16px;right:16px;bottom:26px;height:66px;border-radius:33px;
  display:flex;align-items:center;padding:0 8px;z-index:5}
.tab{flex:1;height:52px;border-radius:26px;display:flex;flex-direction:column;
  align-items:center;justify-content:center;gap:2px;font-size:11px;font-weight:500;color:var(--ink2)}
.tab.on{background:rgba(120,120,128,.14);color:var(--ink)}
.tab.on .ic{color:#B8901A}
.homebar{position:absolute;left:50%;bottom:8px;width:138px;height:5px;border-radius:3px;
  background:var(--ink);opacity:.9;transform:translateX(-50%);z-index:6}
.card{background:var(--card);border-radius:var(--r);overflow:hidden}
.sect{font-size:13px;font-weight:600;letter-spacing:.3px;color:var(--ink2);margin:22px 8px 8px}
.foot{font-size:12.5px;line-height:1.5;color:var(--ink3);margin:8px 8px 0}
.av{border-radius:50%;object-fit:cover;flex:none;background:#D8D8DC}

/* ───────── 文章信息流：三级层次，不用气泡 ───────── */
.ac{background:var(--card);border-radius:20px;padding:16px 16px 13px;margin-bottom:11px}
.ac.pin{background:#fff;box-shadow:0 0 0 1.5px rgba(240,211,94,.55) inset}
.ac-badges{display:flex;gap:6px;margin-bottom:7px}
.bdg{display:inline-flex;align-items:center;gap:3px;font-size:11.5px;font-weight:600;
  padding:2px 7px;border-radius:6px;line-height:1.5}
.bdg.p{background:rgba(240,211,94,.26);color:var(--accent-ink)}
.bdg.g{background:rgba(52,199,89,.15);color:#1B7A34}
.bdg.n{background:#EFEFF2;color:var(--ink2)}
.ac-t{font-size:18px;font-weight:650;line-height:1.36;letter-spacing:-.3px;color:var(--ink);
  display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.ac.pin .ac-t{font-size:20px}
.ac-p{font-size:14.5px;line-height:1.5;color:var(--ink2);margin-top:6px;
  display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.ac-tags{display:flex;flex-wrap:wrap;gap:6px;margin-top:10px}
.tg{font-size:12px;color:var(--ink2);background:#F1F1F4;border-radius:7px;padding:3px 8px}
.ac-m{display:flex;align-items:center;gap:5px;margin-top:12px;
  font-size:12.5px;color:var(--ink3);font-variant-numeric:tabular-nums}
.ac-m .av{width:22px;height:22px}
.ac-m .nm{color:var(--ink2);font-weight:500}
.ac-m .sp{flex:1}
.ac-m .n{display:flex;align-items:center;gap:3px}
.ac-m .ic{color:var(--ink3)}
.seg{display:flex;background:rgba(120,120,128,.11);border-radius:13px;padding:3px;margin-bottom:14px}
.seg span{flex:1;text-align:center;font-size:13.5px;font-weight:500;padding:7px 0;
  border-radius:10px;color:var(--ink2)}
.seg span.on{background:var(--card);color:var(--ink);box-shadow:0 1px 3px rgba(0,0,0,.08)}

/* ───────── 聊天：真实字段（medals / tail / reactions / card） ───────── */
.msg{display:flex;gap:10px;margin-bottom:20px;align-items:flex-start}
.msg.me{flex-direction:row-reverse}
.msg>.av{width:38px;height:38px}
.msg .col{max-width:258px;display:flex;flex-direction:column;align-items:flex-start}
.msg.me .col{align-items:flex-end}
.msg .hd{display:flex;align-items:center;gap:5px;margin:0 0 5px 2px;flex-wrap:wrap}
.msg .hd .nm{font-size:12.5px;color:var(--ink2);font-weight:500}
.mdl{font-size:10.5px;font-weight:600;padding:1px 6px;border-radius:5px;
  background:rgba(240,211,94,.24);color:var(--accent-ink);line-height:1.55}
.mdl.r{background:rgba(255,59,48,.12);color:#C0281F}
.mdl.b{background:rgba(0,122,255,.12);color:#0A62C4}
.bub{background:var(--card);border-radius:20px;padding:10px 14px;font-size:15.5px;
  line-height:1.45;letter-spacing:-.1px}
.msg.me .bub{background:var(--ink);color:#fff}
.tail{font-size:11.5px;color:var(--ink3);margin:5px 0 0 4px}
.rx{display:flex;gap:5px;margin-top:6px}
.rx span{display:inline-flex;align-items:center;gap:3px;font-size:11.5px;color:var(--ink2);
  background:rgba(120,120,128,.11);border-radius:11px;padding:2px 8px}
.rx span.on{background:rgba(240,211,94,.26);color:var(--accent-ink)}
.rx .ic{width:13px;height:13px}
/* 红包卡 */
.rp{width:232px;border-radius:18px;overflow:hidden;color:#fff;
  background:linear-gradient(150deg,#E8503A,#C9301F)}
.rp .t{padding:14px 15px 12px;display:flex;gap:11px;align-items:center}
.rp .t .ic{width:30px;height:30px;flex:none}
.rp .t b{display:block;font-size:15.5px;font-weight:600}
.rp .t i{display:block;font-style:normal;font-size:12px;opacity:.82;margin-top:2px}
.rp .b{background:rgba(0,0,0,.18);padding:7px 15px;font-size:11.5px;opacity:.92}
/* 音乐卡 */
.mu{width:232px;background:var(--card);border-radius:18px;padding:11px;display:flex;gap:11px;align-items:center}
.mu img{width:46px;height:46px;border-radius:10px;object-fit:cover;flex:none}
.mu b{display:block;font-size:14.5px;font-weight:600;line-height:1.3}
.mu i{display:block;font-style:normal;font-size:12px;color:var(--ink3);margin-top:3px}
.composer{position:absolute;left:16px;right:16px;bottom:104px;height:54px;border-radius:27px;
  display:flex;align-items:center;padding:0 7px 0 20px;z-index:5}
.composer .ph{flex:1;font-size:16px;color:var(--ink3)}
.composer .go{width:40px;height:40px;border-radius:50%;background:var(--accent);
  display:flex;align-items:center;justify-content:center;color:#1C1C1E}

/* ───────── 通知 ───────── */
.nt{display:flex;gap:12px;padding:14px 16px;position:relative;align-items:flex-start}
.nt+.nt::before{content:"";position:absolute;left:56px;right:0;top:0;height:.5px;background:var(--sep)}
.nt .av{width:36px;height:36px}
.nt .tx{flex:1;min-width:0}
.nt .t{font-size:15px;line-height:1.4;font-weight:500}
.nt.un .t{font-weight:650}
.nt .d{font-size:13.5px;line-height:1.45;color:var(--ink2);margin-top:3px;
  display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
.nt .q{font-size:12.5px;color:var(--ink3);margin-top:5px;display:flex;align-items:center;gap:4px}
.nt .q .ic{width:13px;height:13px}
.nt .dot{width:8px;height:8px;border-radius:50%;background:var(--accent);flex:none;margin-top:6px}

/* ───────── 我的：个人主页 ───────── */
.hero{background:var(--card);border-radius:var(--r);overflow:hidden}
.hero .cover{height:92px;background-size:cover;background-position:center}
.hero .bd{padding:0 18px 16px}
.hero .av{width:76px;height:76px;margin-top:-38px;border:4px solid var(--card);position:relative}
.hero .nm{font-size:23px;font-weight:700;letter-spacing:-.4px;margin-top:10px;display:flex;
  align-items:center;gap:7px;flex-wrap:wrap}
.hero .nm .vip{font-size:11px;font-weight:700;padding:2px 7px;border-radius:6px;
  background:var(--ink);color:var(--accent);letter-spacing:.4px}
.hero .un{font-size:13.5px;color:var(--ink3);margin-top:2px}
.hero .ro{display:flex;gap:6px;margin-top:9px;flex-wrap:wrap}
.hero .ro span{font-size:12px;font-weight:500;color:var(--ink2);background:#F1F1F4;
  border-radius:7px;padding:3px 8px}
.hero .intro{font-size:14.5px;line-height:1.55;color:var(--ink2);margin-top:11px}
.hero .meta{display:flex;gap:14px;margin-top:10px;font-size:12.5px;color:var(--ink3)}
.hero .meta span{display:flex;align-items:center;gap:4px}
.hero .meta .ic{width:13px;height:13px}
.stats{display:flex;background:var(--card);border-radius:var(--r);margin-top:11px;padding:15px 0}
.stats div{flex:1;text-align:center;position:relative}
.stats div+div::before{content:"";position:absolute;left:0;top:4px;bottom:4px;width:.5px;background:var(--sep)}
.stats b{display:block;font-size:21px;font-weight:700;letter-spacing:-.4px;
  font-variant-numeric:tabular-nums}
.stats i{display:block;font-style:normal;font-size:12px;color:var(--ink3);margin-top:3px}
.ck{background:var(--card);border-radius:var(--r);padding:15px 16px;margin-top:11px}
.ck .r1{display:flex;align-items:center;gap:9px}
.ck .r1 b{font-size:15.5px;font-weight:600}
.ck .r1 .sp{flex:1}
.ck .btn{font-size:13px;font-weight:600;padding:6px 13px;border-radius:14px;
  background:var(--accent);color:#1C1C1E}
.ck .btn.done{background:#F1F1F4;color:var(--ink2)}
.ck .bar{height:6px;border-radius:3px;background:#EFEFF2;margin-top:13px;overflow:hidden}
.ck .bar i{display:block;height:100%;border-radius:3px;background:var(--ink)}
.ck .r2{display:flex;justify-content:space-between;font-size:12.5px;color:var(--ink3);margin-top:8px}
.vipc{background:var(--ink);border-radius:var(--r);padding:16px;color:#fff;margin-top:11px}
.vipc .r1{display:flex;align-items:center;gap:8px}
.vipc .r1 b{font-size:15.5px;font-weight:600}
.vipc .r1 .lv{font-size:11px;font-weight:700;padding:2px 7px;border-radius:6px;
  background:var(--accent);color:#1C1C1E}
.vipc .r2{font-size:12.5px;opacity:.62;margin-top:7px}
.vipc .cfg{display:flex;gap:6px;margin-top:11px;flex-wrap:wrap}
.vipc .cfg span{font-size:11.5px;padding:3px 8px;border-radius:7px;background:rgba(255,255,255,.13)}
.mdls{display:flex;flex-wrap:wrap;gap:7px;background:var(--card);border-radius:var(--r);padding:14px 16px}
.mdls span{font-size:12.5px;font-weight:500;padding:5px 10px;border-radius:9px;
  background:#F1F1F4;color:var(--ink)}
.mdls span.s{background:rgba(240,211,94,.24);color:var(--accent-ink)}
.rw{display:flex;align-items:center;gap:12px;padding:14px 16px;min-height:52px;position:relative}
.rw+.rw::before{content:"";position:absolute;left:48px;right:0;top:0;height:.5px;background:var(--sep)}
.rw .ic{color:var(--ink2);flex:none}
.rw .t{flex:1;font-size:16px;letter-spacing:-.15px}
.rw .d{font-size:14px;color:var(--ink3);display:flex;align-items:center;gap:5px}
.rw .d .ic{color:var(--ink3);width:15px;height:15px}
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
        '<div class="tbtn">%s</div>' % icon(i, 22, 1.8) for i in icons)


def tabbar(active):
    tabs = [('chat', '聊天室'), ('doc', '文章'), ('bell', '通知'), ('person', '我的')]
    return '<div class="tabbar glass">%s</div>' % ''.join(
        '<div class="tab%s">%s<span>%s</span></div>'
        % (' on' if k == active else '', icon(k, 23, 1.8), lb) for k, lb in tabs)


def phone(inner, title, sub, api):
    return ('<div class="cell"><div class="cap"><b>%s</b><span>%s</span><em>%s</em></div>'
            '<div class="pw"><div class="phone"><div class="screen">%s<div class="isl"></div>'
            '%s<div class="homebar"></div></div></div></div></div>'
            % (title, sub, api, status(), inner))


def av(key, size=22, cls='av'):
    return '<img class="%s" src="assets/img/%s.jpg" width="%d" height="%d">' % (cls, key, size, size)


# ══════════════════════════════════════════════ 文章
# 字段：title / preview / tags / anonymous / perfect / author{userNickname,userAvatarURL}
#       / createdAt / commentCount / viewCount / stick{active,permanent}
ARTICLES = [
    dict(pin=True, perfect=False, anon=False, av='a4', nm='老周',
         title='Gradle 9 + AGP 9 迁移清单：内置 Kotlin 之后这些配置都不能写了',
         prev='不能再单独 apply kotlin-android 插件，jvmTarget 会自动跟随 compileOptions；'
              'kotlinOptions 块整个被移除，写了直接报错。',
         tags=['工具链', 'Android'], time='2 小时前', view='1.2k', cmt=77),
    dict(pin=False, perfect=True, anon=False, av='a5', nm='阿泽',
         title='把 73MB 的 SF Symbols 裁到 0.75MB：按引用生成 keep 列表',
         prev='catalog packager 会扫源码里出现过的符号名，只打包这些，其余全部不进 assets。',
         tags=['Android', '包体积'], time='5 小时前', view='3.4k', cmt=164),
    dict(pin=False, perfect=False, anon=False, av='a3', nm='摸鱼小队长',
         title='摸鱼派客户端第一版开发日志',
         prev='登录、聊天室、文章三条主线先跑通，通知和我的只做骨架，等接口稳定再补。',
         tags=['日志'], time='昨天', view='862', cmt=38),
    dict(pin=False, perfect=False, anon=True, av=None, nm='匿名用户',
         title='为什么我不再用 WebView 包壳做客户端',
         prev='滚动惯性、输入法避让、系统返回栈三件事，WebView 没有一件能做得像原生。',
         tags=['随笔'], time='昨天', view='2.1k', cmt=95),
    dict(pin=False, perfect=True, anon=False, av='a2', nm='林深见鹿',
         title='Glasmio 0.1.6 组件速查：顶栏 / 分组列表 / 底部胶囊 / 消息气泡',
         prev='五个组件覆盖了大部分页面，玻璃要看得见必须把内容登记成 backdrop 采样源。',
         tags=['Android', 'Glasmio'], time='2 天前', view='1.5k', cmt=52),
    dict(pin=False, perfect=False, anon=False, av='a6', nm='Nico',
         title='无线调试比数据线舒服太多',
         prev='配对一次之后端口会变，重新从无线调试页复制一次 IP 和端口就行。',
         tags=['工具链'], time='3 天前', view='640', cmt=21),
]


def articles_body():
    out = ['<div class="seg"><span class="on">最新</span><span>长篇</span>'
           '<span>问答</span><span>优选</span></div>']
    for a in ARTICLES:
        badges = []
        if a['pin']:
            badges.append('<span class="bdg p">%s置顶</span>' % icon('pin', 11, 2.2))
        if a['perfect']:
            badges.append('<span class="bdg g">%s优选</span>' % icon('star', 11, 2.2))
        if a['anon']:
            badges.append('<span class="bdg n">匿名</span>')
        bd = '<div class="ac-badges">%s</div>' % ''.join(badges) if badges else ''
        tags = ''.join('<span class="tg">%s</span>' % t for t in a['tags'])
        face = ('<div class="av" style="width:22px;height:22px"></div>' if a['anon']
                else av(a['av'], 22))
        out.append(
            '<div class="ac%s">%s<div class="ac-t">%s</div><div class="ac-p">%s</div>'
            '<div class="ac-tags">%s</div>'
            '<div class="ac-m">%s<span class="nm">%s</span><span>·</span><span>%s</span>'
            '<span class="sp"></span>'
            '<span class="n">%s%s</span><span class="n">%s%s</span></div></div>'
            % (' pin' if a['pin'] else '', bd, a['title'], a['prev'], tags,
               face, a['nm'], a['time'],
               icon('eye', 14, 1.8), a['view'], icon('msg', 14, 1.8), a['cmt']))
    out.append('<div class="foot">共 6 篇 · 第 1 / 128 页</div>')
    return ''.join(out)


def articles_screen():
    return (topbar(['search', 'refresh'])
            + '<div class="scroll" data-scroll="58">%s</div>' % articles_body()
            + tabbar('doc'))


# ══════════════════════════════════════════════ 聊天
# 字段：type / content / author / medals / tail / reactions / card / client
def chat_body():
    out = []
    out.append(
        '<div class="msg">%s<div class="col"><div class="hd"><span class="nm">老周</span>'
        '<span class="mdl">年度勋章</span></div>'
        '<div class="bub">有人试过 Compose 的 graphicsLayer 录屏吗，想做聊天背景虚化</div>'
        '<div class="tail">来自 Web/PC网页端</div></div></div>' % av('a4', 38))
    out.append(
        '<div class="msg">%s<div class="col"><div class="hd"><span class="nm">阿泽</span>'
        '<span class="mdl b">Android 专家</span></div>'
        '<div class="bub">试过，API 33 以上才有 RenderEffect，低版本得降级</div>'
        '<div class="rx"><span class="on">%s12</span><span>%s3</span></div></div></div>'
        % (av('a5', 38), icon('heart', 13, 2), icon('up', 13, 2)))
    # 红包卡：card.type=random / message / money / count / got
    out.append(
        '<div class="msg">%s<div class="col"><div class="hd"><span class="nm">摸鱼小队长</span></div>'
        '<div class="rp"><div class="t">%s<div><b>一起摸鱼</b><i>摸鱼派红包 · 随机</i></div></div>'
        '<div class="b">已领取 2 / 10 份</div></div></div></div>'
        % (av('a3', 38), icon('gift', 30, 1.7)))
    out.append(
        '<div class="msg me"><div class="col"><div class="bub">给我来一杯冰美式</div>'
        '<div class="tail">今天也来摸鱼 🐟</div></div></div>')
    # 音乐卡：card.title / coverURL / from
    out.append(
        '<div class="msg">%s<div class="col"><div class="hd"><span class="nm">晚风</span></div>'
        '<div class="mu"><img src="assets/img/c2.jpg"><div><b>晴天</b><i>网易云音乐</i></div></div>'
        '</div></div>' % av('a1', 38))
    out.append(
        '<div class="msg">%s<div class="col"><div class="hd"><span class="nm">Nico</span></div>'
        '<div class="bub">那我把 CI 镜像也升一下</div></div></div>' % av('a6', 38))
    out.append(
        '<div class="msg">%s<div class="col"><div class="hd"><span class="nm">阿泽</span>'
        '<span class="mdl b">Android 专家</span></div>'
        '<div class="bub">玻璃那块呢，模糊出来没有</div></div></div>' % av('a5', 38))
    out.append(
        '<div class="msg">%s<div class="col"><div class="hd"><span class="nm">摸鱼小队长</span>'
        '<span class="mdl r">纪律委员</span></div>'
        '<div class="bub">之前那版没有，采样层是纯色，模糊完还是纯色</div></div></div>'
        % av('a3', 38))
    out.append(
        '<div class="msg me"><div class="col"><div class="bub">正在重做，把内容登记成采样源</div>'
        '</div></div>')
    return ''.join(out)


def chat_screen():
    return (topbar(['users', 'refresh'])
            + '<div class="scroll" data-scroll="330">%s</div>' % chat_body()
            + '<div class="composer glass"><span class="ph">说点什么…</span>'
              '<div class="go">%s</div></div>' % icon('up', 20, 2.2)
            + tabbar('chat'))


# ══════════════════════════════════════════════ 通知
# 字段：category / title / hasRead / createdAt / description / actor / article
NOTIFS = [
    dict(un=True, av='a5', nm='阿泽', title='阿泽 回复了你的评论',
         desc='「不能再单独 apply kotlin-android 插件，jvmTarget 会自动跟随」',
         art='Gradle 9 + AGP 9 迁移清单', time='12 分钟前'),
    dict(un=True, av='a1', nm='晚风', title='晚风 在文章中提到了你',
         desc='「@摸鱼小队长 这个思路对吗？」',
         art='把 73MB 的 SF Symbols 裁到 0.75MB', time='1 小时前'),
    dict(un=False, av='a6', nm='Nico', title='Nico 关注了你',
         desc='现在可以互相看到对方的公开动态', art=None, time='3 小时前'),
    dict(un=False, av=None, nm='', title='积分变动 +120',
         desc='文章「摸鱼派客户端第一版开发日志」获得打赏',
         art=None, time='昨天'),
    dict(un=False, av=None, nm='', title='系统公告：聊天室新增红包与音乐卡片',
         desc='现在可以在聊天室发送红包、天气和音乐卡片了', art=None, time='2 天前'),
]


def notif_body():
    out = ['<div class="seg"><span class="on">全部</span><span>回复</span>'
           '<span>提及</span><span>关注</span><span>系统</span></div>',
           '<div class="card">']
    for n in NOTIFS:
        face = av(n['av'], 36) if n['av'] else (
            '<div class="av" style="width:36px;height:36px;display:flex;align-items:center;'
            'justify-content:center;color:#A1A1A6">%s</div>' % icon('bell', 18, 1.8))
        art = ('<div class="q">%s%s</div>' % (icon('doc', 13, 1.9), n['art'])) if n['art'] else ''
        out.append('<div class="nt%s">%s<div class="tx"><div class="t">%s</div>'
                   '<div class="d">%s</div>%s<div class="q">%s</div></div>%s</div>'
                   % (' un' if n['un'] else '', face, n['title'], n['desc'], art,
                      n['time'], '<span class="dot"></span>' if n['un'] else ''))
    out.append('</div><div class="foot">共 5 条 · 2 条未读</div>')
    return ''.join(out)


def notif_screen():
    return (topbar(['moon'])
            + '<div class="scroll">%s</div>' % notif_body()
            + tabbar('bell'))


# ══════════════════════════════════════════════ 我的
# 字段：userNickname / userName / userAvatarURL / userIntro / userRole / userNo
#       / userCity / userPoint / onlineMinute / cardBg
#       + membership{active,levelCode,expiresAt,config} + checkin{checkedIn,liveness,threshold,streak}
#       + medals[{name,type,displayed}]
def profile_body():
    out = []
    out.append(
        '<div class="hero"><div class="cover" style="background-image:url(assets/img/c3.jpg)"></div>'
        '<div class="bd">%s'
        '<div class="nm">摸鱼小队长<span class="vip">VIP</span></div>'
        '<div class="un">@moyu_captain · No.1024</div>'
        '<div class="ro"><span>摸鱼派管理员</span><span>Android 专家</span><span>年度勋章</span></div>'
        '<div class="intro">写代码是为了更好地摸鱼。长期折腾 Android 与编译器，偶尔写点社区客户端。</div>'
        '<div class="meta"><span>%s北京</span><span>%s累计在线 1,284 小时</span></div>'
        '</div></div>' % (av('a3', 76), icon('loc', 13, 1.9), icon('clock', 13, 1.9)))
    out.append(
        '<div class="stats"><div><b>12,480</b><i>积分</i></div>'
        '<div><b>128</b><i>文章</i></div><div><b>1.2k</b><i>粉丝</i></div></div>')
    out.append(
        '<div class="ck"><div class="r1">%s<b>连续签到 23 天</b><span class="sp"></span>'
        '<span class="btn done">今日已签</span></div>'
        '<div class="bar"><i style="width:68%%"></i></div>'
        '<div class="r2"><span>活跃度 68%%</span><span>满 100%% 自动签到</span></div></div>'
        % icon('flame', 18, 1.8))
    out.append(
        '<div class="vipc"><div class="r1">%s<b>摸鱼派会员</b><span class="lv">VIP</span></div>'
        '<div class="r2">2027-03-18 到期 · 永久有效</div>'
        '<div class="cfg"><span>昵称加粗</span><span>自动签到</span>'
        '<span>勋章权益</span><span>签到卡 ×3</span></div></div>' % icon('star', 18, 1.8))
    out.append('<div class="sect">勋章</div>')
    out.append('<div class="mdls"><span class="s">年度勋章</span><span>摸鱼派粉丝</span>'
               '<span>Android 专家</span><span>签到百日</span><span>开源贡献</span></div>')
    out.append('<div class="sect">我的内容</div>')
    out.append('<div class="card">')
    for ic, label, val in [('star', '收藏', '36'), ('book', '订阅', '12'),
                           ('draft', '草稿', '3'), ('col', '专栏', '2'),
                           ('users', '关注的人', '48'), ('tag', '关注的标签', '17'),
                           ('box', '背包', ''), ('coin', '积分流水', '')]:
        out.append('<div class="rw">%s<span class="t">%s</span>'
                   '<span class="d">%s%s</span></div>'
                   % (icon(ic, 20, 1.8), label, val, icon('chev', 15, 2.2)))
    out.append('</div>')
    out.append('<div class="sect">设置</div>')
    out.append('<div class="card">')
    for ic, label in [('person', '个人资料'), ('gear', '功能与隐私'), ('moon', '深色模式')]:
        out.append('<div class="rw">%s<span class="t">%s</span>'
                   '<span class="d">%s</span></div>' % (icon(ic, 20, 1.8), label, icon('chev', 15, 2.2)))
    out.append('<div class="rw" style="justify-content:center"><span class="t" '
               'style="flex:none;color:#FF3B30;font-weight:500">退出登录</span></div>')
    out.append('</div>')
    return ''.join(out)


def profile_screen():
    return (topbar(['moon', 'gear'])
            + '<div class="scroll" data-scroll="0">%s</div>' % profile_body()
            + tabbar('person'))


SCROLL_JS = """<script>
document.querySelectorAll('.scroll').forEach(function(el){
  var v = parseInt(el.getAttribute('data-scroll')||'0',10);
  if (v) el.scrollTop = v;
});
</script>"""

BODY = ('<div class="wrap"><div class="head">'
        '<div class="k">FISHPIX · 视觉重做 v3 · 按接口字段设计</div>'
        '<h1>内容与字段全部来自 API 文档</h1>'
        '<p>文章列表改成<b>信息流式</b>：不再给每篇套气泡形白卡，头像从引导位移到元信息行。'
        '三级层次靠字号、颜色、留白拉开——标题 18px/650 最深，摘要 14.5px 中灰，'
        '作者时间浏览量 12.5px 最浅。<code>stick.active</code> 的置顶文章作为列表上方唯一主位。'
        '「我的」改成个人主页：<code>cardBg</code> 封面、<code>userRole</code> 角色、'
        '<code>userIntro</code> 简介、<code>userPoint</code>/<code>onlineMinute</code>、'
        '<code>checkin</code> 签到卡、<code>membership</code> 会员卡、<code>medals</code> 勋章。'
        '聊天按真实字段画出 <code>medals</code>、<code>tail</code> 小尾巴、<code>reactions</code> 表态，'
        '以及 <code>card</code> 的红包卡和音乐卡。</p></div>'
        '<div class="row">%s%s%s%s</div></div>' % (
            phone(chat_screen(), '聊天室', '消息 / 勋章 / 小尾巴 / 表态 / 卡片',
                  'GET /api/v3/chat/messages'),
            phone(articles_screen(), '文章', '信息流 · 三级层次 · 置顶主位',
                  'GET /api/v3/articles'),
            phone(notif_screen(), '通知', '分类筛选 / 未读点 / 关联文章',
                  'GET /api/v3/me/notifications'),
            phone(profile_screen(), '我的', '个人主页 · 封面 / 指标 / 签到 / 会员 / 勋章',
                  'GET /api/v3/me · /me/membership · /me/checkin · /me/medals'),
        ))

HTML = ('<!DOCTYPE html><html lang="zh-CN"><head><meta charset="utf-8">'
        '<meta name="viewport" content="width=device-width,initial-scale=1">'
        '<title>fishpiX 视觉重做 v3</title><style>%s</style></head><body>%s%s</body></html>'
        % (CSS, BODY, SCROLL_JS))

path = os.path.join(BASE, 'fishpiX-v3.html')
io.open(path, 'w', encoding='utf-8', newline='').write(HTML)
print('written', path, len(HTML) // 1024, 'KB')
