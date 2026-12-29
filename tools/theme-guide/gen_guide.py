"""Builds docs/themes/huong-dan.html (theme guide) from guide_template.html + the theme files.

The colour previews are read from docs/themes/co-san/*/theme.json and docs/themes/theme-mau/,
so run this again whenever a built-in theme changes (after regenerating co-san, see
BuiltInThemesExportTest) or the sample theme changes:

    python tools/theme-guide/gen_guide.py

Text of the guide: edit guide_template.html (and keep docs/themes/README.md in step).
"""
import html, json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = sys.argv[1] if len(sys.argv) > 1 else os.path.join(HERE, '..', '..')
T = os.path.join(ROOT, 'docs', 'themes')
ORDER = ["dark", "light", "sunrise", "sunset", "spring", "summer", "autumn", "winter", "vietnamese-tet", "dong-ho", "diamond-cave", "kp-demon-hunters"]


def load(path):
    with open(path, encoding='utf-8') as f:
        return json.load(f)


def css_color(c):
    c = c.lstrip('#')
    if len(c) == 8:
        a = int(c[:2], 16) / 255
        return f'rgba({int(c[2:4],16)},{int(c[4:6],16)},{int(c[6:8],16)},{a:.2f})'
    return '#' + c


def colors(v):
    """Colours of a variant; format 2 keeps the background colour in its own block."""
    return {k: css_color(x) for k, x in {**v['colors'], 'background': v['background']['color']}.items()}


def tile(t):
    return f'linear-gradient(90deg,{css_color(t[0])},{css_color(t[-1])})'


def mock(v, label, hero_img=None):
    c = colors(v)
    tiles = v['homeTiles']
    grad = v.get('heroGradient', ['#1D2A5C', '#6B3A7A', '#D9774A'])
    hero_bg = f"url('{hero_img}') center/cover" if hero_img else 'linear-gradient(180deg,' + ','.join(css_color(g) for g in grad) + ')'
    tiles_html = ''.join(f'<i style="background:{tile(tiles[k])}"></i>' for k in ['allMedia', 'video', 'audio', 'favorites', 'playlists', 'stats'])
    return f'''<div class="mock" style="background:{c['background']};color:{c['text']};border-color:{c['border']}">
  <div class="m-hero" style="background:{hero_bg}"></div>
  <div class="m-tiles">{tiles_html}</div>
  <div class="m-card" style="background:{c['surface']};border-color:{c['border']}">
    <div class="m-row"><span class="m-play" style="color:{c['active']}">▶ Bài đang phát</span><span style="color:{c['favorite']}">♥</span></div>
    <div class="m-row"><span>Bài khác</span><span style="color:{c['textSecondary']}">03:45</span></div>
    <div class="m-bar" style="background:{c['border']}"><b style="background:{c['primary']}"></b></div>
    <div class="m-btns"><span style="background:{c['primary']};color:{c['onPrimary']}">Đang dùng</span><span style="background:{c['surfaceHigh']};color:{c['text']}">Áp dụng</span></div>
  </div>
  <div class="m-label" style="color:{c['textSecondary']}">{label}</div>
</div>'''


def gallery():
    out = []
    for i in ORDER:
        s = load(os.path.join(T, 'co-san', i, 'theme.json'))
        mocks = []
        if 'dark' in s:
            mocks.append(mock(s['dark'], 'Tối'))
        if 'light' in s:
            mocks.append(mock(s['light'], 'Sáng'))
        out.append(f'''<figure class="theme"><div class="mocks">{''.join(mocks)}</div>
<figcaption><b>{html.escape(s['name_vi'])}</b> <code>{i}</code> · <a href="co-san/{i}.zip">{i}.zip</a> · <a href="co-san/{i}/theme.json">theme.json</a></figcaption></figure>''')
    s = load(os.path.join(T, 'theme-mau', 'theme.json'))
    out.append(f'''<figure class="theme"><div class="mocks">{mock(s['dark'], 'Tối', 'theme-mau/hero.jpg')}{mock(s['light'], 'Sáng', 'theme-mau/hero.jpg')}</div>
<figcaption><b>{html.escape(s['name_vi'])}</b> (theme mẫu, có ảnh) <code>{s['id']}</code> · <a href="theme-mau.zip">theme-mau.zip</a> · <a href="theme-mau/theme.json">theme.json</a></figcaption></figure>''')
    return '\n'.join(out)


def role_map():
    """A labelled mock of the song-list screen in the sample theme's dark colours."""
    v = load(os.path.join(T, 'theme-mau', 'theme.json'))['dark']
    c = colors(v)
    return f'''<div class="screen" style="background:{c['background']};color:{c['text']}">
  <div class="s-tabs">
    <span class="tag" style="background:{c['primary']};color:{c['onPrimary']}">Tất cả <em>primary · onPrimary</em></span>
    <span class="tag" style="background:{c['surfaceHigh']}">Audio <em>surfaceHigh</em></span>
    <span class="tag" style="background:{c['surfaceHigh']}">Video</span>
    <span class="tag search" style="background:{c['surface']};border-color:{c['active']}">Tìm kiếm… <em>active (viền)</em></span>
  </div>
  <div class="s-list" style="background:{c['surface']};border-color:{c['border']}">
    <div class="s-item"><span style="color:{c['active']}">▶ Bài đang phát <em>active</em></span><span style="color:{c['favorite']}">♥ <em>favorite</em></span></div>
    <div class="s-item" style="border-color:{c['border']}"><span>Tên bài <em>text</em></span><span style="color:{c['textSecondary']}">04:12 <em>textSecondary</em></span></div>
    <div class="s-item" style="border-color:{c['border']}"><span><b style="color:{c['folder']}">■</b> Thư mục <em>folder</em></span><span style="color:{c['textSecondary']}">đường kẻ <em>border</em></span></div>
    <div class="s-cap"><em>surface (khung danh sách)</em></div>
  </div>
  <div class="s-mini" style="background:{c['surface']};border-color:{c['border']}">
    <span>❚❚</span><div class="m-bar wide" style="background:{c['border']}"><b style="background:{c['primary']}"></b></div><em>thanh tua: primary / border</em>
  </div>
  <div class="s-cap"><em>background (nền màn hình: màu, gradient hoặc ảnh)</em></div>
</div>'''


TEMPLATE = open(os.path.join(HERE, 'guide_template.html'), encoding='utf-8').read()
page = TEMPLATE.replace('<!--GALLERY-->', gallery()).replace('<!--ROLES-->', role_map())
with open(os.path.join(T, 'huong-dan.html'), 'w', encoding='utf-8', newline='\n') as f:
    f.write(page)
print('ok', len(page))
