"""Regenerates the images in docs/img from the simulator (demo/index.html).

Uses a fixed date (18 Dec 2026) and the simulator's sample data, so every run
gives the same pictures. Needs Python with `playwright` and `Pillow`, and
Microsoft Edge (Playwright drives the installed Edge; no browser download).

Usage (from the repo root):  python tools/capture_images.py .
"""
import base64
import io
import sys
from pathlib import Path

from PIL import Image, ImageDraw
from playwright.sync_api import sync_playwright

repo = Path(sys.argv[1])
out = repo / "docs" / "img"
out.mkdir(parents=True, exist_ok=True)
url = (repo / "demo" / "index.html").resolve().as_uri()

DAY = "2026, 11, 18"  # JS months are 0-based: 18 Dec 2026 (Friday)


def at(page, h, m=0, scenario=None):
    page.evaluate(f"setNow(new Date({DAY}, {h}, {m}))")
    if scenario:
        page.click(f'[data-sc="{scenario}"]')


def shot(loc):
    return Image.open(io.BytesIO(loc.screenshot())).convert("RGB")


with sync_playwright() as p:
    browser = p.chromium.launch(channel="msedge")
    page = browser.new_page(viewport={"width": 1240, "height": 900}, device_scale_factor=2)
    page.goto(url)
    page.wait_for_function("typeof setNow === 'function'")
    # the demo fades the widget colour; screenshots must not catch it halfway
    page.add_style_tag(content="*{transition:none!important;animation:none!important}")
    at(page, 13, 30, "fresh")

    # 1) full simulator page
    page.screenshot(path=str(out / "simulator.png"))

    # 2) the four widget states (wide widget)
    page.click('#sizes [data-size="w4"]')
    widget = page.locator("#widget")
    for name, (h, m, sc) in {
        "state-low": (13, 30, "fresh"),
        "state-high": (16, 10, "fresh"),
        "state-ending": (21, 15, "ending"),
        "state-expired": (10, 0, "expired"),
    }.items():
        at(page, h, m, sc)
        img = shot(widget).convert("RGBA")
        mask = Image.new("L", img.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), radius=40, fill=255)
        img.putalpha(mask)  # transparent corners instead of wallpaper
        img.save(out / f"{name}.png", optimize=True)

    # 3) animated day on the home screen: phone top (status bar + widget + icons)
    at(page, 0, 0, "fresh")
    phone = page.locator(".phone")
    frames = []
    for minute in range(0, 24 * 60, 10):
        at(page, minute // 60, minute % 60)
        img = shot(phone)
        img = img.crop((0, 0, img.width, int(img.height * 0.30)))
        frames.append(img.resize((img.width * 3 // 5, img.height * 3 // 5), Image.LANCZOS))
    pal = [f.quantize(colors=96, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE) for f in frames]
    pal[0].save(out / "widget-day.gif", save_all=True, append_images=pal[1:], duration=90, loop=0,
                optimize=True, disposal=1)

    # 4) the three looks side by side at 4×2 on a tall home screen (One UI, the tall form), transparent corners
    page.click('#sizes [data-size="w4"]')
    page.click('#heights [data-h="183"]')
    cards = []
    for look, el in (("classic", "#widget"), ("dial", "#widgetB"), ("countdown", "#widgetC")):
        page.evaluate(f"setLook('{look}')")
        at(page, 13, 30, "fresh")
        img = shot(page.locator(el)).convert("RGBA")
        mask = Image.new("L", img.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, img.width - 1, img.height - 1), radius=40, fill=255)
        img.putalpha(mask)
        cards.append(img)
    page.evaluate("setLook('classic')")
    page.click('#heights [data-h="150"]')
    gap = 32
    looks = Image.new("RGBA", (sum(c.width for c in cards) + gap * (len(cards) - 1), max(c.height for c in cards)), (0, 0, 0, 0))
    x = 0
    for c in cards:
        looks.paste(c, (x, 0), c)
        x += c.width + gap
    looks.save(out / "looks.png", optimize=True)

    # 5) app screen from the top: status card, then the calendar
    page.click('#sizes [data-size="w3"]')
    at(page, 13, 30, "fresh")
    page.evaluate("openApp()")
    page.evaluate("document.getElementById('app').scrollTop = 0")
    shot(phone).save(out / "app-calendar.png", optimize=True)

    # 6) link preview (Open Graph): the 4×2 widget on the phone's wallpaper, 1200×630 px as the pages' heads say
    page = browser.new_page(viewport={"width": 1240, "height": 900}, device_scale_factor=3)
    page.goto(url)
    page.add_style_tag(content="*{transition:none!important;animation:none!important}")
    page.click('#sizes [data-size="w4"]')
    at(page, 13, 30, "fresh")
    widget = page.locator("#widget")
    radius = widget.evaluate("el => parseFloat(getComputedStyle(el).borderTopLeftRadius)") * 3
    wallpaper = page.locator(".screen").evaluate("el => getComputedStyle(el).backgroundImage")
    page.add_style_tag(content=".screen{background:var(--nt)!important}")  # no wallpaper at the picture's edges
    picture = base64.b64encode(widget.screenshot()).decode()
    page = browser.new_page(viewport={"width": 1200, "height": 630})
    page.set_content(f"""<body style="margin:0;height:100vh;display:grid;place-items:center;background:{wallpaper}">
        <img src="data:image/png;base64,{picture}" style="border-radius:{radius}px;box-shadow:0 24px 60px #0006">""")
    shot(page).save(out / "share.png", optimize=True)

    browser.close()

for f in sorted(out.iterdir()):
    print(f.name, f.stat().st_size)
